package dev.maliks.api;

/**
 * Tek bir şema göçü (migration).
 *
 * @param version
 *            sıralı sürüm numarası
 * @param resource
 *            sınıf yolundaki SQL dosyası, örn. {@code db/mysql/V1__init.sql}
 */
public record Migration(int version, String resource) {
}
