package __PAKET__.update

import android.content.Context
import android.os.Build
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class InfoPembaruan(
    val kodeVersi: Int,
    val namaVersi: String,
    val namaApk: String,
    val pesan: String,
    val pemilik: String,
    val repo: String,
    val cabang: String,
    val intervalDetik: Int = 0,
    val judulDialog: String = "Pembaruan Tersedia",
    val tombolBatal: String = "Nanti",
    val tombolPasang: String = "Perbarui",
    val siaran: String = ""
)

object PemeriksaPembaruan {

    fun periksa(context: Context): InfoPembaruan? {
        val token = TokenPembaruan.token(context)
        val tautan = TokenPembaruan.tautanRepo(context)
        if (token.isEmpty() || tautan.isEmpty()) return null
        val bagian = tautan.trim().trimEnd('/').removeSuffix(".git").split("/")
        if (bagian.size < 2) return null
        val pemilik = bagian[bagian.size - 2]
        val repo = bagian[bagian.size - 1]
        if (pemilik.isEmpty() || repo.isEmpty() || pemilik.contains(".")) return null
        val prefs = context.getSharedPreferences("update_otomatis", Context.MODE_PRIVATE)
        val intervalTersimpan = prefs.getInt("interval_detik", 0)
        val terakhirPeriksa = prefs.getLong("terakhir_periksa", 0)
        if (intervalTersimpan > 0 && terakhirPeriksa > 0 && System.currentTimeMillis() - terakhirPeriksa < intervalTersimpan * 1000L) return null
        for (cabang in listOf("main", "master")) {
            val isi = ambilTeks("https://raw.githubusercontent.com/$pemilik/$repo/$cabang/versi.txt", token) ?: continue
            val baris = isi.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (baris.size < 3) return null
            val kode = baris[0].toIntOrNull() ?: return null
            val interval = if (baris.size >= 4) baris[3].toIntOrNull() ?: 0 else 0
            prefs.edit().putInt("interval_detik", interval).putLong("terakhir_periksa", System.currentTimeMillis()).apply()
            val siaran = ambilTeks("https://raw.githubusercontent.com/$pemilik/$repo/$cabang/siaran.txt", token)?.trim() ?: ""
            if (kode <= kodeVersiTerpasang(context)) {
                if (siaran.isEmpty()) return null
                return InfoPembaruan(kode, baris[1], baris[2], "", pemilik, repo, cabang, interval, "Pembaruan Tersedia", "Nanti", "Perbarui", siaran)
            }
            val pesan = ambilTeks("https://raw.githubusercontent.com/$pemilik/$repo/$cabang/pesan.txt", token) ?: ""
            val dialog = ambilTeks("https://raw.githubusercontent.com/$pemilik/$repo/$cabang/dialog.txt", token)
            val barisDialog = dialog?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            val judul = if (barisDialog.size >= 1) barisDialog[0] else "Pembaruan Tersedia"
            val batal = if (barisDialog.size >= 2) barisDialog[1] else "Nanti"
            val pasang = if (barisDialog.size >= 3) barisDialog[2] else "Perbarui"
            return InfoPembaruan(kode, baris[1], baris[2], pesan, pemilik, repo, cabang, interval, judul, batal, pasang, siaran)
        }
        for (cabang in listOf("main", "master")) {
            val siaran = ambilTeks("https://raw.githubusercontent.com/$pemilik/$repo/$cabang/siaran.txt", token)?.trim() ?: continue
            if (siaran.isEmpty()) continue
            return InfoPembaruan(0, "", "", "", pemilik, repo, cabang, 0, "Pembaruan Tersedia", "Nanti", "Perbarui", siaran)
        }
        return null
    }

    private fun ambilTeks(alamat: String, token: String): String? {
        var koneksi: HttpURLConnection? = null
        try {
            val url = URL(alamat)
            koneksi = url.openConnection() as HttpURLConnection
            koneksi.requestMethod = "GET"
            koneksi.setRequestProperty("Authorization", "token $token")
            koneksi.setRequestProperty("User-Agent", "UpdateOtomatis")
            koneksi.connectTimeout = 10000
            koneksi.readTimeout = 15000
            koneksi.connect()
            if (koneksi.responseCode != HttpURLConnection.HTTP_OK) return null
            val hasil = StringBuilder()
            BufferedReader(InputStreamReader(koneksi.inputStream, Charsets.UTF_8)).use { pembaca ->
                var baris = pembaca.readLine()
                while (baris != null) {
                    hasil.append(baris).append('\n')
                    baris = pembaca.readLine()
                }
            }
            return hasil.toString()
        } catch (e: Exception) {
            return null
        } finally {
            koneksi?.disconnect()
        }
    }

    fun kodeVersiTerpasang(context: Context): Int {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= 33) info.longVersionCode.toInt() else info.versionCode
        } catch (e: Exception) {
            0
        }
    }
}
