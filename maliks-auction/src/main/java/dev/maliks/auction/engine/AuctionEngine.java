package dev.maliks.auction.engine;

import dev.maliks.auction.config.AuctionSettings;
import dev.maliks.auction.storage.AuctionRepository;
import dev.maliks.auction.storage.AuctionRepository.Row;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Bukkit-free market orchestration: every money move is paired with an atomic
 * compare-and-set on the listing row, so the worst a crash or a race can do is
 * leave escrow claimable, never duplicated.
 */
public final class AuctionEngine {

	/** Money, clock and item-name access injected by the plugin layer. */
	public interface Gateways {

		long now();

		boolean withdraw(UUID player, BigDecimal amount);

		boolean deposit(UUID player, BigDecimal amount);

		/** Plain display name of the listed item, resolved from its blob. */
		String displayName(Row row);
	}

	/** One message to deliver: player, message key and plain placeholders. */
	public record Outcome(UUID player, String key, Map<String, Object> placeholders) {

		Outcome(UUID player, String key) {
			this(player, key, Map.of());
		}
	}

	private final AuctionSettings settings;
	private final AuctionRepository repository;
	private final Gateways gateways;

	public AuctionEngine(AuctionSettings settings, AuctionRepository repository, Gateways gateways) {
		this.settings = settings;
		this.repository = repository;
		this.gateways = gateways;
	}

	/** Lowest acceptable next bid for a listing. */
	public long nextBid(Row row) {
		if (row.bidCents() <= 0) {
			return row.priceCents();
		}
		return java.math.BigDecimal.valueOf(row.bidCents())
				.multiply(java.math.BigDecimal.ONE.add(java.math.BigDecimal.valueOf(settings.bidIncrement())))
				.setScale(0, java.math.RoundingMode.CEILING).longValueExact();
	}

	/** Bid amount rounded to whole cents of what tax leaves the seller. */
	public long payoutCents(long grossCents) {
		return grossCents - Math.round(grossCents * settings.taxRate());
	}

	/** Puts an item on the market; timed auctions get a clamped duration. */
	public CompletableFuture<Outcome> list(UUID seller, String blob, String item, boolean bin, long priceCents,
			long durationMinutes) {
		if (priceCents <= 0) {
			return CompletableFuture.completedFuture(new Outcome(seller, "ah.bad-price"));
		}
		if (settings.listingLimit() <= 0) {
			return insertListing(seller, blob, item, bin, priceCents, durationMinutes);
		}
		return repository.countActiveBy(seller).thenCompose(open -> {
			if (open >= settings.listingLimit()) {
				return CompletableFuture.completedFuture(
						new Outcome(seller, "ah.listing-limit", Map.of("limit", settings.listingLimit())));
			}
			return insertListing(seller, blob, item, bin, priceCents, durationMinutes);
		});
	}

	private CompletableFuture<Outcome> insertListing(UUID seller, String blob, String item, boolean bin,
			long priceCents, long durationMinutes) {
		Long expiresAt = bin ? null : gateways.now() + settings.clampDuration(durationMinutes) * 60_000L;
		return repository
				.insert(seller, blob, bin ? AuctionRepository.MODE_BIN : AuctionRepository.MODE_AUCTION, priceCents,
						expiresAt)
				.thenApply(id -> new Outcome(seller, "ah.listed",
						Map.of("id", id, "item", item, "money", BigDecimal.valueOf(priceCents, 2))));
	}

	/** Buys a buy-now listing; the row flip decides the winner. */
	public CompletableFuture<List<Outcome>> buy(UUID buyer, long id, String buyerName) {
		return repository.find(id).thenCompose(found -> {
			if (found.isEmpty() || !AuctionRepository.MODE_BIN.equals(found.get().mode())
					|| !AuctionRepository.ACTIVE.equals(found.get().status())) {
				return done(new Outcome(buyer, "ah.not-found", Map.of("id", id)));
			}
			Row row = found.get();
			if (row.seller().equals(buyer)) {
				return done(new Outcome(buyer, "ah.self-action"));
			}
			BigDecimal price = BigDecimal.valueOf(row.priceCents(), 2);
			if (!gateways.withdraw(buyer, price)) {
				return done(new Outcome(buyer, "ah.not-enough-money", Map.of("money", price)));
			}
			return repository.claimBin(id, buyer).thenCompose(changed -> {
				if (changed != 1) {
					gateways.deposit(buyer, price); // someone else won the flip; money back
					return done(new Outcome(buyer, "ah.not-found", Map.of("id", id)));
				}
				List<Outcome> outcomes = new ArrayList<>();
				long payout = payoutCents(row.priceCents());
				if (payout > 0) {
					gateways.deposit(row.seller(), BigDecimal.valueOf(payout, 2));
				}
				outcomes.add(new Outcome(buyer, "ah.bought", Map.of("item", display(row), "money", price)));
				outcomes.add(new Outcome(row.seller(), "ah.sold-to",
						Map.of("item", display(row), "buyer", buyerName, "money", price)));
				return repository.addBid(id, buyer, row.priceCents()).thenApply(ignored -> outcomes);
			});
		});
	}

	/** Bids the next valid amount on a timed auction. */
	public CompletableFuture<List<Outcome>> bid(UUID bidder, long id) {
		return repository.find(id).thenCompose(found -> {
			if (found.isEmpty() || !AuctionRepository.MODE_AUCTION.equals(found.get().mode())
					|| !AuctionRepository.ACTIVE.equals(found.get().status())) {
				return done(new Outcome(bidder, "ah.not-found", Map.of("id", id)));
			}
			Row row = found.get();
			if (row.seller().equals(bidder)) {
				return done(new Outcome(bidder, "ah.self-action"));
			}
			long offered = nextBid(row);
			return placeBid(row, bidder, offered);
		});
	}

	private CompletableFuture<List<Outcome>> placeBid(Row row, UUID bidder, long offered) {
		String item = display(row);
		boolean raisingSelf = bidder.equals(row.bidder());
		long chargeCents = raisingSelf ? offered - row.bidCents() : offered;
		if (chargeCents > 0 && !gateways.withdraw(bidder, BigDecimal.valueOf(chargeCents, 2))) {
			return done(
					new Outcome(bidder, "ah.not-enough-money", Map.of("money", BigDecimal.valueOf(chargeCents, 2))));
		}
		return repository.placeBid(row.id(), row.bidCents(), offered, bidder).thenCompose(changed -> {
			if (changed != 1) {
				if (chargeCents > 0) {
					gateways.deposit(bidder, BigDecimal.valueOf(chargeCents, 2));
				}
				return done(new Outcome(bidder, "ah.not-found", Map.of("id", row.id())));
			}
			List<Outcome> outcomes = new ArrayList<>();
			CompletableFuture<?> bookkeeping = CompletableFuture.completedFuture(null);
			if (row.bidder() != null && !raisingSelf) {
				gateways.deposit(row.bidder(), BigDecimal.valueOf(row.bidCents(), 2));
				outcomes.add(new Outcome(row.bidder(), "ah.outbid",
						Map.of("item", item, "money", BigDecimal.valueOf(row.bidCents(), 2))));
				bookkeeping = repository.markRefunded(row.id(), row.bidder());
			}
			outcomes.add(new Outcome(bidder, "ah.bid-placed",
					Map.of("item", item, "money", BigDecimal.valueOf(offered, 2))));
			return bookkeeping.thenCompose(ignored -> repository.addBid(row.id(), bidder, offered))
					.thenApply(ignored -> outcomes);
		});
	}

	/** Cancels an own listing and releases any escrowed bid. */
	public CompletableFuture<List<Outcome>> cancel(UUID seller, long id) {
		return repository.find(id).thenCompose(found -> {
			if (found.isEmpty() || !found.get().seller().equals(seller)
					|| !AuctionRepository.ACTIVE.equals(found.get().status())) {
				return done(new Outcome(seller, "ah.not-found", Map.of("id", id)));
			}
			Row row = found.get();
			return repository.cancel(id, seller).thenCompose(changed -> {
				if (changed != 1) {
					return done(new Outcome(seller, "ah.not-found", Map.of("id", id)));
				}
				List<Outcome> outcomes = new ArrayList<>();
				CompletableFuture<?> bookkeeping = CompletableFuture.completedFuture(null);
				if (row.bidder() != null) {
					gateways.deposit(row.bidder(), BigDecimal.valueOf(row.bidCents(), 2));
					outcomes.add(new Outcome(row.bidder(), "ah.refunded",
							Map.of("id", id, "money", BigDecimal.valueOf(row.bidCents(), 2))));
					bookkeeping = repository.markRefunded(id, row.bidder());
				}
				outcomes.add(new Outcome(seller, "ah.cancelled", Map.of("id", id)));
				return bookkeeping.thenApply(ignored -> outcomes);
			});
		});
	}

	/**
	 * Admin take-down of any active listing: escrowed bids are refunded, the item
	 * joins the seller's collect queue. A null admin (console) gets no outcome.
	 */
	public CompletableFuture<List<Outcome>> adminRemove(UUID admin, long id) {
		return repository.find(id).thenCompose(found -> {
			if (found.isEmpty() || !AuctionRepository.ACTIVE.equals(found.get().status())) {
				return admin == null
						? CompletableFuture.completedFuture(List.of())
						: done(new Outcome(admin, "ah.not-found", Map.of("id", id)));
			}
			Row row = found.get();
			return repository.adminRemove(id).thenCompose(changed -> {
				if (changed != 1) {
					return admin == null
							? CompletableFuture.completedFuture(List.of())
							: done(new Outcome(admin, "ah.not-found", Map.of("id", id)));
				}
				List<Outcome> outcomes = new ArrayList<>();
				CompletableFuture<?> bookkeeping = CompletableFuture.completedFuture(null);
				if (row.bidder() != null) {
					gateways.deposit(row.bidder(), BigDecimal.valueOf(row.bidCents(), 2));
					outcomes.add(new Outcome(row.bidder(), "ah.refunded",
							Map.of("id", id, "money", BigDecimal.valueOf(row.bidCents(), 2))));
					bookkeeping = repository.markRefunded(id, row.bidder());
				}
				outcomes.add(new Outcome(row.seller(), "ah.removed-notice", Map.of("id", id)));
				if (admin != null) {
					outcomes.add(new Outcome(admin, "ah.removed", Map.of("id", id)));
				}
				return bookkeeping.thenApply(ignored -> outcomes);
			});
		});
	}

	/** Ends timed auctions whose clock ran out and pays sellers. */
	public CompletableFuture<List<Outcome>> sweep() {
		return repository.dueAuctions(gateways.now()).thenCompose(rows -> {
			List<CompletableFuture<List<Outcome>>> futures = new ArrayList<>();
			for (Row row : rows) {
				futures.add(endAuction(row));
			}
			return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).thenApply(ignored -> {
				List<Outcome> outcomes = new ArrayList<>();
				for (CompletableFuture<List<Outcome>> future : futures) {
					outcomes.addAll(future.join());
				}
				return outcomes;
			});
		});
	}

	private CompletableFuture<List<Outcome>> endAuction(Row row) {
		if (row.bidder() == null) {
			return repository.endUnsold(row.id(), gateways.now())
					.thenApply(changed -> changed == 1
							? List.of(new Outcome(row.seller(), "ah.expired-nobid", Map.of("item", display(row))))
							: List.of());
		}
		return repository.endSold(row.id(), gateways.now()).thenCompose(changed -> {
			if (changed != 1) {
				return CompletableFuture.completedFuture(List.of());
			}
			long payout = payoutCents(row.bidCents());
			if (payout > 0) {
				gateways.deposit(row.seller(), BigDecimal.valueOf(payout, 2));
			}
			return CompletableFuture.completedFuture(List.of(new Outcome(row.seller(), "ah.expired-sold",
					Map.of("item", display(row), "money", BigDecimal.valueOf(payout, 2)))));
		});
	}

	private static CompletableFuture<List<Outcome>> done(Outcome outcome) {
		return CompletableFuture.completedFuture(List.of(outcome));
	}

	/** Placeholder display name of a listing, via the injected gateway. */
	private String display(Row row) {
		return gateways.displayName(row);
	}
}
