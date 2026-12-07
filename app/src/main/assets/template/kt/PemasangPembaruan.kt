package __PAKET__.update

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object PemasangPembaruan {

    const val KODE_MINTA_IZIN = 9001

    private var berkasTertunda: File? = null
    private val utama = Handler(Looper.getMainLooper())

    fun unduhDanPasang(activity: Activity, info: InfoPembaruan, saatKemajuan: (Int) -> Unit, saatSelesai: (Boolean) -> Unit) {
        Thread {
            val berkas = unduh(activity, info, saatKemajuan)
            if (berkas == null) {
                utama.post { saatSelesai(false) }
                return@Thread
            }
            utama.post {
                pasang(activity, berkas)
                saatSelesai(true)
            }
        }.start()
    }

    private fun unduh(activity: Activity, info: InfoPembaruan, saatKemajuan: (Int) -> Unit): File? {
        val token = TokenPembaruan.token(activity)
        val alamat = "https://raw.githubusercontent.com/${info.pemilik}/${info.repo}/${info.cabang}/${info.namaApk}"
        var koneksi: HttpURLConnection? = null
        try {
            val url = URL(alamat)
            koneksi = url.openConnection() as HttpURLConnection
            koneksi.requestMethod = "GET"
            koneksi.setRequestProperty("Authorization", "token $token")
            koneksi.setRequestProperty("User-Agent", "UpdateOtomatis")
            koneksi.connectTimeout = 15000
            koneksi.readTimeout = 30000
            koneksi.connect()
            if (koneksi.responseCode != HttpURLConnection.HTTP_OK) return null
            val total = koneksi.contentLength
            val dasar = activity.getExternalFilesDir(null) ?: activity.filesDir
            val folder = File(dasar, "update")
            if (!folder.exists()) folder.mkdirs()
            val berkas = File(folder, info.namaApk)
            koneksi.inputStream.use { masuk ->
                FileOutputStream(berkas).use { keluar ->
                    val bufer = ByteArray(8192)
                    var dibaca: Int
                    var terkumpul = 0L
                    var persenTerakhir = -1
                    while (masuk.read(bufer).also { dibaca = it } != -1) {
                        keluar.write(bufer, 0, dibaca)
                        terkumpul += dibaca
                        if (total > 0) {
                            val persen = ((terkumpul * 100) / total).toInt()
                            if (persen != persenTerakhir) {
                                persenTerakhir = persen
                                val p = persen
                                utama.post { saatKemajuan(p) }
                            }
                        }
                    }
                }
            }
            return berkas
        } catch (e: Exception) {
            return null
        } finally {
            koneksi?.disconnect()
        }
    }

    fun pasang(activity: Activity, berkas: File) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            berkasTertunda = berkas
            val niat = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            niat.data = Uri.parse("package:" + activity.packageName)
            activity.startActivityForResult(niat, KODE_MINTA_IZIN)
            return
        }
        bukaPemasang(activity, berkas)
    }

    fun lanjutkanSetelahIzin(activity: Activity, kodeMinta: Int, kodeHasil: Int): Boolean {
        if (kodeMinta != KODE_MINTA_IZIN) return false
        val berkas = berkasTertunda
        berkasTertunda = null
        if (berkas != null && berkas.exists() && (Build.VERSION.SDK_INT < 26 || activity.packageManager.canRequestPackageInstalls())) {
            bukaPemasang(activity, berkas)
        }
        return true
    }

    private fun bukaPemasang(activity: Activity, berkas: File) {
        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", berkas)
        val niat = Intent(Intent.ACTION_VIEW)
        niat.setDataAndType(uri, "application/vnd.android.package-archive")
        niat.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        niat.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(niat)
    }
}
