# MaliksCore

MaliksPlugins ekosisteminin çekirdeği. Veritabanı bağlantısı, şema yönetimi, mesajlar,
olay yolu, zamanlayıcı ve servis kayıt defterini sağlar. Diğer tüm modüller bu altyapının
üzerine kurulur.

> **Not:** MaliksCore tek başına oyuncuya dönük bir özellik sunmaz; ancak diğer modüller
> onsuz çalışmaz. Sunucuda her zaman kurulu olmalıdır.

## Gereksinimler

| Gereksinim | Değer |
| --- | --- |
| Sunucu | Paper **1.21.8 → 26.3** (Folia destekli) |
| Java | Sunucu sürümüne göre Java 21 veya 25+ |
| Veritabanı | SQLite (varsayılan), MySQL 8+, MariaDB 10.6+, PostgreSQL 14+ |

## Kurulum

1. `MaliksCore.jar` dosyasını `plugins/` klasörüne kopyalayın.
2. Sunucuyu başlatın. `plugins/MaliksCore/config.yml` ve `data.db` otomatik oluşturulur.
3. `/maliks doctor` ile bağlantı ve ortam bilgilerini doğrulayın.

İlk açılışta şema migration'ları senkron olarak uygulanır. Şema sürümleri
`maliks_schema_migrations` tablosunda `(module, version, applied_at)` olarak izlenir;
aynı migration ikinci kez çalıştırılmaz.

## Yapılandırma

`plugins/MaliksCore/config.yml`:

```yaml
config-version: 1

storage:
  # sqlite | mysql | postgres
  type: sqlite
  host: localhost
  port: 3306
  database: maliks
  username: root
  password: ''
  pool-size: 10
  sqlite-file: data.db

messages:
  locale: tr   # tr | en

debug: false
```

| Anahtar | Açıklama |
| --- | --- |
| `storage.type` | `sqlite`, `mysql` veya `postgres`. `mariadb` yazılırsa MySQL sürücüsü kullanılır. |
| `storage.pool-size` | HikariCP bağlantı havuzu boyutu. |
| `storage.sqlite-file` | SQLite dosyasının eklenti klasörüne göre adı. |
| `messages.locale` | `tr` veya `en`. Modüller kendi `messages/<locale>.yml` dosyalarını sağlar. |
| `debug` | Ayrıntılı günlük çıktısı. |

> `storage.type` değiştirildiğinde sunucunun yeniden başlatılması gerekir; `/maliks reload`
> yalnızca yapılandırmayı ve mesajları yeniler.

## Komutlar

| Komut | Açıklama |
| --- | --- |
| `/maliks version` | Ekosistem sürümünü gösterir. |
| `/maliks modules` | Yüklü Maliks modüllerini ve durumlarını listeler. |
| `/maliks doctor` | Sunucu, Java, Folia, veritabanı sağlığı, TPS, bellek ve modül sayısını raporlar. |
| `/maliks reload` | `config.yml` ve mesaj dosyalarını yeniden yükler. |

Takma ad: `/mlks`.

## İzinler

| İzin | Varsayılan | Açıklama |
| --- | --- | --- |
| `maliks.core.admin` | op | Tüm alt izinleri kapsar. |
| `maliks.core.version` | op | `/maliks version` |
| `maliks.core.modules` | op | `/maliks modules` |
| `maliks.core.doctor` | op | `/maliks doctor` |
| `maliks.core.reload` | op | `/maliks reload` |

## Geliştirici API'si

Modüller `MaliksCore`'a derleme zamanında bağımlı olmaz; yalnızca `maliks-core:api`
modülüne derlenir ve çalışma zamanında servisi `ServicesManager` üzerinden bulur:

```java
MaliksAPI api = getServer().getServicesManager().load(MaliksAPI.class);
if (api == null) {
    // MaliksCore yüklü değil
}
```

### `MaliksAPI`

| Erişim | Dönen | Açıklama |
| --- | --- | --- |
| `api.version()` | `String` | Ekosistem sürümü. |
| `api.storage()` | `MaliksStorage` | Asenkron SQL yürütücü ve migration uygulayıcı. |
| `api.events()` | `MaliksEvents` | Tip güvenli, asenkron olay yolu. |
| `api.scheduler()` | `MaliksScheduler` | Paper/Folia uyumlu zamanlayıcı. |
| `api.messages()` | `MaliksMessages` | MiniMessage tabanlı mesaj servisi. |
| `api.services()` | `MaliksServices` | Modüller arası servis kayıt defteri. |

### Veritabanı

```java
api.storage().applyMigrations(
        "eco",
        getClassLoader(),
        List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));

List<UUID> ids = api.storage()
        .query("SELECT uuid FROM eco_accounts", rs -> UUID.fromString(rs.getString(1)))
        .join();
```

- Tüm sorgular `CompletableFuture` döner; ana iş parçacığı bloklanmaz.
- `transaction(...)` bloğu hata durumunda otomatik geri alınır.
- Migration dosyaları lehçe başına ayrıdır: `db/sqlite`, `db/mysql`, `db/postgres`.
- Yeni şema değişiklikleri **yeni** bir `VN__ad.sql` dosyası olarak eklenir; mevcut dosya
  düzenlenmez.

### Olaylar

```java
MaliksEvents.Subscription subscription = api.events()
        .subscribe(BalanceChangeEvent.class, event -> {
            // asenkron çalışır
        });
// kapanışta:
subscription.close();
```

Olaylar `SimpleEventBus` üzerinden asenkron dağıtılır; dinleyici istisnaları diğer
dinleyicileri etkilemez. Ekonomi modülü `dev.maliks.api.economy.BalanceChangeEvent`
yayınlar.

### Mesajlar

```java
api.messages().register(this); // messages/tr.yml, messages/en.yml dosyalarını yükler

api.messages().send(sender, "eco.balance", Placeholder.of("amount", "1.250,00"));
sender.sendMessage(api.messages().get("eco.balance", Placeholder.of("amount", "...")));
```

Mesajlar MiniMessage biçimindedir. `prefix` anahtarı tüm modüllerde ortaktır; bir modülün
mesaj dosyasındaki anahtarlar diğerleriyle çakışmamalıdır (modül adını önek olarak kullanın).

### Zamanlayıcı

```java
api.scheduler().runSync(task);                                  // ana iş parçacığı
api.scheduler().runSyncLater(task, 20L);                        // 1 saniye sonra
api.scheduler().runSyncTimer(task, 20L, 20L);                   // her saniye
api.scheduler().runAsync(task);                                 // asenkron havuz
api.scheduler().runAsyncLater(task, 5, TimeUnit.SECONDS);       // gecikmeli asenkron
api.scheduler().runAsyncTimer(task, 0, 30, TimeUnit.SECONDS);   // periyodik asenkron
```

Folia'da `runSync*` çağrıları bölge iş parçacığına delege edilir; Paper'da ana iş
parçacığında çalışır.

### Servis kaydı

```java
api.services().register(EconomyService.class, economy);
EconomyService economy = api.services().find(EconomyService.class).orElse(null);
```

Servisler modüller arası **isteğe bağlı** entegrasyonun tek yoludur; modüller birbirinin
sınıflarına doğrudan bağımlı olmamalıdır.

## Mimari

```
maliks-core/
├── api/      → Paper'dan bağımsız sözleşmeler (MaliksAPI, MaliksStorage, olaylar)
├── common/   → JDBC, migration, olay yolu (birim testli, Paper'sız)
└── plugin/   → Paper başlatma, /maliks komutu, mesaj servisi, zamanlayıcı
```

`common` modülü Paper API'sine bağlı değildir; bu sayede hızlı birim testleri yazılabilir.
`plugin` modülü yalnızca Paper'a özgü bağlantıyı yapar.

## Sorun giderme

| Belirti | Çözüm |
| --- | --- |
| Modül açılmıyor, "MaliksCore bulunamadı" | Core'un modülden önce yüklendiğinden emin olun (`depend: [MaliksCore]`). |
| `doctor` veritabanını "sağlıksız" gösteriyor | Kullanıcı/şifre, host/port ve güvenlik duvarını kontrol edin. |
| Türkçe karakterler bozuk | Dosyalar UTF-8 olmalı; `config.yml` ve mesaj dosyalarını UTF-8 olarak kaydedin. |
| MySQL'de `Unknown database` | `database` alanındaki veritabanını önceden oluşturun. |
