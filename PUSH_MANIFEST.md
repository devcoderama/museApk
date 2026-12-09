# PUSH MANIFEST — museApk

Repo tujuan: https://github.com/devcoderama/museApk (kosong, public, branch `main`).
Push dilakukan parent di giliran normal (push dari background gagal).
Semua file di bawah ini adalah TEKS — dorong lewat `github push-files` CLI
(`--source-dir ~/workspace/museApk` + NUL-delimited `--paths-file`).

## JANGAN di-push

- `local.properties` (path SDK lokal, gitignored)
- `app/build/`, `.kotlin/`, `.gradle/` (artefak build)
- `gradle/wrapper/gradle-wrapper.jar` — BINER, tidak bisa lewat push-files CLI;
  upload lewat GitHub web UI (Add file → Upload files) setelah push teks masuk.
- `PremiumIntroActivity.kt` — DIHAPUS (paywall). Jangan ikutkan; pastikan tidak
  ada di repo. (File asli masih bisa dipulihkan dari trash lokal bila perlu:
  trash_id `20261209-092511-baeedf74bf154240ad3c0231431be417`.)
- `.github/workflows/` — file workflow GitHub Actions TIDAK bisa lewat
  push-files CLI (GitHub App diblokir untuk path itu); workflow dibuat/dikelola
  lewat web UI GitHub. Salinan lokal ada di `.github/workflows/build-release.yml`.

## GitHub Actions secrets (dibuat via web UI, 9 Des 2026 — NILAI TIDAK DICATAT DI SINI)

- `ANDROID_KEYSTORE_BASE64` — keystore rilis (base64), dari
  `~/workspace/android-build/signing/museapk-release.jks`
- `KEYSTORE_PASSWORD` + `KEY_PASSWORD` — kata sandi keystore/kunci, dari
  `~/workspace/android-build/signing/museapk-release.pass` (mode 600)
- Workflow `.github/workflows/build-release.yml`: tiap push ke `main` build
  release APK bertanda tangan (keystore sama → key tidak ganti-ganti) +
  upload artifact + publish otomatis ke GitHub Release rolling `latest`
  (prerelease, APK selalu yang terbaru); push tag `v*` → buat GitHub Release
  berversi berisi APK.

## File yang di-push (68 file teks)

### Root
- `.gitignore`
- `PUSH_MANIFEST.md` (file ini)
- `settings.gradle.kts`
- `gradle.properties` (berisi `android.useAndroidX=true` — wajib untuk webkit)
- `gradlew`
- `gradlew.bat`
- `gradle/wrapper/gradle-wrapper.properties`

### app/
- `app/build.gradle.kts` (AGP 8.5.2, Kotlin 2.0.20, compileSdk/targetSdk 35,
  minSdk 28, `androidx.webkit:webkit:1.18.0`)
- `app/src/main/AndroidManifest.xml`

### Kotlin (45 file, 13.005 baris)
- `app/src/main/java/id/devcoderama/museapk/Acc1Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc2Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc3Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc4Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc5Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc6Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc7Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc8Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc9Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/Acc10Activity.kt`
- `app/src/main/java/id/devcoderama/museapk/AccNotify.kt`
- `app/src/main/java/id/devcoderama/museapk/AddAccountDrawable.kt`
- `app/src/main/java/id/devcoderama/museapk/AppTheme.kt`
- `app/src/main/java/id/devcoderama/museapk/AuroraBackground.kt`
- `app/src/main/java/id/devcoderama/museapk/BaseAccountActivity.kt`
- `app/src/main/java/id/devcoderama/museapk/BottomNav.kt`
- `app/src/main/java/id/devcoderama/museapk/Brand.kt`
- `app/src/main/java/id/devcoderama/museapk/BroadcastActivity.kt`
- `app/src/main/java/id/devcoderama/museapk/BroadcastService.kt`
- `app/src/main/java/id/devcoderama/museapk/BroadcastStore.kt`
- `app/src/main/java/id/devcoderama/museapk/CardDrawable.kt`
- `app/src/main/java/id/devcoderama/museapk/DiagnosticsActivity.kt`
- `app/src/main/java/id/devcoderama/museapk/DownloadLog.kt`
- `app/src/main/java/id/devcoderama/museapk/DownloadLogActivity.kt`
- `app/src/main/java/id/devcoderama/museapk/FormStyle.kt`
- `app/src/main/java/id/devcoderama/museapk/GlassEdge.kt`
- `app/src/main/java/id/devcoderama/museapk/KeepAliveService.kt`
- `app/src/main/java/id/devcoderama/museapk/Lang.kt`
- `app/src/main/java/id/devcoderama/museapk/LauncherStore.kt`
- `app/src/main/java/id/devcoderama/museapk/LoadingMark.kt`
- `app/src/main/java/id/devcoderama/museapk/MainActivity.kt`
- `app/src/main/java/id/devcoderama/museapk/MonitorTab.kt`
- `app/src/main/java/id/devcoderama/museapk/MotionFx.kt`
- `app/src/main/java/id/devcoderama/museapk/MuseTalkActivity.kt` (BARU — ganti PremiumIntroActivity)
- `app/src/main/java/id/devcoderama/museapk/NavAnim.kt`
- `app/src/main/java/id/devcoderama/museapk/PlaceholderDrawable.kt`
- `app/src/main/java/id/devcoderama/museapk/ProxyHelper.kt` (BARU — 94 baris)
- `app/src/main/java/id/devcoderama/museapk/ProxyStore.kt` (BARU — 96 baris)
- `app/src/main/java/id/devcoderama/museapk/SesiTab.kt`
- `app/src/main/java/id/devcoderama/museapk/SettingsTab.kt`
- `app/src/main/java/id/devcoderama/museapk/SlotStore.kt`
- `app/src/main/java/id/devcoderama/museapk/SwipeTabFrame.kt`
- `app/src/main/java/id/devcoderama/museapk/TabPage.kt`
- `app/src/main/java/id/devcoderama/museapk/UsageParser.kt`
- `app/src/main/java/id/devcoderama/museapk/WorkStatusStore.kt`

### Resources (14 file)
- `app/src/main/res/anim/emphasized.xml`
- `app/src/main/res/anim/modal_scale_in.xml`
- `app/src/main/res/anim/modal_scale_out.xml`
- `app/src/main/res/anim/pop_in.xml`
- `app/src/main/res/anim/pop_out.xml`
- `app/src/main/res/anim/push_in.xml`
- `app/src/main/res/anim/push_out.xml`
- `app/src/main/res/anim/sheet_down.xml`
- `app/src/main/res/anim/sheet_up.xml`
- `app/src/main/res/drawable/aurora_window.xml`
- `app/src/main/res/drawable/ic_launcher_background.xml`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/values/styles.xml`

## APK hasil build lokal (9 Des 2026, TIDAK di-push — instal dari file / GitHub Releases)

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
  6.254.799 byte, package `id.devcoderama.museapk.debug`, label `museApk`
  SHA-256: `b749fafe75373cde4096467be8bd2583893cb5c0e94c938705c82160ac69ea7a`
- Release (sejak 9 Des 16:46 WIB: ABI split — 2 file): `app/build/outputs/apk/release/`
  - `app-arm64-v8a-release.apk` + `app-universal-release.apk`, masing-masing
    3.350.197 byte (ukuran sama — aplikasi tanpa native .so, jadi isi kedua
    file identik; split tetap dibuat sesuai permintaan)
  - package `id.devcoderama.museapk`, versionCode 1, versionName 1.0.0,
    label `museApk`
  - Signer SHA-1: `6F:97:E0:35:54:2D:50:AC:0B:43:8D:AF:DE:99:81:DF:23:B6:AC:4D`
  (keystore persisten `~/workspace/android-build/signing/museapk-release.jks`,
  alias `museapk`)
  - Release pertama (single `app-release.apk`, SHA-256
    `fe8232dda659b5458ca71cbbf0a8ee54786f9fcd8920b53eb20cf5d4f65e1968`)
    sudah diganti skema split; jangan cari file itu di build baru.

## Verifikasi build (9 Des 2026)

- `assembleDebug`: BUILD SUCCESSFUL (1m 47s) — hanya warning deprecation.
- `assembleRelease`: BUILD SUCCESSFUL (3m 17s).
- DEX release berisi `MuseTalkActivity`, `ProxyHelper`, `ProxyStore`,
  `ProxyStore$ProxyType`; `PremiumIntroActivity` 0 referensi.
- Grep `app/src/main/`: tidak ada lagi `PremiumIntroActivity`, `lynk.id`,
  `fnatyx`, `Checkout Pro`, `Fitur Versi Pro`, `Mohon maaf bosku`.


## 2026-12-09 ~18:15 WIB — Signing saga selesai, rilis `latest` terbit
- Akar masalah (Run #10/#11): perintah build di workflow TIDAK mengirim `-PmuseapkKeyAlias` — hanya 3 dari 4 properti. Guard di `build.gradle.kts` mensyaratkan keempatnya, jadi `storeFile` tidak pernah di-set → `SigningConfig "release" is missing required property "storeFile"`. Laporan awal soal AAPT `color/white` TERBUKTI SALAH (log lengkap Run #10: 0 baris AAPT/white/color) — jangan pakai laporan itu lagi.
- Keystore terbukti valid di runner: 2682 byte, sha256 `1ae6a3904a054a25f3730676e3cc7f9b0c242a7484e83d52a3655f9ff210e531`, alias `museapk`, fingerprint SHA-256 `92:A0:28:94:...:83:88`.
- Perbaikan workflow: tambah `"-PmuseapkKeyAlias=museapk"` (commit `d3e6854`, "Fix signing: pass museapkKeyAlias to Gradle").
- Metode keystore final: file terenkripsi AES-256 di repo `keystore/release.keystore.enc.b64` (3.608 byte) + secret `KEYSTORE_DECRYPT_PASSWORD`; secret base64 lama `ANDROID_KEYSTORE_BASE64` tidak lagi dipakai (jangan hapus tanpa izin Rams). Nilai secret TIDAK dicatat di sini.
- `app/src/main/res/values/colors.xml` (white #FFFFFF, commit `29ce2111`) ditambahkan berdasarkan laporan AAPT yang salah — tidak berbahaya, dibiarkan.
- Rilis `latest` diterbitkan 9 Des 2026 18:15 WIB dari BUILD LOKAL (bukan Actions): `app-arm64-v8a-release.apk` + `app-universal-release.apk`, masing-masing 3.350.413 byte, signer SHA-1 `6F:97:E0:35:54:2D:50:AC:0B:43:8D:AF:DE:99:81:DF:23:B6:AC:4D` terverifikasi via apksigner. Link: https://github.com/devcoderama/museApk/releases/tag/latest
- Pelajaran: build lokal dengan keystore yang sama (sha256 cocok) jauh lebih cepat + error langsung kelihatan di terminal — pakai jalur ini untuk rilis darurat; Actions tetap untuk otomatisasi.
- Sisa housekeeping: hapus `/tmp/museapk-keystore.b64` bila masih ada; hapus step diagnostik sementara dari workflow setelah satu run hijau terverifikasi.


## 2026-12-09 ~18:20 WIB — Wallpaper: 5 preset bawaan + custom + hapus (KODE SUDAH ADA, ASET JPG MENUNGGU UPLOAD BROWSER)
- TEMUAN: fitur wallpaper ternyata SUDAH lengkap di rewrite dan SUDAH ADA di repo — SettingsTab.kt, MainActivity.kt, LauncherStore.kt, Lang.kt lokal byte-identik dengan remote (diff 0 byte, diverifikasi via raw GitHub). Jadi TIDAK ADA file teks yang diubah dan TIDAK ADA push yang dilakukan di tugas ini.
- Yang sudah ada di kode: grid 3 kolom 5 preset (BUILTIN_WALLPAPERS: wp1-rumput, wp2-van, wp3-bulan, wp4-awan, wp5-lavender), tap preset -> center-crop ke ukuran layar -> simpan filesDir/launcher/wallpaper.jpg (JPEG 88, via .tmp + rename atomik), toast "Wallpaper diganti"/"Gagal memasang wallpaper itu"; tombol "Custom Wallpaper" (ACTION_OPEN_DOCUMENT, REQ 42) dengan crop+save yang sama; baris "Hapus wallpaper" hanya bila LauncherStore.hasWallpaper (file ada + length > 0); MainActivity.makeBackground() memakai wallpaper.jpg (cache Bitmap + invalidasi bila lastModified berubah, overlay tema) bila ada, kalau tidak AuroraBackground; tampil di belakang MainActivity DAN Settings (root background, page background null). String ID/EN ada di Lang.kt.
- AKAR MASALAH laporan user (grid kosong): 5 JPG aset TIDAK ADA di repo (raw GitHub wp1-rumput.jpg = 404) karena biner tidak bisa lewat push-files — jadi APK hasil Actions tidak berisi aset, builtinThumb() null semua. Aset dibuat fresh (AI-generated, BUKAN salinan APK asli): wp1–wp4 sudah ada lokal, wp5-lavender.jpg dibuat di tugas ini (lavender field, 1152x2048 JPEG, 671.399 byte). Semua 5 JPG kini lokal 1152x2048; sidecar media-generation-*.json SUDAH DIHAPUS dari assets dir (tidak boleh ikut APK).
- BUILD LOKAL (release, 9 Des 2026 ~18:20 WIB): BUILD SUCCESSFUL (24 dtk, 6 executed/39 up-to-date). APK app-arm64-v8a-release.apk + app-universal-release.apk, masing-masing 6.043.687 byte, SHA-256 identik `56fd4a1ab2886327c3c22081c1933b52823d86525f336f3da796f1ad800b1e0b`. `unzip -l` membuktikan kelima JPG ADA di dalam APK (assets/wallpapers/). apksigner verify exit 0 kedua APK, SHA-1 `6F:97:E0:35:54:2D:50:AC:0B:43:8D:AF:DE:99:81:DF:23:B6:AC:4D` (SHA-256 cert `92:A0:28:94:...:83:88`).
- TINDAK LANJUT WAJIB (browser, bukan agen ini): upload 5 JPG (wp1-rumput, wp2-van, wp3-bulan, wp4-awan, wp5-lavender) ke `app/src/main/assets/wallpapers/` di repo via web UI GitHub, baru Actions build berikutnya berisi wallpaper dan grid tampil. Sampai itu dilakukan, rilis `latest` dari Actions tetap tanpa wallpaper (rilis lokal di atas SUDAH berisi wallpaper).

- 2026-12-09 ~18:23 WIB: **Run #12 TETAP GAGAL signing** (storeFile missing) meski `-PmuseapkKeyAlias=museapk` sudah ditambah (commit d3e6854). **Reproduksi lokal perintah PERSIS workflow** (`gradle clean assembleRelease "-PmuseapkStoreFile=$PWD/release.keystore"` + keempat flag -P, keystore disalin ke $PWD/release.keystore) → **BUILD SUCCESSFUL 1 mnt**. Kesimpulan: build.gradle.kts + flag benar; kegagalan spesifik lingkungan runner GitHub Actions (bukan kode). Salinan keystore di project sudah dihapus sesudah tes. Diagnosis lanjut: tambah print diagnostik config-time (panjang/blank tiap properti) ATAU ubah signing config baca keystore dari rootProject.file + password dari env. Rilis `latest` tidak terdampak (terbit via build lokal).
- 2026-12-09 ~18:20 WIB: **Wallpaper: aslinya digelapkan 50%.** MainActivity asli makeBackground() = LayerDrawable [bitmap wallpaper, ColorDrawable(theme.bg alpha 0x80)]. Build kita tampil full-bright → "terang banget". Fix dimming 50% ditugaskan ke worker fitur wallpaper (subagent 514d9e22) — jangan rilis wallpaper tanpa dimming ini.


## 2026-12-09 ~18:25 WIB — Wallpaper: dimming 50% diperbaiki untuk mode terang
- KELUHAN USER: wallpaper custom di build kita tampil TERANG BANGET + nge-washout UI, sementara di aplikasi asli gelap/smooth.
- TEMUAN: makeBackground() sudah punya LayerDrawable [bitmap, ColorDrawable(theme.bg alpha 0x80)] — port yang sama persis dengan aslinya (bg tema asli = rewrite, identik: Obsidian -16118776, gelap -15462369, terang -724486). Tapi di MODE TERANG, bg tema = 0xFFF4F4F2 (hampir putih) → overlay 50% justru MENCERAHKAN wallpaper. Bukti numerik (PIL, mean luminance): wp3-bulan raw 59,9 → overlay lama mode terang 151,2 (+152%!); wp1-rumput raw 161,3 → 201,9 (+25%). Itulah washout-nya. Preview: /tmp/wp3-dimming-check.jpg (mentah | lama-terang | baru | gelap).
- PERBAIKAN (MainActivity.makeBackground): overlay = theme.bg alpha 0x80 bila tema gelap (perilaku asli, tidak berubah); bila tema terang → hitam 50% (#80000000 = Int.MIN_VALUE). Verifikasi numerik: wp3-bulan → 29,2 (-51%), wp1-rumput → 79,9 (-50%); mode gelap tetap -35%/-45% seperti aslinya.
- BUILD LOKAL (release, ~18:25 WIB): BUILD SUCCESSFUL (26 dtk). APK arm64 + universal masing-masing 6.043.715 byte, SHA-256 `46511551271ec7ea5ad411ca1b27cd869282b36f67545191b6d22a7a377ea527`. apksigner verify exit 0, SHA-1 `6F:97:E0:35:54:2D:50:AC:0B:43:8D:AF:DE:99:81:DF:23:B6:AC:4D`.
- CATATAN JUJUR: bila user tetap di mode gelap dan wallpaper custom-nya foto yang memang sangat terang, hasil akhir tetap lebih terang daripada wallpaper bawaan asli yang gelap (wp3 raw cuma 59,9) — itu sifat gambar sumbernya, bukan overlay. Overlay 50% sudah sesuai perilaku asli.
- SISA: 5 JPG aset masih menunggu upload browser ke repo (lihat entri sebelumnya) — tanpa itu, grid preset di build Actions tetap kosong.

- 2026-12-09 18:27 WIB: **5 JPG wallpaper masuk repo** — commit `43d6b2a` "Add built-in wallpaper images (5 presets)" (via web UI, branch main, folder app/src/main/assets/wallpapers/). **Rilis `latest` diperbarui** — APK lama (3,2 MB, sha256 9da0be…) dihapus, diganti APK baru Build 2 (6.043.715 byte, sha256 46511551…, signer SHA-1 6F:97:E0:35:…:AC:4D terverifikasi lokal) yang berisi 5 wallpaper + fix dimming. Tag/judul/catatan rilis tidak berubah. Push JPG memicu run Actions baru — diperkirakan gagal signing seperti Run #12 (tidak menyentuh rilis).

- 2026-12-09 ~18:33 WIB: **Rename display name → "Multi Muse" + 5 wallpaper anime baru.** Brand.kt APP_NAME/BASE_NAME/FOOTER_LABEL → "Multi Muse" / "Multi Muse by devcoderama" (header jadi "MULTI MUSE", footer "MULTI MUSE by devcoderama"); AndroidManifest 2x android:label → "Multi Muse"; Lang.kt 3 string + call site SettingsTab "Tentang Multi Muse" + KeepAliveService judul notifikasi; SettingsTab catatan VPN; BroadcastService nama channel notifikasi. TIDAK diubah: package/namespace/applicationId (id.devcoderama.museapk), nama class/file, tagline "SEMUA AKUNMU, SATU TEMPAT", JS bridge names, wake-lock tag. Wallpaper baru (timpa nama file lama): wp1 pantai senja 749.543 B (1120x2240), wp2 kota neon 686.810 B, wp3 sakura 681.770 B, wp4 fantasi pedang sihir 765.957 B, wp5 kafe 682.413 B (lainnya 1152x2048) — verifikasi visual OK, tanpa teks. Build lokal release: BUILD SUCCESSFUL 43 dtk, 2 APK 6.917.659 byte, SHA-256 c35bede59…, signer SHA-1 6F:97:E0:35:…:AC:4D ✓, application-label 'Multi Muse', package tetap id.devcoderama.museapk v1.0.0. JPG baru + APK baru masih perlu upload via web UI (JPG ke app/src/main/assets/wallpapers/, APK ke rilis latest).
