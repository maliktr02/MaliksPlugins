package dev.maliks.eco.economy;

/** SQL fragments for the active database dialect. */
final class DialectSql {

	private DialectSql() {
	}

	static String insertIgnoredAccount(String dialect) {
		return switch (dialect) {
			case "mysql" -> "INSERT IGNORE INTO eco_accounts (uuid, currency, balance, updated_at) VALUES (?, ?, ?, ?)";
			default -> "INSERT INTO eco_accounts (uuid, currency, balance, updated_at) VALUES (?, ?, ?, ?)"
					+ " ON CONFLICT (uuid, currency) DO NOTHING";
		};
	}

	static String lockAccount(String dialect) {
		return dialect.equals("sqlite")
				? "SELECT balance FROM eco_accounts WHERE uuid = ? AND currency = ?"
				: "SELECT balance FROM eco_accounts WHERE uuid = ? AND currency = ? FOR UPDATE";
	}

	static String updateBalance(String dialect) {
		return "UPDATE eco_accounts SET balance = ?, updated_at = ? WHERE uuid = ? AND currency = ?";
	}

	static String withdrawIfSufficient() {
		return "UPDATE eco_accounts SET balance = balance - ?, updated_at = ?"
				+ " WHERE uuid = ? AND currency = ? AND balance >= ?";
	}
}
