package dev.maliks.auction.storage;

import dev.maliks.api.MaliksStorage;
import java.sql.ResultSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous JDBC access to the auction tables. */
public final class AuctionRepository {

	/** Listing statuses; every transition is a guarded compare-and-set. */
	public static final String ACTIVE = "active";
	public static final String SOLD = "sold";
	public static final String EXPIRED = "expired";
	public static final String CANCELLED = "cancelled";
	public static final String CLOSED = "closed";

	public static final String MODE_BIN = "bin";
	public static final String MODE_AUCTION = "auction";

	/** One stored listing. */
	public record Row(long id, UUID seller, String item, String mode, long priceCents, long bidCents, UUID bidder,
			UUID buyer, String status, long createdAt, Long expiresAt) {
	}

	private static final String COLUMNS = "id, seller, item, mode, price_cents, bid_cents, bidder, buyer, status,"
			+ " created_at, expires_at";

	private final MaliksStorage storage;

	public AuctionRepository(MaliksStorage storage) {
		this.storage = storage;
	}

	/** Stores one listing and returns its generated id. */
	public CompletableFuture<Long> insert(UUID seller, String blob, String mode, long priceCents, Long expiresAt) {
		return storage.insert(
				"INSERT INTO auction_listings (seller, item, mode, price_cents, status, created_at, expires_at)"
						+ " VALUES (?, ?, ?, ?, ?, ?, ?)",
				seller.toString(), blob, mode, priceCents, ACTIVE, System.currentTimeMillis(), expiresAt);
	}

	public CompletableFuture<Optional<Row>> find(long id) {
		return storage.queryFirst("SELECT " + COLUMNS + " FROM auction_listings WHERE id = ?",
				AuctionRepository::mapRow, id);
	}

	/** Newest-first page of listings currently on the market. */
	public CompletableFuture<List<Row>> activePage(int limit, int offset) {
		return storage.query(
				"SELECT " + COLUMNS + " FROM auction_listings WHERE status = ? ORDER BY id DESC" + " LIMIT ? OFFSET ?",
				AuctionRepository::mapRow, ACTIVE, limit, offset);
	}

	public CompletableFuture<Integer> countActive() {
		return storage.queryFirst("SELECT COUNT(*) FROM auction_listings WHERE status = ?",
				resultSet -> resultSet.getInt(1), ACTIVE).thenApply(count -> count.orElse(0));
	}

	public CompletableFuture<Integer> countActiveBy(UUID seller) {
		return storage
				.queryFirst("SELECT COUNT(*) FROM auction_listings WHERE status = ? AND seller = ?",
						resultSet -> resultSet.getInt(1), ACTIVE, seller.toString())
				.thenApply(count -> count.orElse(0));
	}

	/** Takes a buy-now listing; the winner is whoever flips the row. */
	public CompletableFuture<Integer> claimBin(long id, UUID buyer) {
		return storage.update(
				"UPDATE auction_listings SET status = ?, buyer = ? WHERE id = ? AND status = ?" + " AND mode = ?", SOLD,
				buyer.toString(), id, ACTIVE, MODE_BIN);
	}

	/** Raises the bid only while it still equals the expected amount. */
	public CompletableFuture<Integer> placeBid(long id, long expectedBid, long newBid, UUID bidder) {
		return storage.update(
				"UPDATE auction_listings SET bid_cents = ?, bidder = ? WHERE id = ? AND status = ?"
						+ " AND mode = ? AND bid_cents = ?",
				newBid, bidder.toString(), id, ACTIVE, MODE_AUCTION, expectedBid);
	}

	/** Cancels an own active listing. */
	public CompletableFuture<Integer> cancel(long id, UUID seller) {
		return storage.update("UPDATE auction_listings SET status = ? WHERE id = ? AND seller = ? AND status = ?",
				CANCELLED, id, seller.toString(), ACTIVE);
	}

	/**
	 * Admin take-down of any active listing; same cancelled state as a self-cancel.
	 */
	public CompletableFuture<Integer> adminRemove(long id) {
		return storage.update("UPDATE auction_listings SET status = ? WHERE id = ? AND status = ?", CANCELLED, id,
				ACTIVE);
	}

	/** Ends a timed auction with a winner; the buyer is copied from the leader. */
	public CompletableFuture<Integer> endSold(long id, long now) {
		return storage.update("UPDATE auction_listings SET status = ?, buyer = bidder WHERE id = ? AND status = ?"
				+ " AND bidder IS NOT NULL AND expires_at <= ?", SOLD, id, ACTIVE, now);
	}

	/** Ends a timed auction nobody bid on. */
	public CompletableFuture<Integer> endUnsold(long id, long now) {
		return storage.update("UPDATE auction_listings SET status = ? WHERE id = ? AND status = ?"
				+ " AND bidder IS NULL AND expires_at <= ?", EXPIRED, id, ACTIVE, now);
	}

	/** Timed auctions whose clock ran out. */
	public CompletableFuture<List<Row>> dueAuctions(long nowMillis) {
		return storage.query(
				"SELECT " + COLUMNS + " FROM auction_listings WHERE status = ? AND mode = ?" + " AND expires_at <= ?",
				AuctionRepository::mapRow, ACTIVE, MODE_AUCTION, nowMillis);
	}

	/** Items this player can take out: purchases, cancellations, no-bid ends. */
	public CompletableFuture<List<Row>> pendingFor(UUID player) {
		return storage.query(
				"SELECT " + COLUMNS + " FROM auction_listings WHERE (status = ? AND buyer = ?)"
						+ " OR (seller = ? AND status IN (?, ?) AND buyer IS NULL) ORDER BY id",
				AuctionRepository::mapRow, SOLD, player.toString(), player.toString(), CANCELLED, EXPIRED);
	}

	/** Archives a listing once its winner or owner took the item. */
	public CompletableFuture<Integer> markClosed(long id) {
		return storage.update("UPDATE auction_listings SET status = ? WHERE id = ? AND status IN (?, ?, ?)", CLOSED, id,
				SOLD, EXPIRED, CANCELLED);
	}

	/** Escrow history for one listing (also covers buy-now purchases). */
	public CompletableFuture<Integer> addBid(long listing, UUID bidder, long amountCents) {
		return storage
				.insert("INSERT INTO auction_bids (listing, bidder, amount_cents, created_at) VALUES (?, ?, ?, ?)",
						listing, bidder.toString(), amountCents, System.currentTimeMillis())
				.thenApply(ignored -> 1);
	}

	/** Marks a bidder's escrow on one listing as paid back. */
	public CompletableFuture<Integer> markRefunded(long listing, UUID bidder) {
		return storage.update("UPDATE auction_bids SET refunded = 1 WHERE listing = ? AND bidder = ? AND refunded = 0",
				listing, bidder.toString());
	}

	private static Row mapRow(ResultSet resultSet) throws java.sql.SQLException {
		String bidder = resultSet.getString("bidder");
		String buyer = resultSet.getString("buyer");
		long expiresAt = resultSet.getLong("expires_at");
		Long expires = resultSet.wasNull() ? null : expiresAt;
		return new Row(resultSet.getLong("id"), UUID.fromString(resultSet.getString("seller")),
				resultSet.getString("item"), resultSet.getString("mode"), resultSet.getLong("price_cents"),
				resultSet.getLong("bid_cents"), bidder == null ? null : UUID.fromString(bidder.trim()),
				buyer == null ? null : UUID.fromString(buyer.trim()), resultSet.getString("status"),
				resultSet.getLong("created_at"), expires);
	}
}
