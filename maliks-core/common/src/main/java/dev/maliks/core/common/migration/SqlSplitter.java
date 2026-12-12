package dev.maliks.core.common.migration;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple SQL script splitter: strips {@code --} comments and splits on
 * semicolons.
 */
public final class SqlSplitter {

	private SqlSplitter() {
	}

	public static List<String> split(String script) {
		List<String> statements = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean inSingleQuote = false;
		boolean inLineComment = false;

		for (int index = 0; index < script.length(); index++) {
			char character = script.charAt(index);
			char next = index + 1 < script.length() ? script.charAt(index + 1) : '\0';

			if (inLineComment) {
				if (character == '\n') {
					inLineComment = false;
					current.append('\n');
				}
				continue;
			}

			if (!inSingleQuote && character == '-' && next == '-') {
				inLineComment = true;
				index++;
				continue;
			}

			if (character == '\'') {
				inSingleQuote = !inSingleQuote;
				current.append(character);
				continue;
			}

			if (!inSingleQuote && character == ';') {
				addIfPresent(statements, current);
				current.setLength(0);
				continue;
			}

			current.append(character);
		}

		addIfPresent(statements, current);
		return statements;
	}

	private static void addIfPresent(List<String> statements, StringBuilder current) {
		String statement = current.toString().trim();
		if (!statement.isEmpty()) {
			statements.add(statement);
		}
	}
}
