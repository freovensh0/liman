# LIMAN

Sahip oldugun cihazlara tek pencereden erisim icin local-first bir cihaz konsolu.

- Android, Windows ve Linux'ta calisir; cihazlar Tailscale uzerinden birbirine baglanir.
- Es cihazlar arasinda QR veya 6 haneli kodla eslestirme.
- Manuel pano aktarimi (metin ve gorsel) ve tek seferlik dosya gonder/al.
- Es cihazlarin terminalini uygulama icinde acma (ek SSH ayari gerekmez).
- VPS gibi SSH hedefleri icin SFTP, terminal ve OpenCode web arayuzune gecis.
- Android paylasim menusunden cihaza metin/dosya gonderimi, istege bagli PIN/biyometrik
  kilit, masaustu otomatik baslatma ve bildirimler.
- Merkezi sunucu yok; veriler cihazda kalir.

## Durum

- **Asama 0 tamam:** KMP iskeleti, Room veritabani, Koin, CI (yalnizca artifact).
- **Asama 1 tamam:** Gomulu Ktor dugumu, QR/kod eslestirme, pano (metin + gorsel),
  akis halinde dosya aktarimi, Quiet Instrument arayuzu, Android on plan servisi,
  masaustu tepsi simgesi ve arka plan dugumu.
- **Asama 2 tamam:** SSH/SFTP cekirdegi, uygulama ici terminal ve SFTP ekranlari,
  Android QR tarama, Android WebView ve masaustu gomulu WebView (KCEF, ilk acilista
  bilesen indirir; olmazsa tarayicida acma).
- **Asama 3 tamam:** Android paylasim hedefi (`Paylas -> Liman`), Ayarlar'dan istege bagli
  PIN/biyometrik kilit, masaustu otomatik baslatma, yerel bildirimler (Android bildirim
  kanali, Linux `notify-send`), kopan dosya aktarimini otomatik yeniden deneme ve basarisiz
  aktarimlar icin elle tekrar deneme. Es cihazlarin terminali token'li companion dugumu
  uzerinden uygulama icinde acilir; SSH hedefleri `~/.ssh` anahtarlariyla calismaya devam eder.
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
