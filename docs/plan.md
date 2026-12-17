# LIMAN - Gelistirme Plani

LIMAN, sahip olunan cihazlara tek pencereden erisim icin local-first bir cihaz konsoludur.
KDE Connect'in yerini almayi hedefler: cihazlar arasi manuel pano (metin ve gorsel) ve dosya
aktarimi, SSH/SFTP ile VPS erisimi ve cihazlardaki OpenCode web arayuzune tek tusla gecis.

## 1. Hedefler ve kapsam

### Hedeflenen platformlar

- Android telefonda uygulama.
- Windows kurulumu (masaustu uygulamasi).
- CachyOS/Linux kurulumu (masaustu uygulamasi).
- VPS: uygulama kurulmaz; SSH hedefi olarak eklenir.

Tum cihazlar arasindaki ag baglantisi Tailscale uzerinden zaten kurulu kabul edilir. Uygulama
kendi VPN'ini veya merkezi bir sunucu yazmaz.

### v1 kapsami

- Cihaz envanteri: es cihazlar (uygulama yuklu) ve SSH hedefleri.
- Es cihazlar arasi eslestirme: QR kod ve 6 haneli kod ile.
- Es cihazlar arasi manuel pano aktarimi: metin ve gorsel.
- Es cihazlar arasi tek seferlik dosya gonder/al, ilerleme ve iptal.
- Es cihazlar icin uygulama ici terminal (SSH ayari gerekmeden companion dugumu uzerinden).
- SSH hedefleri icin SFTP ile dosya aktarimi ve uygulama ici SSH terminali.
- Cihaz basina OpenCode web adresi; uygulama ici WebView ve tarayicida acma secenegi.
- Uygulama Android'de on plan servisi, masaustunde tepsi simgesi ile surekli acik kalir.
- Opsiyonel PIN/biyometrik kilit (temel surumden sonra, ayarlardan acilir).

### v1 disinda (sonraki asamalar)

- Android paylasim menusunden "Paylas -> cihaz".
- Bildirim aktarimi, klasor senkronu, otomatik kesif (mDNS).
- Surekli pano senkronu.
- Sunucu tabanli senkronizasyon veya bulut relay.

## 2. Mimari

Tek KMP kod tabani, iki Gradle modulu:

- `:shared` - `commonMain` domain, veri, protokol, UI; `jvmSharedMain` JVM ortak kodu (Ktor
  sunucusu, JSch SSH/SFTP); `androidMain` ve `desktopMain` platform baglantilari.
- `:app` - ince Android kabugu (Manifest, MainActivity, tema kaynaklari).

### Cihaz turleri

1. **Es cihaz (companion):** Uygulamanin yuklu oldugu Android, Windows ve Linux cihazlari.
   Kendi icinde Tailscale arayuzlerine bagli kucuk bir HTTP dugumu calistirir (varsayilan port
   47800). Pano, dosya aktarimlari ve uygulama ici terminal komutlari bu dugum uzerinden
   dogrudan yapilir.
2. **SSH hedefi:** VPS gibi arayuzsuz cihazlar. SSH/SFTP ile terminal ve dosya erisimi.
   Ayni makinede uygulama varsa cihaz hem es cihaz hem SSH hedefi olabilir.

### Katmanlar

```
presentation/   Compose ekranlari + ViewModel (stateIn, immutable state)
ui/             Quiet Instrument tema ve bilesenleri
domain/         Model, repository arayuzleri, use-case mantigi
data/           Room veritabani, DAO, repository uygulamalari, Koin modulleri
companion/      Eslestirme protokolu, Ktor gomulu sunucu, istemci
ssh/            JSch tabanli SSH/SFTP ve terminal oturumu (jvmSharedMain)
platform/       expect/actual: veritabani yolu, pano, dosya secici, ag adresleri, WebView
```

### Akis kurallari

- Okuma `Flow` ile DB'den UI'a akar; yazma `suspend fun`.
- Tum DB, ag, dosya ve sifreleme islemleri `Dispatchers.IO` uzerinde.
- Dosya aktarimlari akis halinde (streaming) yapilir; dosya tamami bellege alinmaz.
- Liste tablolari hafif tutulur; aktarim ilerlemesi bellek icinde `StateFlow` ile yayinlanir,
  gecmis kaydi DB'ye yazilir.
- Silme yumusaktir (`isDeleted`), her satirda `updatedAt` ve `scopeId` bulunur. Kapsam sabiti
  `local`'dir; DAO sorgulari kapsam parametresi alir.

## 3. Veri modeli

- `devices`: id, scopeId, name, kind (`companion` / `ssh`), platform, host, port, token,
  opencodeUrl, sshUser, sshPort, sshKeyRef/parola, lastSeenAt, createdAt, updatedAt, isDeleted.
- `transfers`: id, scopeId, deviceId, direction (`sent` / `received`), kind
  (`clipboard_text`, `clipboard_image`, `file`), displayName, byteCount, status, createdAt,
  updatedAt, isDeleted.
- `settings`: key, value (cihaz kimligi, cihaz adi, sunucu portu, kilit ayarlari).

Cihaz kimligi ilk acilista uretilen kalici UUID'dir. Eslestirmede her iki taraf birbirine
kendi dugumune erismek icin kullanilacak bir `token` verir; isteklerde
`Authorization: Bearer <token>` tasinir.

## 4. Eslestirme ve aktarim protokolu (v1)

Taban: `http://<tailscale-adresi>:47800` (port ayarlanabilir). Govde JSON; dosya govdesi ham
bayt akisi.

- `GET /api/v1/info` - kimlik dogrulamasiz cihaz bilgisi ve yetenek listesi.
- `POST /api/v1/pair/claim` - `{code, claimant, port, token}`. Hedef cihazda eslestirme
  oturumu acikken 6 haneli kod dogruysa cihazi kaydeder ve kendi token'ini doner.
- `GET /api/v1/clipboard` - cihazin guncel panosu (`text` veya `image` + base64).
- `POST /api/v1/clipboard` - gelen panoyu cihazin sistem panosuna yazar.
- `POST /api/v1/files?name=...` - ham govde ile dosya alir, Indirilenler/Liman altina kaydeder.
- `POST /api/v1/shell` - `{sessionId?, command}`; token'li es cihazda kabuk komutu calistirir,
  ciktisi, cikis kodu ve guncel calisma dizinini doner. Terminal bu ucu kullanir; SSH hedefi
  eklenmeden es cihazlarin komut satiri uygulama icinde acilir.

QR icerigi: `liman://pair?host=<ip>&port=<port>&code=<kod>&deviceId=<id>&name=<ad>`.
Kod 5 dakika gecerlidir ve tek kullanimliktir. Eslestirme ekranindan hem QR gosterilir hem
kod buyuk puntoyla yazilir; karsi taraf QR tarayabilir veya adres + kodu elle girebilir.

## 5. Arayuz yonu (Quiet Instrument UI)

- Monokrom editoryal izgara; siyah/beyaz/gri, en fazla bir sinyal rengi.
- Duz opak monokrom hap ve daire dugmeler; aktif durum ters cevrilmis renk.
- Ana ekran: cihaz izgarasi ve tek baskin "bu cihaz" durum paneli; dot-matrix yalnizca
  eslestirme kodu veya saat gibi tek bir vurgu icin.
- Ikonalar satir ici SVG; emoji kromda kullanilmaz.
- Her durum icin ayri ekran: bos, yukleniyor, bagli degil, hata, aktarim suruyor.
- Hareket: panel girisleri 400-600 ms ease-out, dugme basimi 150 ms 0.97 olcek; azaltilmis
  hareket destegi.

## 6. Asamalar

### Asama 0 - Teknik dogrulama

- Gradle iskeleti, Android + masaustu bos ekranin derlenmesi, CI.
- Ktor gomulu sunucunun Android ve masaustunde calismasi.
- Room KMP veritabani ve temel DAO testi.

### Asama 1 - Cekirdek es cihaz deneyimi

- Cihaz envanteri ve Room repository katmani.
- Ktor dugumu: info, eslestirme, pano, dosya uclari + istemci.
- QR uretimi, kod ile eslestirme, Android'de QR tarama.
- Pano metin + gorsel gonder/al; dosya gonder/al; aktarim gecmisi.
- Quiet Instrument tema ve cihaz ekranlari.
- Android on plan servisi; masaustu tepsi + arka plan dugumu.

### Asama 2 - SSH, SFTP ve OpenCode

- SSH hedefi ekleme/duzenleme; SFTP ile dosya gonder/al.
- Uygulama ici SSH terminali (platform terminal gorunumu + ortak JSch katmani).
- OpenCode URL alani; WebView ekrani ve tarayicida acma secenegi.

### Asama 3 - Konfor ve sertlestirme

- Android paylasim hedefi, istege bagli PIN/biyometrik kilit.
- Masaustu otomatik baslatma, bildirimler, kopan aktarimi yeniden deneme.
- Es cihaz terminalleri: SSH kullanici/parola/anahtar secimi yerine token'li companion
  shell ucu; SSH hedefleri varsayilan `~/.ssh` anahtarlariyla calisir.
- Paketleme ve imzalama ayarlari (yalnizca kullanici istediginde surum).

## 7. Uygulama durumu

- **Asama 0 - tamam:** Gradle KMP iskeleti, Room semasi (v1), tema tokenleri, CI.
- **Asama 1 - tamam:** Ktor CIO dugumu (`/api/v1/info`, `/pair/claim`, `/clipboard`,
  `/files`) ve istemcisi, eslestirme oturumu (5 dakika, tek kullanim), Room repository,
  cihaz ekrani, cihaz ekleme (eslestir / kod gir / SSH hedefi), cihaz detay (pano, dosya,
  aktarim gecmisi, OpenCode URL), Android on plan servisi + MediaStore indirme + FileProvider
  pano gorseli, masaustu tepsi + `~/Downloads/Liman` indirme.
- **Asama 2 - tamam:** JSch SSH/SFTP cekirdegi, uygulama ici terminal ve SFTP ekranlari,
  Android KameraX + ZXing QR tarama, Android WebView ve tarayicida acma. Masaustunde
  gomulu WebView KCEF (`compose-webview-multiplatform`) ile calisir; ilk acilista CEF
  bilesenlerini `~/.liman/cef-bundle` altina indirir, indirilemezse tarayicida acma ve
  yeniden deneme sunulur.
- **Asama 3 - tamam:** Android paylasim hedefi (`ACTION_SEND` metin/dosya, cihaz secimi ve
  gonderim), Ayarlar'dan istege bagli 4-6 haneli PIN ve Android biyometrik acma, masaustu
  otomatik baslatma (`.desktop` / Windows `Run` kaydi), yerel bildirimler (Android bildirim
  kanali, Linux `notify-send`), kopan dosya aktarimini bir kez otomatik yeniden deneme ve
  basarisiz aktarimlar icin elle tekrar deneme. Es cihazlarin terminali `/api/v1/shell`
  uzerinden SSH ayari olmadan calisir; SSH hedefleri `~/.ssh` anahtarlariyla calismaya devam
  eder. Ana ekranda 100.64.0.0/10 adresinden yoklanan Tailscale durum sinyali ve Android'de
  `com.tailscale.ipn.MainActivity`'yi acan hizli dugme hazir; sistem geri tusu rota
  yiginiyla birlikte ust ekrani kapatir.

## 8. Repo duzeni ve surum politikasi

- `main` her zaman derlenir ve testlerden gecer; calisma kucuk, tutarli commit'lerle ilerler.
- Commit bicimi: `type(scope): imperative summary` (lowercase, en fazla 72 karakter, emoji yok).
- Yapilan her degisiklikte ilgili dokuman ayni commit'te guncellenir.
- Surum numarasi `gradle/libs.versions.toml` icindeki `appVersion` alanindadir; her commit'te
  artirilmaz.
- **Otomatik release yoktur.** Push ve pull request'lerde GitHub Actions yalnizca derler ve
  workflow artifact'i olarak APK/paket yukler. Surf/etiket (`vX.Y.Z`) yalnizca kullanici acikca
  istediginde olusturulur.
- Dogrudan `main`'e commit yerine kisa omurlu `feat/...`, `fix/...` dallari tercih edilir;
  subagent calismalari kendi commit'leriyle ilerler.
- Derlenmis dosyalar, APK, jar ve yerel ayar dosyalari repoya girmez.
