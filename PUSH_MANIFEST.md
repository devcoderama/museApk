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
