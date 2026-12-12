# Katkı Rehberi

Teşekkürler! MaliksPlugins'e katkı sağlamak istemeniz harika. Bu belge, kodun ekosistemle
uyumlu kalması için uyulması gereken kuralları özetler.

## Geliştirme ortamı

- **JDK 21** veya üstü
- Gradle wrapper (`./gradlew`) — ayrıca Gradle kurulumu gerekmez
- IDE: IntelliJ IDEA veya VS Code (Java eklentisiyle)

```bash
./gradlew build
./gradlew test
./gradlew spotlessApply
```

## Dal ve commit düzeni

- `main` korumalıdır; doğrudan push yerine dal + pull request kullanın.
- Dal adları: `feat/eco-tax`, `fix/core-reload`, `docs/readme`.
- Commit mesajları [Conventional Commits](https://www.conventionalcommits.org/) biçiminde:
  `feat(eco): transfer vergisi ekle`, `fix(core): mesaj önbelleğini düzelt`.

## Kod kuralları

- Java 21 dil özellikleri serbesttir; kaynak kodu `release = 21` ile derlenir.
- Paper API dışında yeni bağımlılık eklerken:
  1. `gradle/libs.versions.toml` içine sürümü pinleyin.
  2. Jar ile gelen kütüphaneleri `shadowJar` içinde **relocate** edin.
  3. Paper'ın zaten sağladığı kütüphaneleri (Adventure, Gson, SnakeYAML, Guava) shade etmeyin.
- Ana iş parçacığında veritabanı çağrısı yapmayın; `MaliksStorage` asenkron API'sini kullanın.
- Paper'a özel sınıflar `maliks-core/plugin` içinde kalsın; `maliks-core/common` Paper'dan
  bağımsız ve birim testlerle doğrulanabilir olmalıdır.
- Yeni bir modül, yalnızca `maliks-core:api` modülüne derleme zamanında bağımlı olmalıdır.

## Veritabanı değişiklikleri

- Şema değişiklikleri **yeni bir migration** olarak eklenir; mevcut dosyalar düzenlenmez.
- Her lehçe için ayrı dosya: `db/sqlite/VN__ad.sql`, `db/mysql/...`, `db/postgres/...`.
- Geriye dönük uyumluluk korunur; kolon silme yerine yeni kolon + veri taşıma tercih edilir.

## Testler

- Yeni iş mantığı için birim testi zorunludur.
- Ekonomi/veritabanı değişikliklerinde eşzamanlılık senaryolarını da test edin.
- Gerçek sunucu doğrulaması: `./scripts/smoke-test.ps1`.

## Pull request kontrol listesi

- [ ] `./gradlew build` yeşil
- [ ] `./gradlew spotlessApply` çalıştırıldı
- [ ] Yeni komut/izinler `docs/` içinde belgelendi
- [ ] `CHANGELOG.md` güncellendi
- [ ] Geriye dönük uyumluluk veya kırıcı değişiklik notu eklendi
