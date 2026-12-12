# Değişiklik Günlüğü

Tüm önemli değişiklikler bu dosyada belgelenir. Biçim [Keep a Changelog](https://keepachangelog.com/tr/1.1.0/)
ve sürümleme [SemVer](https://semver.org/lang/tr/) temellidir.

## [Yayınlanmadı]

## [1.0.0] - Planlanan

### Eklendi

- **MaliksCore**
  - SQLite, MySQL/MariaDB ve PostgreSQL için HikariCP tabanlı asenkron depolama.
  - Şema sürümlü migration çalıştırıcı (`maliks_schema_migrations`).
  - MiniMessage tabanlı, modül başına genişletilebilir mesaj servisi (tr/en).
  - Tip güvenli, asenkron olay yolu.
  - Folia uyumlu zamanlayıcı soyutlaması.
  - Merkezi `/maliks` komutu: `version`, `modules`, `doctor`, `reload`.
  - Servis kayıt defteri (`MaliksServices`).
- **MaliksEco**
  - `BigDecimal` tabanlı bakiye yönetimi ve atomik transferler.
  - İşlem geçmişi (`eco_transactions`) ve idempotent transfer koruması.
  - `/balance`, `/pay`, `/baltop`, `/eco` komutları.
  - Vault ekonomi sağlayıcısı ve PlaceholderAPI genişletmesi.
  - Transfer vergisi, başlangıç bakiyesi, üst sınır yapılandırması.
- Build altyapısı: Gradle 9.8.2 wrapper, version catalog, convention plugin'ler, Spotless.
- GitHub Actions: derleme, testler ve gerçek Paper sunucusunda duman testi.
