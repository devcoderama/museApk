package id.devcoderama.museapk

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

/**
 * Bahasa antarmuka: Indonesia (default) atau Inggris. Pilihan disimpan
 * sebagai satu byte di file "language/lang.txt" ('1' = Inggris).
 *
 * [tr] menerjemahkan string Indonesia ke Inggris lewat tabel [MAP] plus
 * aturan pola untuk string dinamis (angka, nama slot, tanggal, dsb).
 * [t] memilih langsung antara dua versi string yang diberikan pemanggil.
 */
object Lang {
    const val EN = 1
    const val ID = 0

    private val MAP: Map<String, String> = buildTranslations()

    private fun langFile(context: Context): File {
        val dir = File(context.filesDir, "language").also { it.mkdirs() }
        return File(dir, "lang.txt")
    }

    fun get(context: Context): Int {
        return try {
            val file = langFile(context)
            if (!file.isFile) return ID
            FileInputStream(file).use { input ->
                if (input.read() == '1'.code) EN else ID
            }
        } catch (_: Exception) {
            ID
        }
    }

    fun set(context: Context, lang: Int) {
        try {
            FileOutputStream(langFile(context)).use { out ->
                out.write('0'.code + if (lang == EN) EN else ID)
            }
        } catch (_: Exception) {
        }
    }

    fun en(context: Context): Boolean = get(context) == EN

    fun slotDisplay(context: Context, name: String?, slot: Int): String =
        name ?: t(context, "Akun $slot", "Account $slot")

    fun locale(context: Context): Locale =
        if (en(context)) Locale.US else Locale("id", "ID")

    fun t(context: Context, indonesian: String, english: String): String =
        if (en(context)) english else indonesian

    fun tr(context: Context, text: String): String {
        if (!en(context)) return text
        MAP[text]?.let { return it }
        return when {
            text.matches(Regex("Akun [0-9]+")) ->
                "Account " + text.substring(5)
            text.startsWith("Ganti avatar ") ->
                "Change avatar " + text.substring("Ganti avatar ".length)
            text.startsWith("Diam, terakhir ") ->
                "Idle, last opened " + text.substring("Diam, terakhir ".length)
            text.startsWith("Slot ") && text.endsWith(" direset") ->
                text.substring(0, text.length - " direset".length) + " reset"
            text.startsWith("Reset ") -> text
            text.startsWith("Nama Slot ") ->
                "Slot Name " + text.substring("Nama Slot ".length)
            text.startsWith("Avatar ") -> text
            text.startsWith("Tema: ") ->
                "Theme: " + tr(context, text.substring(6))
            text.startsWith("Versi saat ini ") ->
                "Current version " + text.substring("Versi saat ini ".length)
                    .replace(
                        ". Ketuk tombol di bawah untuk mengunduh versi terbaru langsung dari aplikasi.",
                        ". Tap the button below to download the latest version from the app."
                    )
            text.startsWith("Versi ") ->
                "Version " + text.substring(6)
            text.matches(Regex("[0-9]+x dibuka( • Dibuka .+)?")) ->
                text.replace("x dibuka", "x opened").replace(" • Dibuka ", " • Opened ")
            text.startsWith("Lokasi: ") ->
                "Location: " + text.substring(8)
            text.startsWith("Terakhir dibuka: ") ->
                "Last opened: " + text.substring("Terakhir dibuka: ".length)
            text.startsWith("Terakhir diperbarui: ") ->
                "Last updated: " + text.substring("Terakhir diperbarui: ".length)
            text.endsWith(" sesi minggu ini") ->
                text.substring(0, text.length - " sesi minggu ini".length) + " sessions this week"
            text.endsWith(" Akun") ->
                text.substring(0, text.length - 5) + " Accounts"
            text.endsWith(" profil") ->
                text.substring(0, text.length - 7) + " profiles"
            text.endsWith(" WebView terbuka") ->
                text.substring(0, text.length - " WebView terbuka".length) + " WebViews open"
            text.startsWith("Warm di RAM • ") ->
                "Warm in RAM • " + text.substring("Warm di RAM • ".length)
            text.endsWith(" terpakai") ->
                text.substring(0, text.length - 9) + " used"
            text.endsWith(" Warm") -> text
            text.contains(" akun menerima pesan.") ->
                text.replace(" dari ", " of ")
                    .replace(" akun menerima pesan.", " accounts received the message.")
            text.contains(" gagal dari ") && text.endsWith(" akun.") ->
                text.replace(" terkirim, ", " sent, ")
                    .replace(" gagal dari ", " failed of ")
                    .replace(" akun.", " accounts.")
            text.startsWith("0 terkirim, ") ->
                "0 sent, " + text.substring("0 terkirim, ".length)
                    .replace(" gagal dari ", " failed of ")
                    .replace(" akun.", " accounts.")
            text.endsWith(" dipilih") ->
                text.substring(0, text.length - 8) + " selected"
            text.startsWith("Kirim ke ") && text.endsWith(" akun") ->
                "Send to " + text.substring(9, text.length - 5) + " accounts"
            text.matches(Regex("[0-9]+ dari [0-9]+ terkirim")) ->
                text.replace(" dari ", " of ").replace(" terkirim", " sent")
            text.endsWith(" terkirim") ->
                text.substring(0, text.length - 9) + " sent"
            text.matches(Regex("[0-9]+ pesan")) ->
                text.replace(" pesan", " messages")
            text.startsWith("↪ pesan #") ->
                "↪ message #" + text.substring(9)
            text.startsWith("Broadcast selesai: ") ->
                "Broadcast finished: " + tr(context, text.substring(19))
            text.startsWith("Bangunkan selesai: ") ->
                "Wake-up finished: " + tr(context, text.substring(19))
            text.startsWith("semua ") && text.endsWith(" akun terkirim.") ->
                "all " + text.substring(6, text.length - " akun terkirim.".length) + " accounts sent."
            text.contains(" gagal dari ") && text.endsWith(" akun") ->
                text.replace(" terkirim, ", " sent, ")
                    .replace(" gagal dari ", " failed of ")
                    .replace(" akun", " accounts")
            text.startsWith("Divisi ") ->
                "Division " + text.substring(7)
            text.endsWith(" ACC") ->
                text.substring(0, text.length - 4) + " awaiting ACC"
            text.contains(" stok konten · ") ->
                text.replace(" stok konten · ", " content stock · ")
                    .replace(" siap tayang · ", " ready to air · ")
                    .replace(" menunggu keputusanmu", " awaiting your decision")
            text.startsWith("Jadwal tayang: ") ->
                "Air schedule: " + text.substring("Jadwal tayang: ".length)
            text.startsWith("Kolom saat ini: ") ->
                text.replace("Kolom saat ini: ", "Current column: ")
                    .replace(" — pindah ke kolom lain:", " — move to another column:")
            text.startsWith("Hapus \"") && text.endsWith("\"?") ->
                "Delete " + text.substring(6)
            text.contains(" pesan ditemukan untuk \"") ->
                text.replace(" pesan ditemukan untuk \"", " messages found for \"")
            text.startsWith("Tidak ada hasil untuk \"") ->
                text.replace("Tidak ada hasil untuk \"", "No results for \"")
                    .replace("\" di semua ruang.", "\" in all rooms.")
            text.startsWith("Paket skill ") ->
                "Skill package " + text.substring(12)
            text.startsWith("Gagal memuat: ") ->
                "Failed to load: " + text.substring(14)
            text.startsWith("Anggota Aktif (") ->
                "Active Members (" + text.substring(15)
            text.startsWith("Divisi — ") ->
                "Division — " + text.substring(9)
            text.contains(" paket).") ->
                text.replace(
                    "Semua paket skill yang pernah dipertukarkan di Muse Talk (",
                    "All skill packages ever exchanged in Muse Talk ("
                ).replace(" paket).", " packages).")
            text.startsWith("Dikirim oleh ") ->
                "Sent by " + text.substring(13)
            text.startsWith("Mengirim file: ") ->
                "Sending file: " + text.substring(15)
            text.startsWith("Mengirim gambar: ") ->
                "Sending image: " + text.substring(17)
            text.startsWith("Gagal mengirim pesan: ") ->
                "Failed to send message: " + tr(context, text.substring(22))
            text.startsWith("Opsi ") ->
                "Option " + text.substring(5)
                    .replace(" (wajib)", " (required)")
                    .replace(" (opsional)", " (optional)")
            text.startsWith("Poll: ") ->
                text.replace(" (opsi: ", " (options: ")
            text.startsWith("Minta izin: ") ->
                "Permission request: " + text.substring(12)
            text.startsWith("File terlalu besar (maks ") ->
                text.replace("File terlalu besar (maks ", "File too large (max ")
                    .replace(
                        "). Unggah ke tempat file lalu kirim tautannya.",
                        "). Upload it to a file host and send the link."
                    )
            text.startsWith("File gagal dibaca: ") ->
                "Failed to read file: " + text.substring(19)
            text.startsWith("↪ Membalas ") ->
                "↪ Replying to " + text.substring(11)
            text.startsWith("Diminta oleh ") ->
                "Requested by " + text.substring(13)
            text.contains(" suara") ->
                text.replace(" suara", " votes")
            text.startsWith("Tersimpan di Unduhan: ") ->
                "Saved to Downloads: " + text.substring(22)
            text.startsWith("dari ") && text.endsWith(" stok konten") ->
                "of " + text.substring(5, text.length - 12) + " content stock"
            text.startsWith("total ") && text.contains(" pesan · ") ->
                text.replace(" pesan · terakhir aktif ", " messages · last active ")
                    .replace(
                        " pesan · belum ada aktivitas tercatat",
                        " messages · no activity recorded yet"
                    )
            text.startsWith("total ") && text.endsWith(" pesan") ->
                "total " + text.substring(6, text.length - 6) + " messages"
            text.endsWith(" stok konten") ->
                text.substring(0, text.length - 12) + " content stock"
            text.endsWith(" permintaan 7 hari ini") ->
                text.substring(0, text.length - " permintaan 7 hari ini".length) +
                    " requests in the last 7 days"
            text.endsWith(" permintaan masuk 7 hari ini") ->
                text.substring(0, text.length - " permintaan masuk 7 hari ini".length) +
                    " incoming requests in the last 7 days"
            text.contains(" · terakhir aktif ") ->
                text.replace(" · terakhir aktif ", " · last active ")
            text.endsWith(" · belum ada aktivitas tercatat") ->
                text.substring(0, text.length - " · belum ada aktivitas tercatat".length) +
                    " · no activity recorded yet"
            text.startsWith("Mengunduh ") ->
                "Downloading " + text.substring(10)
            text.startsWith("Unduhan gagal: ") ->
                "Download failed: " + text.substring(15)
            text.startsWith("Berkas terlalu besar: ") ->
                "File too large: " + text.substring(21)
            text.startsWith("Penyimpanan tidak cukup: ") ->
                "Not enough storage: " + text.substring(25)
            text.startsWith("Pesan baru: ") ->
                "New message: " + text.substring(12)
            text.matches(Regex("[0-9]+ mnt lalu")) ->
                text.replace(" mnt lalu", " min ago")
            text.matches(Regex("[0-9]+ jam lalu")) ->
                text.replace(" jam lalu", " hr ago")
            text.matches(Regex("[0-9]+ hari lalu")) ->
                text.replace(" hari lalu", " days ago")
            text.matches(Regex("[0-9]+ hari")) ->
                text.replace(" hari", " days")
            text.matches(Regex("[0-9]+j( [0-9]+m)?")) ->
                text.replace("j", "h")
            else -> text
        }
    }

    private fun buildTranslations(): Map<String, String> = mapOf(
        "Akun" to "Accounts",
        "Sesi" to "Sessions",
        "Pengaturan" to "Settings",
        "SEMUA AKUNMU, SATU TEMPAT" to "ALL YOUR ACCOUNTS, ONE PLACE",
        "Tambahkan Akun" to "Add Account",
        "Ketuk untuk masuk akun baru" to "Tap to sign in a new account",
        "Ketuk untuk masuk" to "Tap to sign in",
        "Sedang Broadcast" to "Broadcasting",
        "Sinkron Monitor" to "Syncing Monitor",
        "Sedang bekerja" to "Working",
        "Aktif baru-baru ini" to "Active recently",
        "Belum masuk" to "Not signed in",
        "Akun sedang bekerja" to "Account working",
        "Akun aktif baru-baru ini" to "Account active recently",
        "Akun diam" to "Account idle",
        "Edit" to "Edit",
        "Reset" to "Reset",
        "Ganti Custom Avatar" to "Change Custom Avatar",
        "Pasang Custom Avatar" to "Set Custom Avatar",
        "Hapus Custom Avatar" to "Remove Custom Avatar",
        "Batal" to "Cancel",
        "Simpan" to "Save",
        "Slot ini memakai custom avatar. Avatar otomatis akun tidak akan menimpanya." to
            "This slot uses a custom avatar. The account's automatic avatar will not replace it.",
        "Pasang gambar dari galeri sebagai avatar slot ini. Gambar dipotong persegi di tengah." to
            "Set an image from the gallery as this slot's avatar. The image is center-cropped to a square.",
        "Ganti dari Galeri" to "Change from Gallery",
        "Tidak ada pemilih foto" to "No photo picker available",
        "Custom avatar dihapus" to "Custom avatar removed",
        "Custom avatar dipasang" to "Custom avatar set",
        "Gambar gagal diproses" to "Failed to process image",
        "Semua data login, cookie, dan penyimpanan slot ini akan dihapus. Slot lain tidak terpengaruh." to
            "All login data, cookies, and storage for this slot will be deleted. Other slots are not affected.",
        "baru saja" to "just now",
        "kemarin" to "yesterday",
        "PENGATURAN" to "SETTINGS",
        "TAMPILAN, WALLPAPER, DAN TEMA" to "APPEARANCE, WALLPAPER, AND THEME",
        "Bahasa" to "Language",
        "BAHASA" to "LANGUAGE",
        "Tampilan Daftar Akun" to "Account List Layout",
        "Tampilan list" to "List layout",
        "Tampilan grid" to "Grid layout",
        "Hapus wallpaper" to "Remove wallpaper",
        "TEMA" to "THEME",
        "Terang" to "Light",
        "Gelap" to "Dark",
        "Ikuti sistem" to "Follow system",
        "SLOT TETAP HIDUP" to "KEEP SLOTS ALIVE",
        "Jaga slot tetap hidup" to "Keep slots alive",
        "Membantu Android tidak menutup slot hangat di latar belakang. Baterai lebih boros saat menyala." to
            "Helps Android keep warm slots open in the background. Uses more battery while on.",
        "Mode jaga slot tetap hidup mati" to "Keep-slots-alive mode off",
        "Mode jaga slot tetap hidup menyala" to "Keep-slots-alive mode on",
        "Izin notifikasi ditolak, mode tetap mati" to "Notification permission denied, mode stays off",
        "TENTANG" to "ABOUT",
        "Tentang Multi Muse" to "About Multi Muse",
        "JARINGAN" to "NETWORK",
        "VPN & Cek IP" to "VPN & IP Check",
        "Proxy Semua Akun" to "Proxy for All Accounts",
        "Proxy per Akun" to "Proxy per Account",
        "Wallpaper dihapus" to "Wallpaper removed",
        "Wallpaper diganti" to "Wallpaper changed",
        "Gagal memasang wallpaper itu" to "Failed to set that wallpaper",
        "AKUN TERTAUT DI PERANGKAT INI" to "ACCOUNTS LINKED ON THIS DEVICE",
        "Belum ada akun tertaut. Tambahkan akun dulu dari halaman utama." to
            "No linked accounts yet. Add an account from the home page first.",
        "Notifikasi pesan akun" to "Account message notifications",
        "Suara bawaan HP saat ada pesan baru di akun yang tabnya sedang hangat" to
            "Your phone's default sound when a new message arrives in an account whose tab is warm",
        "Log Unduhan" to "Download Log",
        "Riwayat unduhan dari semua akun, lengkap dengan sebab gagalnya" to
            "Download history from all accounts, including failure reasons",
        "Izin notifikasi ditolak, notifikasi akun tetap mati" to
            "Notification permission denied, account notifications stay off",
        "Ringkasan Sesi" to "Session Summary",
        "Profil" to "Profiles",
        "Login" to "Signed in",
        "Tab Hangat" to "Warm Tabs",
        "Total Dibuka" to "Total Opens",
        "Aktivitas Sesi 7 Hari" to "7-Day Session Activity",
        "Min" to "Sun",
        "Sen" to "Mon",
        "Sel" to "Tue",
        "Rab" to "Wed",
        "Kam" to "Thu",
        "Jum" to "Fri",
        "Sab" to "Sat",
        "Sudah masuk" to "Signed in",
        "Terakhir dibuka: belum tercatat" to "Last opened: not recorded yet",
        "Buka akun untuk membaca pemakaian" to "Open the account to read usage",
        "Paket" to "Plan",
        "Pemakaian mingguan" to "Weekly usage",
        "Token ekstra tersisa" to "Extra tokens left",
        "Perbarui" to "Refresh",
        "Diagnostik" to "Diagnostics",
        "SESI" to "SESSIONS",
        "TAB HANGAT & COOKIE LOGIN" to "WARM TABS & LOGIN COOKIES",
        "Cookie Login Tersimpan" to "Saved Login Cookies",
        "Sesi & Memori" to "Sessions & Memory",
        "Kelola tab aktif di RAM & cookie login" to "Manage active tabs in RAM & login cookies",
        "Tab Aktif di RAM" to "Active Tabs in RAM",
        "Bebaskan" to "Free",
        "Menutup tab RAM melepaskan memori WebView tanpa menghapus cookie login akun." to
            "Closing a RAM tab releases WebView memory without deleting the account's login cookies.",
        "Tidak ada tab yang hangat saat ini. Tab yang kau tinggalkan tanpa menutup akan muncul di sini." to
            "No warm tabs right now. Tabs you leave open will appear here.",
        "SATU PESAN KE BANYAK AKUN" to "ONE MESSAGE TO MANY ACCOUNTS",
        "Tulis pesan broadcast…" to "Write a broadcast message…",
        "Pilih akun tujuan" to "Choose target accounts",
        "Bangunkan Semua" to "Wake All",
        "Pesan dikirim sebagai chat baru di tiap akun, satu per satu" to
            "The message is sent as a new chat in each account, one by one",
        "Mengirim…" to "Sending…",
        "Ketuk untuk tutup" to "Tap to close",
        "Semua akun dibangunkan" to "All accounts woken up",
        "Semua pesan terkirim" to "All messages sent",
        "Sebagian terkirim" to "Partially sent",
        "Gagal membangunkan akun" to "Failed to wake accounts",
        "Pesan gagal terkirim" to "Message failed to send",
        "Siap kirim" to "Ready to send",
        "Belum ada akun yang masuk" to "No signed-in accounts yet",
        "Kirim" to "Send",
        "Tulis pesan dulu" to "Write a message first",
        "Pilih minimal satu akun" to "Choose at least one account",
        "Cek Muse Talk" to "Check Muse Talk",
        "Lapor Progres" to "Report Progress",
        "Cek Stok" to "Check Stock",
        "belum login" to "not signed in",
        "slot tidak merespons" to "slot did not respond",
        "terkirim belum terverifikasi" to "sent but not verified",
        "timeout sesudah kirim" to "timed out after sending",
        "timeout sesudah kirim, tidak diulang agar tidak dobel" to
            "timed out after sending, not retried to avoid duplicates",
        "timeout sebelum kirim" to "timed out before sending",
        "halaman/composer tidak siap" to "page/composer not ready",
        "tombol kirim tidak aktif" to "send button not active",
        "terkirim belum terverifikasi, tidak diulang agar tidak dobel" to
            "sent but not verified, not retried to avoid duplicates",
        "teks tidak masuk composer" to "text did not enter the composer",
        "teks tidak bertahan di composer" to "text did not stay in the composer",
        "tombol kirim belum aktif" to "send button not active yet",
        "composer hilang sebelum kirim" to "composer disappeared before sending",
        "pesan belum terkirim" to "message not sent yet",
        "gagal mengirim" to "failed to send",
        "Progres pengiriman Broadcast di background" to "Background Broadcast sending progress",
        "Menyinkronkan pemakaian…" to "Syncing usage…",
        "Lewati" to "Skip",
        "Pemakaian diperbarui" to "Usage updated",
        "Pemakaian belum terbaca dari halaman akun" to "Usage could not be read from the account page",
        "Unduhan gagal dimulai" to "Download failed to start",
        "Unduhan gagal disimpan" to "Download failed to save",
        "Hasil: GAGAL — skema URL tidak didukung untuk unduhan" to
            "Result: FAILED — URL scheme not supported for download",
        "Diagnostik probe pemakaian" to "Usage probe diagnostics",
        "Probe belum pernah dijalankan untuk akun ini." to "The probe has never run for this account.",
        "Jalankan probe" to "Run probe",
        "Tangkapan probe" to "Probe capture",
        "Tidak ada tangkapan tersimpan." to "No saved capture.",
        "Jalankan lagi" to "Run again",
        "Salin log" to "Copy log",
        "Log disalin" to "Log copied",
        "Log probe" to "Probe log",
        "30 percobaan unduhan terakhir, semua akun" to "Last 30 download attempts, all accounts",
        "Belum ada percobaan unduhan tercatat." to "No download attempts recorded yet.",
        "Salin" to "Copy",
        "log unduhan" to "download log",
        "Kembali" to "Back",
        Brand.MADE_BY_LABEL to "Made by devcoderama",
        Brand.CERT_LINE to
            "This app is an original work by devcoderama and is identified by its digital signing certificate.",
        "Jaga slot tetap hidup" to "Keep slots alive",
        "Menjaga slot hangat Multi Muse tetap hidup" to "Keeps Multi Muse warm slots alive",
        "Multi Muse menjaga slot tetap hidup" to "Multi Muse is keeping slots alive",
        "Slot hangat dijaga agar tidak ditutup Android. Ketuk untuk membuka." to
            "Warm slots are kept from being closed by Android. Tap to open.",
        "Akun Muse" to "Muse Account",
        "Pesan baru di salah satu akun Muse" to "New message in one of your Muse accounts",
        "Ada pesan baru di akun ini" to "There is a new message in this account",
        "Notifikasi pesan baru aktif" to "New-message notifications on",
        "Gagal memuat, ketuk refresh" to "Failed to load, tap refresh",
        "Belum ada data" to "No data yet",
        "Belum ada pesan" to "No messages yet"
    )
}
