# Hatırlatıcı

İlaç, vitamin, spor ve günlük işler için çevrimdışı çalışan bir Android hatırlatma uygulaması.
*An offline Android reminder app for medication, vitamins, exercise and daily tasks (Turkish and English UI).*

## Özellikler

- Haftanın günleri, her N günde bir veya tek seferlik tekrar; günde birden çok saat
- Bildirimde **Yaptım** / **Ertele**, işaretlenmezse yeniden hatırlatma
- Hatırlatma başına açılıp kapatılabilen tam ekran ısrarcı alarm
- Bugün ekranı, geçmiş, seri sayacı, kategoriler ve renkler
- İlaç dozu, açıklama ve stok takibi; duraklatma, bitiş tarihi, sessiz saatler
- Ana ekran widget'ları
- JSON yedekleme ve geri yükleme
- Türkçe ve İngilizce arayüz, koyu tema

## Gizlilik

Uygulama internet izni istemez. Tüm veriler yalnızca telefonda tutulur; hiçbir sunucuya gönderilmez.

## Derleme

Gereksinimler: JDK 17 ve Android SDK (compileSdk 35).

```sh
./gradlew :core:test :app:testDebugUnitTest   # testler
./gradlew :app:assembleRelease                # APK: app/build/outputs/apk/release/
```

İmza anahtarı depoda tutulmaz. `HATIRLATICI_KEYSTORE` ve `HATIRLATICI_KEYSTORE_PASSWORD` ortam değişkenleri yoksa
release APK standart debug anahtarıyla imzalanır. Kurulum rehberi: [docs/install-tr.md](docs/install-tr.md).

Minimum Android 8.0 (API 26), hedef Android 15 (API 35). Kotlin, Jetpack Compose, Room, Glance.

## Lisans

[MIT](LICENSE). Yazı tipleri (Inter, Space Grotesk) SIL Open Font License ile dağıtılır: [docs/fonts](docs/fonts).
