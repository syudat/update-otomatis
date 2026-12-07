package __PAKET__.update

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import __PAKET__.R

class MainActivity : AppCompatActivity() {

    private var info: InfoPembaruan? = null
    private var sedangMengunduh = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update)
        setTitle(R.string.judul_update)
        findViewById<Button>(R.id.tombol_unduh).setOnClickListener { mulaiUnduh() }
        findViewById<Button>(R.id.tombol_kembali).setOnClickListener { finish() }
        val dariIntent = bacaDariIntent(intent)
        if (dariIntent != null) {
            tampilkan(dariIntent)
        } else {
            periksaUlang()
        }
    }

    override fun onActivityResult(kodeMinta: Int, kodeHasil: Int, data: Intent?) {
        super.onActivityResult(kodeMinta, kodeHasil, data)
        if (PemasangPembaruan.lanjutkanSetelahIzin(this, kodeMinta, kodeHasil)) {
            umumkan(getString(R.string.status_update_siap))
        }
    }

    private fun bacaDariIntent(niat: Intent): InfoPembaruan? {
        if (!niat.hasExtra("kode_versi")) return null
        val kode = niat.getIntExtra("kode_versi", 0)
        val nama = niat.getStringExtra("nama_versi") ?: return null
        val apk = niat.getStringExtra("nama_apk") ?: return null
        val pesan = niat.getStringExtra("pesan") ?: ""
        val pemilik = niat.getStringExtra("pemilik") ?: return null
        val repo = niat.getStringExtra("repo") ?: return null
        val cabang = niat.getStringExtra("cabang") ?: return null
        val interval = niat.getIntExtra("interval_detik", 0)
        val judul = niat.getStringExtra("judul_dialog") ?: "Pembaruan Tersedia"
        val batal = niat.getStringExtra("tombol_batal") ?: "Nanti"
        val pasang = niat.getStringExtra("tombol_pasang") ?: "Perbarui"
        return InfoPembaruan(kode, nama, apk, pesan, pemilik, repo, cabang, interval, judul, batal, pasang)
    }

    private fun tampilkan(data: InfoPembaruan) {
        info = data
        teks(R.id.info_versi, getString(R.string.info_update_versi, data.namaVersi))
        teks(R.id.pesan, data.pesan)
        findViewById<Button>(R.id.tombol_unduh).isEnabled = true
        umumkan(getString(R.string.status_update_tersedia))
    }

    private fun periksaUlang() {
        findViewById<Button>(R.id.tombol_unduh).isEnabled = false
        umumkan(getString(R.string.status_update_memeriksa))
        val konteks = applicationContext
        Thread {
            val hasil = PemeriksaPembaruan.periksa(konteks)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (hasil != null) {
                    tampilkan(hasil)
                } else {
                    teks(R.id.info_versi, getString(R.string.info_update_tidak_ada))
                    teks(R.id.pesan, "")
                    umumkan(getString(R.string.status_update_tidak_tersedia))
                }
            }
        }.start()
    }

    private fun mulaiUnduh() {
        val data = info ?: return
        if (sedangMengunduh) return
        sedangMengunduh = true
        findViewById<Button>(R.id.tombol_unduh).isEnabled = false
        teks(R.id.kemajuan, getString(R.string.format_kemajuan, 0))
        findViewById<ProgressBar>(R.id.kemajuan_bar).progress = 0
        umumkan(getString(R.string.status_update_mengunduh))
        PemasangPembaruan.unduhDanPasang(this, data,
            { persen ->
                teks(R.id.kemajuan, getString(R.string.format_kemajuan, persen))
                findViewById<ProgressBar>(R.id.kemajuan_bar).progress = persen
            },
            { berhasil ->
                sedangMengunduh = false
                if (berhasil) {
                    if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                        umumkan(getString(R.string.status_update_izin))
                    } else {
                        umumkan(getString(R.string.status_update_siap))
                    }
                } else {
                    findViewById<Button>(R.id.tombol_unduh).isEnabled = true
                    umumkan(getString(R.string.status_update_gagal))
                }
            }
        )
    }

    private fun teks(id: Int, nilai: String) {
        val tampilan = findViewById<TextView>(id)
        tampilan.text = nilai
        tampilan.contentDescription = nilai
    }

    private fun umumkan(nilai: String) {
        teks(R.id.status, nilai)
    }
}
