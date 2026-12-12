# MaliksEco

MaliksPlugins için `BigDecimal` tabanlı, işlem geçmişi tutan ve eşzamanlı kullanımda
güvenli kalan oyuncu ekonomisi modülü.

**MaliksCore gereklidir.** MaliksCore yüklü değilse modül kendini devre dışı bırakır;
yarım çalışan bir ekonomi veri kaybına yol açabileceği için bu bilinçli bir tercihtir.

## Özellikler

- `BigDecimal` (scale 2) para aritmetiği; `double` yuvarlama hataları yok.
- Atomik SQL güncellemeleri ve satır kilitleme ile eşzamanlı işlem güvenliği.
- İdempotency anahtarı sayesinde aynı transfer iki kez uygulanmaz.
- Her bakiye değişimi `eco_transactions` tablosuna yazılır.
- `/balance`, `/pay`, `/baltop`, `/eco` komutları.
- Vault ekonomi sağlayıcısı ve PlaceholderAPI genişletmesi.
- Transfer vergisi, başlangıç bakiyesi, üst sınır ve minimum transfer ayarları.
- Türkçe ve İngilizce mesaj dosyaları.

## Kurulum

1. `MaliksCore.jar` ve `MaliksEco.jar` dosyalarını `plugins/` klasörüne kopyalayın.
2. Sunucuyu başlatın; `plugins/MaliksEco/config.yml` oluşturulur.
3. Şema migration'ı ilk açılışta otomatik uygulanır (SQLite/MySQL/PostgreSQL).
4. Vault ve PlaceholderAPI kuruluysa entegrasyon otomatik etkinleşir.

## Yapılandırma

`plugins/MaliksEco/config.yml`:

```yaml
config-version: 1

currency:
  key: money          # veritabanı anahtarı
  name: kredi         # tekil görünen ad
  name-plural: kredi  # çoğul görünen ad

economy:
  starting-balance: '100'        # ilk girişte verilen bakiye
  max-balance: '1000000000'      # hesap üst sınırı
  min-transfer: '1'              # /pay için minimum tutar
  transfer-tax: 0                # yüzde vergi (0-100)
  baltop-size: 10                # /baltop satır sayısı
```

| Anahtar | Açıklama |
| --- | --- |
| `currency.key` | Veritabanında kullanılan para birimi anahtarı. Değiştirmek mevcut bakiyeleri etkiler. |
| `currency.name` / `name-plural` | Mesajlarda görünen para birimi adı. |
| `starting-balance` | Hesabı ilk kez oluşturulan oyuncunun bakiyesi. |
| `max-balance` | Bir hesabın ulaşabileceği üst sınır; aşan işlemler reddedilir. |
| `min-transfer` | `/pay` için minimum tutar. |
| `transfer-tax` | Transferden alınan yüzde vergi. Gönderen tam tutarı öder, alıcıya kesintili tutar geçer. |
| `baltop-size` | `/baltop` listesinde gösterilecek oyuncu sayısı (1-100). |

> Tutarlar **string** olarak yazılmalıdır (`'100'`). YAML sayıları `double` olarak
> yorumlanabileceği için tırnak kullanın.

## Komutlar

| Komut | Açıklama |
| --- | --- |
| `/balance [oyuncu]` | Kendi veya başka bir oyuncunun bakiyesini gösterir. Takma adlar: `/bal`, `/money`. |
| `/pay <oyuncu> <miktar>` | Çevrimiçi bir oyuncuya para gönderir. |
| `/baltop` | En yüksek bakiyeli oyuncuları listeler. |
| `/eco give\|take\|set\|reset <oyuncu> [miktar]` | Yönetici işlemleri. `reset` miktar gerektirmez. |

Tüm tutarlar Türkçe biçimde gösterilir: `1.234,50 kredi`. Giriş olarak `1000`,
`1.000,50` veya `1000.50` kabul edilir.

## İzinler

| İzin | Varsayılan | Açıklama |
| --- | --- | --- |
| `maliks.eco.balance` | true | Kendi bakiyesini görüntüler. |
| `maliks.eco.balance.others` | op | Başka oyuncuların bakiyesini görüntüler. |
| `maliks.eco.pay` | true | Para transferi yapar. |
| `maliks.eco.baltop` | true | Sıralamayı görüntüler. |
| `maliks.eco.admin` | op | `/eco` yönetim komutları. |

## Vault entegrasyonu

Vault kuruluysa MaliksEco kendini `ServicePriority.Highest` ile ekonomi sağlayıcısı olarak
kaydeder. Vault üzerinden çalışan eklentiler (kasa, dükkan, kit vb.) bakiyeleri otomatik
olarak MaliksEco'dan okur/yazar.

Vault API'si `double` kullandığı için Vault üzerinden yapılan işlemlerde 2 ondalık
basamak sınırı vardır. MaliksEco'nun kendi komutları ve API'si `BigDecimal` kullanır.

## PlaceholderAPI

PlaceholderAPI kuruluysa `maliks` genişletmesi otomatik kaydedilir:

| Placeholder | Örnek çıktı |
| --- | --- |
| `%maliks_balance%` | `1.250,00 kredi` |
| `%maliks_balance_raw%` | `1.250,00` |
| `%maliks_currency%` | `kredi` |

`%maliks_balance%` önbellekten okunur; oyuncu girişinde ve her bakiye değişiminde güncellenir.
Bu nedenle tablo/skorboard gibi sık güncellenen yerlerde güvenle kullanılabilir.

## Geliştirici API'si

Ekonomi servisi `MaliksServices` üzerinden bulunur. Modülün sınıflarına doğrudan bağımlı
olmadan yalnızca `MaliksEco`'nun API paketine derleyin (veya servisi yansıma ile arayın).

```java
EconomyService economy = api.services().find(EconomyService.class).orElse(null);
if (economy == null) {
    return; // MaliksEco yüklü değil; isteğe bağlı entegrasyonu atla
}

economy.balance(player.getUniqueId(), "money")
        .thenAccept(balance -> player.sendMessage("Bakiye: " + balance));
```

### Sözleşme

```java
CompletableFuture<BigDecimal> balance(UUID uuid, String currency);
CompletableFuture<Boolean> has(UUID uuid, String currency, BigDecimal amount);
CompletableFuture<Boolean> accountExists(UUID uuid, String currency);
CompletableFuture<Void> ensureAccount(UUID uuid, String currency);
CompletableFuture<TransactionResult> set(UUID uuid, String currency, BigDecimal amount, String reason);
CompletableFuture<TransactionResult> deposit(UUID uuid, String currency, BigDecimal amount, String reason);
CompletableFuture<TransactionResult> withdraw(UUID uuid, String currency, BigDecimal amount, String reason);
CompletableFuture<TransactionResult> transfer(
        UUID from, UUID to, String currency, BigDecimal amount, UUID actor, String idempotencyKey);
CompletableFuture<List<BalanceEntry>> top(String currency, int limit);
CompletableFuture<List<TransactionRecord>> history(UUID uuid, String currency, int limit);
```

`TransactionResult`, `success()`, `balance()` ve başarısızlıkta `reason()` taşır.
Başarısızlık nedenleri: `INSUFFICIENT_FUNDS`, `SELF_TRANSFER`, `INVALID_AMOUNT`,
`LIMIT_EXCEEDED`, `DUPLICATE_OPERATION`, `STORAGE_ERROR`.

### Önemli kurallar

- **Asenkron:** Tüm metotlar `CompletableFuture` döner. Sonucu oyuncuya göndermek için
  `api.scheduler().runSync(...)` kullanın.
- **İdempotency:** `transfer(...)` çağrısında aynı `idempotencyKey` tekrar gönderilirse
  para ikinci kez hareket etmez; `DUPLICATE_OPERATION` döner.
- **Para birimi:** Tüm işlemlerde açıkça belirtilir. Çoklu para birimi ileride mevcut
  veriyi bozmadan eklenebilir.
- **Bakiye olayı:** Her başarılı değişiklik `BalanceChangeEvent` yayınlar; dinleyiciler
  asenkron çalışır.

## Veri modeli

| Tablo | Amaç |
| --- | --- |
| `eco_accounts` | `(uuid, currency)` başına bakiye ve güncelleme zamanı. |
| `eco_transactions` | Her bakiye değişiminin denetim kaydı. |
| `eco_transfers` | İdempotency anahtarları; aynı transferin tekrarını engeller. |

Migration dosyaları: `db/sqlite/V1__init.sql`, `db/mysql/V1__init.sql`,
`db/postgres/V1__init.sql`. Yeni sürümler `V2__...` olarak eklenir.

## Güvenlik ve tutarlılık

- Transfer tek bir veritabanı işleminde (transaction) gerçekleşir; ya iki taraf da
  güncellenir ya da hiçbiri.
- Bakiyeler atomik `UPDATE ... WHERE balance >= ?` benzeri koşullarla güncellenir;
  eşzamanlı `/pay` istekleri bakiyeyi negatife düşüremez.
- Üst sınır aşımı ve yetersiz bakiye işlem öncesinde reddedilir.
- Tüm tutarlar iki ondalık basamağa indirgenir; para birimi sembolü veride tutulmaz.

## Sorun giderme

| Belirti | Çözüm |
| --- | --- |
| "MaliksCore bulunamadı" | Core'un yüklü ve etkin olduğundan emin olun. |
| Bakiye güncellenmiyor | `eco_accounts` tablosunda ilgili `uuid`/`currency` satırını kontrol edin. |
| `/pay` "Transfer tamamlanamadı" | `max-balance` sınırı veya depolama hatası olabilir; konsol günlüğüne bakın. |
| Vault eklentisi bakiyeyi görmüyor | Vault'un yüklü olduğunu ve MaliksEco'nun sağlayıcı olarak seçildiğini doğrulayın. |
