package dev.maliks.core.common.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SqlSplitterTest {

	@Test
	void splitsStatementsOnSemicolons() {
		List<String> statements = SqlSplitter.split("CREATE TABLE a (id INT); CREATE TABLE b (id INT);");

		assertThat(statements).hasSize(2);
		assertThat(statements.get(0)).startsWith("CREATE TABLE a");
		assertThat(statements.get(1)).startsWith("CREATE TABLE b");
	}

	@Test
	void ignoresLineComments() {
		String script = """
				-- this is a comment; it contains a semicolon
				CREATE TABLE a (id INT);
				-- another comment
				CREATE TABLE b (id INT);
				""";

		assertThat(SqlSplitter.split(script)).hasSize(2);
	}

	@Test
	void keepsSemicolonsInsideStrings() {
		List<String> statements = SqlSplitter
				.split("INSERT INTO a (v) VALUES ('a;b'); INSERT INTO a (v) VALUES ('c');");

		assertThat(statements).hasSize(2);
		assertThat(statements.get(0)).contains("'a;b'");
	}

	@Test
	void dropsEmptyStatements() {
		assertThat(SqlSplitter.split(";;;  ;\n")).isEmpty();
	}
}
