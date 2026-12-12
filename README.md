# MaliksPlugins

Modern Paper sunucuları için sıfırdan tasarlanmış, yüksek performanslı ve modüler eklenti ekosistemi.

Tek bir hantal all-in-one eklenti yerine; her modül kendi alanında uzmanlaşır, aynı kod
kalitesini ve yapılandırma dilini paylaşır ve **yalnızca ihtiyaç duyulan modüller** kurulur.

<p>
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white">
  <img alt="Paper 1.21.8+" src="https://img.shields.io/badge/Paper-1.21.8%20%E2%86%92%2026.3-1f8ceb">
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-green">
  <a href="https://github.com/maliktr02/MaliksPlugins/actions/workflows/build.yml"><img alt="Build" src="https://github.com/maliktr02/MaliksPlugins/actions/workflows/build.yml/badge.svg"></a>
  <a href="https://github.com/maliktr02/MaliksPlugins/actions/workflows/integration.yml"><img alt="Integration" src="https://github.com/maliktr02/MaliksPlugins/actions/workflows/integration.yml/badge.svg"></a>
</p>

## Modüller

| Modül | Açıklama | Durum |
| --- | --- | --- |
| [MaliksCore](docs/modules/core.md) | Veritabanı, önbellek, mesajlar, olay yolu, servis kaydı, komut altyapısı | ✅ v1.0 |
| [MaliksEco](docs/modules/eco.md) | Loglanabilir oyuncu ekonomisi, Vault ve PlaceholderAPI entegrasyonu | ✅ v1.0 |
| MaliksModeration | Ceza sistemleri, sohbet filtresi, oyuncu geçmişi | 🚧 Planlandı |
| MaliksOpt | Varlık/chunk optimizasyonu, performans izleme | 🚧 Planlandı |
| MaliksAC | Paket tabanlı anti-cheat | 🚧 Planlandı |

Bir modülü tek başına çalıştırmak için yalnızca **MaliksCore** ve o modülün jar'ı yeterlidir.
Modüller birbirine derleme zamanında bağımlı değildir; isteğe bağlı entegrasyonlar
`MaliksServices` üzerinden çalışır.

## Neden MaliksPlugins?

- **Sıfır çakışma:** Tüm modüller aynı izin (`maliks.*`) ve komut düzenini kullanır.
- **Paper odaklı performans:** Ana iş parçacığı asla veritabanı beklemez; tüm G/Ç asenkron.
- **Folia uyumlu:** Zamanlayıcı soyutlaması sayesinde Paper ve Folia'da aynı kod çalışır.
- **Geniş sürüm desteği:** Tek JAR, Paper **1.21.8 → 26.3** aralığında çalışır.
- **Loglanabilir ekonomi:** Her bakiye değişimi işlem geçmişine yazılır; transferler idempotent.

## Hızlı başlangıç

1. Sunucunuzun `plugins/` klasörüne `MaliksCore.jar` dosyasını kopyalayın.
2. İhtiyaç duyduğunuz modülleri ekleyin (ör. `MaliksEco.jar`).
3. Sunucuyu yeniden başlatın.
4. `/maliks doctor` ile tanılama raporunu kontrol edin.

Varsayılan olarak SQLite kullanılır; MySQL/MariaDB veya PostgreSQL için
`plugins/MaliksCore/config.yml` içindeki `storage` bölümünü düzenleyin.

## Derleme

Gereksinimler: **JDK 21+** (Gradle wrapper dahildir).

```bash
./gradlew build
```

Çıktılar:

```
maliks-core/plugin/build/libs/MaliksCore-<sürüm>.jar
maliks-eco/build/libs/MaliksEco-<sürüm>.jar
```

Gerçek sunucu duman testi (Paper indirir, eklentileri yükler, RCON ile komut çalıştırır):

```powershell
./scripts/smoke-test.ps1
```

## Geliştirme

```bash
./gradlew spotlessApply   # biçimlendirme
./gradlew test            # birim testleri
./gradlew build           # tüm modüller
```

- API modülü: `maliks-core/api` — dış modüller yalnızca bu modüle derlenir.
- Ortak altyapı: `maliks-core/common` — Paper'dan bağımsız, test edilebilir çekirdek.
- Build mantığı: `build-logic` — tüm modüller aynı convention plugin'leri kullanır.

Katkı rehberi için [CONTRIBUTING.md](CONTRIBUTING.md), güvenlik bildirimleri için
[SECURITY.md](SECURITY.md) dosyalarına bakın.

## Sürümleme

Tüm ekosistem tek bir SemVer sürümü paylaşır. `v1.0.0` etiketi tüm modüllerin uyumlu
sürümlerini işaretler. Değişiklikler için [CHANGELOG.md](CHANGELOG.md).

## Lisans

[MIT](LICENSE)
