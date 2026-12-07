package com.kausar.updateotomatis

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.kausar.updateotomatis.databinding.ActivityDetailBinding
import java.io.File
import java.io.FileOutputStream

class DetailAplikasiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailBinding
    private var posisi: Int = -1
    private var aplikasi: AplikasiTerkelola? = null
    private var apkTerpilih: File? = null
    private var namaVersiApk: String = ""
    private var sedangMengirim = false

    private val pilihApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) salinApk(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        posisi = intent.getIntExtra("posisi", -1)
        val daftar = PenyimpananAplikasi.muatDaftar(this)
        if (posisi < 0 || posisi >= daftar.size) {
            finish()
            return
        }
        aplikasi = daftar[posisi]
        val a = aplikasi!!
        binding.teksNama.text = a.nama
        binding.editJudulDialog.setText(a.judulDialog)
        binding.editTombolBatal.setText(a.tombolBatal)
        binding.editTombolPasang.setText(a.tombolPasang)
        binding.editPesan.setText(a.pesanTerakhir)
        tampilkanInterval()
        binding.tombolInterval.setOnClickListener { pilihInterval() }
        binding.tombolLampirkan.setOnClickListener {
            pilihApk.launch(arrayOf("application/vnd.android.package-archive"))
        }
        binding.tombolKirim.setOnClickListener { kirimPembaruan() }
        binding.tombolPasangApk.setOnClickListener {
            val berkas = apkTerpilih
            if (berkas != null && berkas.exists()) PemasangApk.pasang(this, berkas)
        }
        binding.tombolKembali.setOnClickListener { finish() }
        muatVersiSaatIni()
        tampilkanJenis()
    }

    override fun onActivityResult(kodeMinta: Int, kodeHasil: Int, data: Intent?) {
        super.onActivityResult(kodeMinta, kodeHasil, data)
        PemasangApk.lanjutkanSetelahIzin(this, kodeMinta, kodeHasil)
    }

    private fun tampilkanInterval() {
        val a = aplikasi ?: return
        binding.teksInterval.text = getString(R.string.format_interval, labelInterval(a.intervalDetik))
    }

    private fun labelInterval(detik: Int): String {
        return when (detik) {
            30 -> getString(R.string.interval_30detik)
            60 -> getString(R.string.interval_1menit)
            300 -> getString(R.string.interval_5menit)
            900 -> getString(R.string.interval_15menit)
            3600 -> getString(R.string.interval_1jam)
            86400 -> getString(R.string.interval_1hari)
            else -> getString(R.string.interval_hanya_buka)
        }
    }

    private fun pilihInterval() {
        val pilihan = arrayOf(
            getString(R.string.interval_30detik),
            getString(R.string.interval_1menit),
            getString(R.string.interval_5menit),
            getString(R.string.interval_15menit),
            getString(R.string.interval_1jam),
            getString(R.string.interval_1hari),
            getString(R.string.interval_hanya_buka)
        )
        val nilai = intArrayOf(30, 60, 300, 900, 3600, 86400, 0)
        val a = aplikasi ?: return
        var terpilih = nilai.indexOf(a.intervalDetik)
        if (terpilih < 0) terpilih = 6
        AlertDialog.Builder(this)
            .setTitle(R.string.judul_interval)
            .setSingleChoiceItems(pilihan, terpilih) { dialog, mana ->
                a.intervalDetik = nilai[mana]
                simpanAplikasi()
                tampilkanInterval()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.tombol_batal, null)
            .show()
    }

    private fun simpanAplikasi() {
        val a = aplikasi ?: return
        val daftar = PenyimpananAplikasi.muatDaftar(this)
        if (posisi < 0 || posisi >= daftar.size) return
        daftar[posisi] = a
        PenyimpananAplikasi.simpanDaftar(this, daftar)
    }

    private fun muatVersiSaatIni() {
        val a = aplikasi ?: return
        val bagian = a.repoFile.split("/")
        if (bagian.size < 2) return
        val token = PenyimpananAplikasi.token(this)
        Thread {
            try {
                val berkas = GithubApi.bacaBerkas(bagian[0], bagian[1], "versi.txt", token)
                val baris = berkas?.isi?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                runOnUiThread {
                    if (baris.size >= 2) {
                        binding.teksVersi.text = getString(R.string.format_versi, baris[0], baris[1])
                    } else {
                        binding.teksVersi.text = getString(R.string.versi_belum_ada)
                    }
                }
            } catch (e: GalatToken) {
                runOnUiThread { binding.teksVersi.text = getString(R.string.token_salah) }
            } catch (e: GalatJaringan) {
                runOnUiThread { binding.teksVersi.text = getString(R.string.tidak_ada_internet) }
            } catch (e: Throwable) {
            }
        }.start()
    }

    private fun salinApk(uri: Uri) {
        Thread {
            try {
                val namaBerkas = namaBerkasDariUri(uri) ?: "aplikasi.apk"
                val folder = File(cacheDir, "apk")
                if (!folder.exists()) folder.mkdirs()
                val tujuan = File(folder, namaBerkas)
                contentResolver.openInputStream(uri)?.use { masuk ->
                    FileOutputStream(tujuan).use { keluar ->
                        val bufer = ByteArray(8192)
                        var dibaca: Int
                        while (masuk.read(bufer).also { dibaca = it } != -1) {
                            keluar.write(bufer, 0, dibaca)
                        }
                    }
                }
                val info = packageManager.getPackageArchiveInfo(tujuan.absolutePath, PackageManager.GET_META_DATA)
                namaVersiApk = info?.versionName ?: ""
                apkTerpilih = tujuan
                runOnUiThread {
                    binding.teksApk.text = getString(R.string.apk_terpilih_detail, namaBerkas, namaVersiApk)
                    binding.tombolKirim.isEnabled = true
                    tampilkanJenis()
                }
            } catch (e: Exception) {
                runOnUiThread { binding.teksStatus.text = getString(R.string.apk_gagal_dibaca) }
            }
        }.start()
    }

    private fun namaBerkasDariUri(uri: Uri): String? {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { kursor ->
                val kolom = kursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (kolom >= 0 && kursor.moveToFirst()) kursor.getString(kolom) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun tampilkanJenis() {
        val adaApk = apkTerpilih != null && apkTerpilih!!.exists()
        binding.teksJenis.text = if (adaApk) getString(R.string.jenis_pembaruan) else getString(R.string.jenis_siaran)
    }

    private fun kirimPembaruan() {
        val a = aplikasi ?: return
        if (sedangMengirim) return
        val berkas = apkTerpilih
        val adaApk = berkas != null && berkas.exists()
        if (berkas != null && berkas.exists() && berkas.length() > 50L * 1024L * 1024L) {
            binding.teksStatus.text = getString(R.string.apk_terlalu_besar)
            return
        }
        sedangMengirim = true
        val pesan = binding.editPesan.text.toString()
        a.pesanTerakhir = pesan
        simpanAplikasi()
        binding.tombolKirim.isEnabled = false
        binding.areaProses.visibility = View.VISIBLE
        aturKemajuan(0)
        val token = PenyimpananAplikasi.token(this)
        if (!adaApk) {
            kirimSiaran(a, pesan, token)
            return
        }
        a.judulDialog = binding.editJudulDialog.text.toString().trim().ifEmpty { "Pembaruan Tersedia" }
        a.tombolBatal = binding.editTombolBatal.text.toString().trim().ifEmpty { "Nanti" }
        a.tombolPasang = binding.editTombolPasang.text.toString().trim().ifEmpty { "Perbarui" }
        simpanAplikasi()
        kirimApk(a, berkas!!, pesan, token)
    }

    private fun kirimSiaran(a: AplikasiTerkelola, pesan: String, token: String) {
        Thread {
            try {
                val bagianFile = a.repoFile.split("/")
                if (bagianFile.size < 2) {
                    gagal(getString(R.string.repo_tidak_valid))
                    return@Thread
                }
                val siaranLama = GithubApi.bacaBerkas(bagianFile[0], bagianFile[1], "siaran.txt", token)
                val ok = GithubApi.tulisBerkas(bagianFile[0], bagianFile[1], "siaran.txt", pesan, token, siaranLama?.sha)
                if (!ok) {
                    gagal(getString(R.string.unggah_gagal))
                    return@Thread
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    sedangMengirim = false
                    binding.areaProses.visibility = View.GONE
                    binding.teksStatus.text = getString(R.string.siaran_terkirim)
                    binding.tombolKirim.isEnabled = true
                    tampilkanJenis()
                }
            } catch (e: GalatToken) {
                gagal(getString(R.string.token_salah))
            } catch (e: GalatJaringan) {
                gagal(getString(R.string.tidak_ada_internet))
            } catch (e: Throwable) {
                gagal(getString(R.string.unggah_gagal))
            }
        }.start()
    }

    private fun kirimApk(a: AplikasiTerkelola, berkas: File, pesan: String, token: String) {
        Thread {
            try {
                val bagianFile = a.repoFile.split("/")
                val bagianAplikasi = a.repoAplikasi.split("/")
                if (bagianFile.size < 2 || bagianAplikasi.size < 2) {
                    gagal(getString(R.string.repo_tidak_valid))
                    return@Thread
                }
                val pemilikFile = bagianFile[0]
                val namaFile = bagianFile[1]
                val pemilikAplikasi = bagianAplikasi[0]
                val namaAplikasiRepo = bagianAplikasi[1]
                val versiLama = GithubApi.bacaBerkas(pemilikFile, namaFile, "versi.txt", token)
                val barisLama = versiLama?.isi?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                val kodeLama = if (barisLama.isNotEmpty()) barisLama[0].toIntOrNull() ?: 0 else 0
                val kodeBaru = kodeLama + 1
                val namaVersi = if (namaVersiApk.isNotEmpty()) namaVersiApk else "1.$kodeBaru"
                val dasarNama = a.nama.lowercase().replace("[^a-z0-9]+".toRegex(), "-").trim('-')
                val namaApk = "$dasarNama-v$namaVersi.apk"
                val dataApk = berkas.readBytes()
                val okApk = GithubApi.tulisBerkasBiner(pemilikAplikasi, namaAplikasiRepo, namaApk, dataApk, token, null) { persen ->
                    runOnUiThread { aturKemajuan(persen) }
                }
                if (!okApk) {
                    gagal(getString(R.string.unggah_gagal))
                    return@Thread
                }
                val isiVersi = "$kodeBaru\n$namaVersi\n$namaApk\n${a.intervalDetik}\n"
                val okVersi = GithubApi.tulisBerkas(pemilikFile, namaFile, "versi.txt", isiVersi, token, versiLama?.sha)
                val pesanLama = GithubApi.bacaBerkas(pemilikFile, namaFile, "pesan.txt", token)
                val okPesan = GithubApi.tulisBerkas(pemilikFile, namaFile, "pesan.txt", pesan, token, pesanLama?.sha)
                val isiDialog = "${a.judulDialog}\n${a.tombolBatal}\n${a.tombolPasang}\n"
                val dialogLama = GithubApi.bacaBerkas(pemilikFile, namaFile, "dialog.txt", token)
                val okDialog = GithubApi.tulisBerkas(pemilikFile, namaFile, "dialog.txt", isiDialog, token, dialogLama?.sha)
                if (!okVersi || !okPesan || !okDialog) {
                    gagal(getString(R.string.unggah_gagal))
                    return@Thread
                }
                a.kodeVersiTerakhir = kodeBaru
                a.namaApkTerakhir = namaApk
                simpanAplikasi()
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    sedangMengirim = false
                    binding.areaProses.visibility = View.GONE
                    binding.teksStatus.text = getString(R.string.kirim_berhasil, kodeBaru, namaVersi)
                    binding.teksVersi.text = getString(R.string.format_versi, kodeBaru.toString(), namaVersi)
                    binding.tombolKirim.isEnabled = true
                    binding.tombolPasangApk.visibility = View.VISIBLE
                    tampilkanJenis()
                }
            } catch (e: GalatToken) {
                gagal(getString(R.string.token_salah))
            } catch (e: GalatJaringan) {
                gagal(getString(R.string.tidak_ada_internet))
            } catch (e: Throwable) {
                gagal(getString(R.string.unggah_gagal))
            }
        }.start()
    }

    private fun gagal(pesan: String) {
        sedangMengirim = false
        if (isFinishing || isDestroyed) return
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            binding.areaProses.visibility = View.GONE
            binding.teksStatus.text = pesan
            binding.tombolKirim.isEnabled = true
        }
    }

    private fun aturKemajuan(persen: Int) {
        binding.barProses.progress = persen
        binding.teksProses.text = getString(R.string.format_memproses, persen)
    }
}
