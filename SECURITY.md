# Güvenlik Politikası

## Desteklenen sürümler

Yalnızca en son yayınlanan sürüm güvenlik düzeltmeleri alır.

## Açık bildirimi

Lütfen güvenlik açıklarını herkese açık issue olarak **açmayın**.

Bildirim için:

1. GitHub üzerinden **private vulnerability report** gönderin
   (Security sekmesi → "Report a vulnerability"), veya
2. Depo sahibine doğrudan ulaşın.

Bildiriminizde şunları ekleyin:

- Etkilenen modül ve sürüm
- Yeniden üretme adımları
- Olası etki (veri sızıntısı, yetki yükseltme, uzaktan kod çalıştırma vb.)
- Varsa önerilen düzeltme

48 saat içinde ilk yanıtı, 7 gün içinde değerlendirme sonucunu hedefliyoruz.

## Kapsam

- Ekonomi işlemlerinde bakiye manipülasyonu
- Yetki kontrolü atlatma (`maliks.*` izinleri)
- SQL enjeksiyonu ve veri sızıntısı
- Eklenti komutlarında uzaktan kod çalıştırma
