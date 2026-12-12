package dev.maliks.api;

/**
 * A single schema migration.
 *
 * @param version
 *            sequential version number
 * @param resource
 *            SQL file on the classpath, e.g. {@code db/mysql/V1__init.sql}
 */
public record Migration(int version, String resource) {
}
