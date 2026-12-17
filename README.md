# LIMAN

Sahip oldugun cihazlara tek pencereden erisim icin local-first bir cihaz konsolu.

- Android, Windows ve Linux'ta calisir; cihazlar Tailscale uzerinden birbirine baglanir.
- Es cihazlar arasinda QR veya 6 haneli kodla eslestirme.
- Manuel pano aktarimi (metin ve gorsel) ve tek seferlik dosya gonder/al.
- VPS gibi SSH hedefleri icin SFTP, terminal ve OpenCode web arayuzune gecis.
- Merkezi sunucu yok; veriler cihazda kalir.

## Durum

- **Asama 0 tamam:** KMP iskeleti, Room veritabani, Koin, CI (yalnizca artifact).
- **Asama 1 tamam:** Gomulu Ktor dugumu, QR/kod eslestirme, pano (metin + gorsel),
  akis halinde dosya aktarimi, Quiet Instrument arayuzu, Android on plan servisi,
  masaustu tepsi simgesi ve arka plan dugumu.
- **Asama 2 tamam:** SSH/SFTP cekirdegi, uygulama ici terminal ve SFTP ekranlari,
  Android QR tarama, Android WebView ve masaustu gomulu WebView (KCEF, ilk acilista
  bilesen indirir; olmazsa tarayicida acma).
- **Asama 3 devam ediyor:** Android paylasim menusu, istege bagli PIN/biyometrik kilit,
  masaustu otomatik baslatma, yeniden deneme ve SSH kimlik dogrulama secenekleri planli.
- Ana ekranda Tailscale baglanti durumu sinyali; Android'de Tailscale uygulamasini acma
  dugmesi. Ust ekranlarda sistem geri tusu rota yiginiyla birlikte calisir.

Ayrintili plan: [`docs/plan.md`](docs/plan.md).

## Gelistirme

Ajanlar icin calisma kurallari ve komutlar: [`AGENTS.md`](AGENTS.md).

```bash
export JAVA_HOME=/home/deploy/opt/jdk21
export ANDROID_HOME=/home/deploy/opt/android-sdk
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:assembleDebug
./gradlew :shared:desktopTest
./gradlew :shared:run
```

Masaustu uygulamasi kapaninca tepsiye kuculur; cikmak icin tepsi menusundeki "Cikis"
kullanilir. Android'de uygulama acildiginda baglanti dugumu on plan servisi olarak calisir.

## Surum politikasi

GitHub Actions her push ve pull request'te yalnizca derleme yapar ve artifact yukler.
Otomatik release veya etiket olusturulmaz; surumler yalnizca acikca istendiginde `vX.Y.Z`
etiketiyle yayinlanir.
