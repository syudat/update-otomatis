package com.kausar.updateotomatis

import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.kausar.updateotomatis.databinding.ActivityBuatBaruBinding
import java.io.File
import java.io.FileOutputStream

class BuatBaruActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBuatBaruBinding
    private var paketApk: String = ""
    private var namaVersiApk: String = ""
    private var loginGithub: String = ""

    private val pilihApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) salinApk(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBuatBaruBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.tombolPilihApk.setOnClickListener {
            pilihApk.launch(arrayOf("application/vnd.android.package-archive"))
        }
        binding.tombolIsiRepo.setOnClickListener {
            isiRepoOtomatis()
        }
        binding.tombolBuat.setOnClickListener {
            buatAplikasi()
        }
        binding.tombolKembali.setOnClickListener { finish() }
        Thread {
            try {
                val login = GithubApi.loginPengguna(PenyimpananAplikasi.token(this))
                if (!login.isNullOrEmpty()) loginGithub = login
            } catch (e: GalatToken) {
            } catch (e: GalatJaringan) {
            }
        }.start()
    }

    private fun isiRepoOtomatis() {
        val nama = binding.editNama.text.toString().trim()
        if (nama.isEmpty()) {
            binding.teksStatus.text = getString(R.string.nama_kosong)
            return
        }
        val dasar = nama.lowercase().replace("[^a-z0-9]+".toRegex(), "-").trim('-')
        if (dasar.isEmpty()) {
            binding.teksStatus.text = getString(R.string.nama_kosong)
            return
        }
        val pemilik = if (loginGithub.isNotEmpty()) loginGithub else "syudat"
        binding.editRepoFile.setText("$pemilik/$dasar-file")
        binding.editRepoAplikasi.setText("$pemilik/$dasar")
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
                paketApk = info?.packageName ?: ""
                namaVersiApk = info?.versionName ?: ""
                runOnUiThread {
                    binding.teksApk.text = getString(R.string.apk_terpilih, namaBerkas, paketApk, namaVersiApk)
                    if (binding.editNama.text.toString().isEmpty() && paketApk.isNotEmpty()) {
                        binding.editNama.setText(paketApk.substringAfterLast('.'))
                    }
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

    private fun buatAplikasi() {
        val nama = binding.editNama.text.toString().trim()
        val repoFile = binding.editRepoFile.text.toString().trim()
        val repoAplikasi = binding.editRepoAplikasi.text.toString().trim()
        if (nama.isEmpty()) {
            binding.teksStatus.text = getString(R.string.nama_kosong)
            return
        }
        if (!repoFile.contains("/") || !repoAplikasi.contains("/") || repoFile.split("/").size != 2 || repoAplikasi.split("/").size != 2) {
            binding.teksStatus.text = getString(R.string.repo_tidak_valid)
            return
        }
        binding.teksStatus.text = getString(R.string.status_memproses)
        binding.tombolBuat.isEnabled = false
        val token = PenyimpananAplikasi.token(this)
        Thread {
            try {
                val bagianFile = repoFile.split("/")
                val bagianAplikasi = repoAplikasi.split("/")
                if (loginGithub.isNotEmpty() && (bagianFile[0] != loginGithub || bagianAplikasi[0] != loginGithub)) {
                    runOnUiThread {
                        binding.teksStatus.text = getString(R.string.repo_pemilik_beda)
                        binding.tombolBuat.isEnabled = true
                    }
                    return@Thread
                }
                val hasilFile = siapkanRepo(bagianFile[0], bagianFile[1], token)
                val hasilAplikasi = siapkanRepo(bagianAplikasi[0], bagianAplikasi[1], token)
                if (!hasilFile || !hasilAplikasi) {
                    runOnUiThread {
                        binding.teksStatus.text = getString(R.string.repo_gagal_dibuat)
                        binding.tombolBuat.isEnabled = true
                    }
                    return@Thread
                }
                val daftar = PenyimpananAplikasi.muatDaftar(this)
                daftar.add(AplikasiTerkelola(nama, paketApk, repoFile, repoAplikasi, 0, "Pembaruan Tersedia", "Nanti", "Perbarui", "", "", 0))
                PenyimpananAplikasi.simpanDaftar(this, daftar)
                runOnUiThread {
                    binding.teksStatus.text = getString(R.string.aplikasi_dibuat)
                    binding.teksTautan.text = getString(R.string.format_tautan, "https://github.com/$repoFile", "https://github.com/$repoAplikasi")
                    binding.tombolBuat.isEnabled = true
                }
            } catch (e: GalatToken) {
                runOnUiThread {
                    binding.teksStatus.text = getString(R.string.token_salah)
                    binding.tombolBuat.isEnabled = true
                }
            } catch (e: GalatJaringan) {
                runOnUiThread {
                    binding.teksStatus.text = getString(R.string.tidak_ada_internet)
                    binding.tombolBuat.isEnabled = true
                }
            }
        }.start()
    }

    private fun siapkanRepo(pemilik: String, nama: String, token: String): Boolean {
        val ada = GithubApi.repoAda(pemilik, nama, token) ?: return false
        if (ada) return true
        return GithubApi.buatRepo(nama, token)
    }
}
