# Hatırlatıcı

[Türkçe](#türkçe) · [English](#english)

## Türkçe

İlaç, vitamin, spor ve günlük işler için çevrimdışı çalışan bir Android hatırlatma uygulaması.

### Özellikler

- Haftanın günleri, her N günde bir veya tek seferlik tekrar; günde birden çok saat
- Bildirimde **Yaptım** / **Ertele**, işaretlenmezse yeniden hatırlatma
- Hatırlatma başına açılıp kapatılabilen tam ekran ısrarcı alarm
- Bugün ekranı, geçmiş, seri sayacı, kategoriler ve renkler
- İlaç dozu, açıklama ve stok takibi; duraklatma, bitiş tarihi, sessiz saatler
- Ana ekran widget'ları
- JSON yedekleme ve geri yükleme
- Türkçe ve İngilizce arayüz, koyu tema

### Gizlilik

Uygulama internet izni istemez. Tüm veriler yalnızca telefonda tutulur; hiçbir sunucuya gönderilmez.

### İndirme

Son imzalı APK: [apk dalı](../../raw/apk/hatirlatici.apk). Kurulum adımları: [docs/install-tr.md](docs/install-tr.md).

### Derleme

Gereksinimler: JDK 17 ve Android SDK (compileSdk 35).

```sh
./gradlew :core:test :app:testDebugUnitTest   # testler
./gradlew :app:assembleRelease                # APK: app/build/outputs/apk/release/
```

İmza anahtarı depoda tutulmaz. `HATIRLATICI_KEYSTORE` ve `HATIRLATICI_KEYSTORE_PASSWORD` ortam değişkenleri yoksa
release APK standart debug anahtarıyla imzalanır. Kurulum rehberi: [docs/install-tr.md](docs/install-tr.md).

Minimum Android 8.0 (API 26), hedef Android 15 (API 35). Kotlin, Jetpack Compose, Room, Glance.

### Lisans

[MIT](LICENSE). Yazı tipleri (Inter, Space Grotesk) SIL Open Font License ile dağıtılır: [docs/fonts](docs/fonts).

## English

An offline Android reminder app for medication, vitamins, exercise and daily tasks. The interface is available in Turkish and English.

### Features

- Repeat on chosen weekdays, every N days or just once; several times per day
- **Done** / **Snooze** buttons on the notification, with a follow-up reminder if it is not marked done
- Optional persistent full-screen alarm, per reminder
- Today screen, history, streak counter, categories and colours
- Medicine dose, notes and stock count; pause, end date, quiet hours
- Home-screen widgets
- JSON backup and restore
- Turkish and English UI, dark theme

### Privacy

The app does not request internet access. All data stays on the phone and is never sent to any server.

### Download

Latest signed APK: [apk branch](../../raw/apk/hatirlatici.apk).

### Building

Requirements: JDK 17 and the Android SDK (compileSdk 35).

```sh
./gradlew :core:test :app:testDebugUnitTest   # tests
./gradlew :app:assembleRelease                # APK: app/build/outputs/apk/release/
```

The signing key is not stored in the repository. Without the `HATIRLATICI_KEYSTORE` and `HATIRLATICI_KEYSTORE_PASSWORD`
environment variables, the release APK is signed with the standard debug key.

Minimum Android 8.0 (API 26), target Android 15 (API 35). Built with Kotlin, Jetpack Compose, Room and Glance.

### License

[MIT](LICENSE). Fonts (Inter, Space Grotesk) are distributed under the SIL Open Font License: [docs/fonts](docs/fonts).
