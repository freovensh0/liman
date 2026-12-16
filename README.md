# LIMAN

Sahip oldugun cihazlara tek pencereden erisim icin local-first bir cihaz konsolu.

- Android, Windows ve Linux'ta calisir; cihazlar Tailscale uzerinden birbirine baglanir.
- Es cihazlar arasinda QR veya 6 haneli kodla eslestirme.
- Manuel pano aktarimi (metin ve gorsel) ve tek seferlik dosya gonder/al.
- VPS gibi SSH hedefleri icin SFTP, terminal ve OpenCode web arayuzune gecis.
- Merkezi sunucu yok; veriler cihazda kalir.

## Gelistirme

Plan, mimari ve yol haritasi: [`docs/plan.md`](docs/plan.md).
Ajanlar icin calisma kurallari ve komutlar: [`AGENTS.md`](AGENTS.md).

```bash
export JAVA_HOME=/home/deploy/opt/jdk21
export ANDROID_HOME=/home/deploy/opt/android-sdk
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:assembleDebug
./gradlew :shared:desktopTest
./gradlew :shared:run
```

## Surum politikasi

GitHub Actions her push ve pull request'te yalnizca derleme yapar ve artifact yukler.
Otomatik release veya etiket olusturulmaz; surumler yalnizca acikca istendiginde `vX.Y.Z`
etiketiyle yayinlanir.
