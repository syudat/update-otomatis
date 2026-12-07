package __PAKET__.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import __PAKET__.R

object PembantuPembaruan {

    fun periksaDanTampilkan(activity: Activity) {
        val konteks = activity.applicationContext
        Thread {
            val info = PemeriksaPembaruan.periksa(konteks)
            if (info != null) {
                activity.runOnUiThread {
                    if (activity.isFinishing) return@runOnUiThread
                    tampilkanPembaruanDanSiaran(activity, info)
                }
            }
        }.start()
    }

    private fun tampilkanPembaruanDanSiaran(activity: Activity, info: InfoPembaruan) {
        val adaPembaruan = info.kodeVersi > PemeriksaPembaruan.kodeVersiTerpasang(activity)
        val siaranBaru = info.siaran.isNotEmpty() && info.siaran != siaranTerakhir(activity)
        if (siaranBaru) {
            val dialogSiaran = AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.judul_siaran))
                .setMessage(info.siaran)
                .setPositiveButton(activity.getString(R.string.tombol_tutup), null)
                .create()
            dialogSiaran.setOnDismissListener {
                simpanSiaranTerakhir(activity, info.siaran)
                if (adaPembaruan && !activity.isFinishing) tampilkanDialogPembaruan(activity, info)
            }
            dialogSiaran.show()
        } else if (adaPembaruan) {
            tampilkanDialogPembaruan(activity, info)
        }
    }

    private fun tampilkanDialogPembaruan(activity: Activity, info: InfoPembaruan) {
        val judulDialog = if (info.judulDialog.isBlank()) activity.getString(R.string.dialog_update_judul) else info.judulDialog
        val tombolBatal = if (info.tombolBatal.isBlank()) activity.getString(R.string.dialog_update_nanti) else info.tombolBatal
        val tombolPasang = if (info.tombolPasang.isBlank()) activity.getString(R.string.dialog_update_perbarui) else info.tombolPasang
        AlertDialog.Builder(activity)
            .setTitle(judulDialog)
            .setMessage(activity.getString(R.string.format_dialog_update, info.namaVersi, info.pesan))
            .setPositiveButton(tombolPasang) { _, _ ->
                val niat = Intent(activity, MainActivity::class.java)
                niat.putExtra("kode_versi", info.kodeVersi)
                niat.putExtra("nama_versi", info.namaVersi)
                niat.putExtra("nama_apk", info.namaApk)
                niat.putExtra("pesan", info.pesan)
                niat.putExtra("pemilik", info.pemilik)
                niat.putExtra("repo", info.repo)
                niat.putExtra("cabang", info.cabang)
                niat.putExtra("interval_detik", info.intervalDetik)
                niat.putExtra("judul_dialog", info.judulDialog)
                niat.putExtra("tombol_batal", info.tombolBatal)
                niat.putExtra("tombol_pasang", info.tombolPasang)
                activity.startActivity(niat)
            }
            .setNegativeButton(tombolBatal, null)
            .show()
    }

    private fun siaranTerakhir(context: Context): String {
        return context.getSharedPreferences("update_otomatis", Context.MODE_PRIVATE).getString("siaran_terakhir", "") ?: ""
    }

    private fun simpanSiaranTerakhir(context: Context, teks: String) {
        context.getSharedPreferences("update_otomatis", Context.MODE_PRIVATE).edit().putString("siaran_terakhir", teks).apply()
    }
}
