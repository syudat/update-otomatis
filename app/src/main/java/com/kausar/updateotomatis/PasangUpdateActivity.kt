package com.kausar.updateotomatis

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.ScrollView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.kausar.updateotomatis.databinding.ActivityPasangUpdateBinding
import java.io.File
import java.io.FileOutputStream

class PasangUpdateActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPasangUpdateBinding
    private var zipTerpilih: File? = null
    private var zipHasil: File? = null
    private var sedangMemproses = false
    private val log = StringBuilder()

    private val pilihZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) salinZip(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPasangUpdateBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.tombolPilihZip.setOnClickListener {
            pilihZip.launch(arrayOf("application/zip"))
        }
        binding.tombolPasang.setOnClickListener { mulaiPasang() }
        binding.tombolBagikan.setOnClickListener { bagikanZip() }
        binding.tombolKembali.setOnClickListener { finish() }
        val tokenTersimpan = PenyimpananAplikasi.token(this)
        if (tokenTersimpan.isNotEmpty()) {
            binding.editToken.setText(tokenTersimpan)
        }
    }

    private fun salinZip(uri: Uri) {
        Thread {
            try {
                val namaBerkas = namaBerkasDariUri(uri) ?: "proyek.zip"
                val folder = File(cacheDir, "pasang-update")
                if (!folder.exists()) folder.mkdirs()
                val tujuan = File(folder, "sumber.zip")
                contentResolver.openInputStream(uri)?.use { masuk ->
                    FileOutputStream(tujuan).use { keluar ->
                        val bufer = ByteArray(8192)
                        var dibaca: Int
                        while (masuk.read(bufer).also { dibaca = it } != -1) {
                            keluar.write(bufer, 0, dibaca)
                        }
                    }
                }
                if (!tujuan.exists() || tujuan.length() == 0L) {
                    runOnUiThread { binding.teksStatus.text = getString(R.string.zip_gagal_dibaca) }
                    return@Thread
                }
                zipTerpilih = tujuan
                runOnUiThread {
                    binding.teksZip.text = getString(R.string.zip_terpilih, namaBerkas)
                    binding.tombolPasang.isEnabled = true
                    binding.teksStatus.text = getString(R.string.status_pasang_siap)
                }
            } catch (e: Exception) {
                runOnUiThread { binding.teksStatus.text = getString(R.string.zip_gagal_dibaca) }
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

    private fun bentukTautanRepo(masukan: String): String {
        val bersih = masukan.trim().trimEnd('/')
        if (bersih.startsWith("http://") || bersih.startsWith("https://")) return bersih
        var nama = bersih
        if (nama.startsWith("github.com/")) nama = nama.substring("github.com/".length)
        if (nama.contains("/")) {
            val pemilik = nama.substringBefore("/")
            val sisa = nama.substringAfter("/")
            if (pemilik.isNotEmpty() && sisa.isNotEmpty() && pemilik != "syudat") {
                return "https://github.com/" + pemilik + "/" + sisa
            }
            nama = sisa
        }
        return "https://github.com/syudat/" + nama
    }

    private fun mulaiPasang() {
        val sumber = zipTerpilih
        if (sumber == null || !sumber.exists()) {
            binding.teksStatus.text = getString(R.string.pilih_zip_dulu)
            return
        }
        val namaRepo = binding.editNamaRepo.text.toString().trim()
        if (namaRepo.isEmpty()) {
            binding.teksStatus.text = getString(R.string.isi_nama_repo_dulu)
            return
        }
        val tokenKetik = binding.editToken.text.toString().trim()
        val token = if (tokenKetik.isNotEmpty()) tokenKetik else PenyimpananAplikasi.token(this)
        if (token.isEmpty()) {
            binding.teksStatus.text = getString(R.string.isi_token_dulu)
            return
        }
        val tautanRepo = bentukTautanRepo(namaRepo)
        if (sedangMemproses) return
        sedangMemproses = true
        log.setLength(0)
        binding.teksLog.text = ""
        binding.teksHasil.text = ""
        binding.tombolBagikan.visibility = View.GONE
        binding.tombolPasang.isEnabled = false
        binding.teksStatus.text = getString(R.string.status_memproses)
        Thread {
            try {
                val hasil = PemasangUpdate.pasang(this, sumber, token, tautanRepo) { baris ->
                    runOnUiThread { tambahLog(baris) }
                }
                runOnUiThread {
                    sedangMemproses = false
                    binding.tombolPasang.isEnabled = true
                    if (hasil.berhasil && hasil.berkasHasil != null) {
                        zipHasil = hasil.berkasHasil
                        binding.teksStatus.text = getString(R.string.pasang_berhasil)
                        val manual = if (hasil.pesanManual != null) "\n\n" + hasil.pesanManual else ""
                        binding.teksHasil.text = getString(R.string.hasil_pasang, hasil.berkasHasil.name) + manual + "\n\n" + getString(R.string.langkah_lanjut_pasang)
                        binding.tombolBagikan.visibility = View.VISIBLE
                    } else {
                        binding.teksStatus.text = getString(R.string.pasang_gagal)
                    }
                }
            } catch (e: Throwable) {
                runOnUiThread {
                    sedangMemproses = false
                    binding.tombolPasang.isEnabled = true
                    tambahLog("Gagal: " + (e.message ?: "galat tidak dikenal"))
                    binding.teksStatus.text = getString(R.string.pasang_gagal)
                }
            }
        }.start()
    }

    private fun tambahLog(baris: String) {
        log.append(baris).append('\n')
        binding.teksLog.text = log.toString()
        binding.gulung.post {
            binding.gulung.fullScroll(ScrollView.FOCUS_DOWN)
        }
    }

    private fun bagikanZip() {
        val berkas = zipHasil ?: return
        val uri = FileProvider.getUriForFile(this, packageName + ".fileprovider", berkas)
        val niat = Intent(Intent.ACTION_SEND)
        niat.type = "application/zip"
        niat.putExtra(Intent.EXTRA_STREAM, uri)
        niat.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(niat, getString(R.string.tombol_bagikan_zip)))
    }
}
