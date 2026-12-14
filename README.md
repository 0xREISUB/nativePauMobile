# nativePauMobile

Pamukkale Üniversitesi'nin resmi PauMobil uygulamasının (web görünümü) yerine yazılmış, kişisel kullanım için yerel bir Android istemcisi. Kotlin + Jetpack Compose.

## Neler var

- Parmak iziyle otomatik giriş (şifre Android Keystore'da, biyometrik kilitli)
- Mobil Onay bildiriminde Onayla / Reddet butonları
- Ders programı, sınav takvimi, notlar ve GANO, yemek menüsü, duyurular
- EDS (Moodle): yaklaşan teslim tarihleri, dersler, ders içerikleri, dosya indirme, ödev hatırlatmaları

Resmi bir uygulama değildir; üniversiteyle bağlantısı yoktur.

## Derleme

```bash
./gradlew assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`. En az Android 12 gerekir.

## Lisans

MIT. Ayrıntılar için [LICENSE](LICENSE).
