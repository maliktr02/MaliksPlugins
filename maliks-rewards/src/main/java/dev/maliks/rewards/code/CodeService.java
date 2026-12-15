package dev.maliks.rewards.code;

import dev.maliks.api.MaliksStorage;
import dev.maliks.api.claim.ClaimService;
import dev.maliks.api.claim.ClaimStatus;
import dev.maliks.rewards.api.CodeResult;
import dev.maliks.rewards.api.CodeStatus;
import dev.maliks.rewards.config.CodeDefinition;
import dev.maliks.rewards.util.GrantSink;
import dev.maliks.rewards.util.PermissionTester;
import dev.maliks.rewards.util.SqlErrors;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Redeem codes.
 *
 * <p>
 * Two limits are enforced atomically:
 * <ul>
 * <li>one redemption per player, through {@link ClaimService} with key
 * {@code code:<CODE>} and period {@code once};</li>
 * <li>an optional global cap, through a conditional increment of
 * {@code rewards_code_uses}. A player whose reservation fails has the claim row
 * revoked so a later code top-up can still be redeemed.</li>
 * </ul>
 */
public final class CodeService {

	private final Map<String, CodeDefinition> codes;
	private final ClaimService claims;
	private final MaliksStorage storage;
	private final Clock clock;
	private final PermissionTester permissions;
	private final GrantSink sink;

	public CodeService(Map<String, CodeDefinition> codes, ClaimService claims, MaliksStorage storage, Clock clock,
			PermissionTester permissions, GrantSink sink) {
		this.codes = codes;
		this.claims = Objects.requireNonNull(claims, "claims");
		this.storage = Objects.requireNonNull(storage, "storage");
		this.clock = Objects.requireNonNull(clock, "clock");
		this.permissions = permissions;
		this.sink = Objects.requireNonNull(sink, "sink");
	}

	public Map<String, CodeDefinition> definitions() {
		return codes;
	}

	public CompletableFuture<CodeResult> redeem(UUID player, String rawCode) {
		Objects.requireNonNull(player, "player");
		String code = normalize(rawCode);
		CodeDefinition definition = codes.get(code);
		if (definition == null) {
			return CompletableFuture.completedFuture(new CodeResult(CodeStatus.UNKNOWN, code));
		}
		if (!PermissionTester.allows(permissions, player, definition.permission())) {
			return CompletableFuture.completedFuture(new CodeResult(CodeStatus.NO_PERMISSION, code));
		}
		if (definition.expired(clock.instant())) {
			return CompletableFuture.completedFuture(new CodeResult(CodeStatus.EXPIRED, code));
		}
		String rewardKey = "code:" + code;
		return claims.claim(player, rewardKey, "once").thenCompose(result -> {
			if (result.status() == ClaimStatus.ALREADY_CLAIMED) {
				return CompletableFuture.completedFuture(new CodeResult(CodeStatus.ALREADY_REDEEMED, code));
			}
			return reserveUse(definition).thenCompose(reserved -> {
				if (!reserved) {
					return claims.revoke(player, rewardKey, "once")
							.thenApply(ignored -> new CodeResult(CodeStatus.EXHAUSTED, code));
				}
				sink.grant(player, rewardKey, definition.grant(), Map.of("code", code));
				return CompletableFuture.completedFuture(new CodeResult(CodeStatus.REDEEMED, code));
			});
		});
	}

	/** Current global usage count of a code, for diagnostics and tests. */
	public CompletableFuture<Integer> uses(String rawCode) {
		String code = normalize(rawCode);
		return storage
				.queryFirst("SELECT uses FROM rewards_code_uses WHERE code = ?", resultSet -> resultSet.getInt(1), code)
				.thenApply(found -> found.orElse(0));
	}

	private CompletableFuture<Boolean> reserveUse(CodeDefinition definition) {
		String code = definition.code();
		if (definition.unlimited()) {
			String sql;
			String dialect = storage.dialect() == null ? "sqlite" : storage.dialect().toLowerCase(Locale.ROOT);
			if ("mysql".equals(dialect)) {
				sql = "INSERT INTO rewards_code_uses (code, uses) VALUES (?, 1) "
						+ "ON DUPLICATE KEY UPDATE uses = uses + 1";
			} else if ("postgres".equals(dialect)) {
				sql = "INSERT INTO rewards_code_uses (code, uses) VALUES (?, 1) "
						+ "ON CONFLICT (code) DO UPDATE SET uses = rewards_code_uses.uses + 1";
			} else {
				sql = "INSERT INTO rewards_code_uses (code, uses) VALUES (?, 1) "
						+ "ON CONFLICT (code) DO UPDATE SET uses = uses + 1";
			}
			return storage.update(sql, code).thenApply(rows -> true);
		}
		String increment = "UPDATE rewards_code_uses SET uses = uses + 1 WHERE code = ? AND uses < ?";
		return storage.update(increment, code, definition.maxUses()).thenCompose(rows -> {
			if (rows > 0) {
				return CompletableFuture.completedFuture(true);
			}
			return storage.insert("INSERT INTO rewards_code_uses (code, uses) VALUES (?, 1)", code)
					.handle((id, failure) -> {
						if (failure == null) {
							return Boolean.TRUE;
						}
						if (SqlErrors.isUniqueViolation(SqlErrors.unwrap(failure))) {
							return null;
						}
						throw SqlErrors.wrap(failure);
					}).thenCompose(inserted -> {
						if (inserted != null) {
							return CompletableFuture.completedFuture(inserted);
						}
						return storage.update(increment, code, definition.maxUses()).thenApply(retried -> retried > 0);
					});
		});
	}

	private static String normalize(String raw) {
		return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
	}
}
