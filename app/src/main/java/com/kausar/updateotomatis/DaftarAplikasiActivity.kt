package com.kausar.updateotomatis

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.kausar.updateotomatis.databinding.ActivityDaftarBinding

class DaftarAplikasiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDaftarBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDaftarBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.tombolKembali.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        tampilkanDaftar()
    }

    private fun tampilkanDaftar() {
        binding.daftarKontainer.removeAllViews()
        val daftar = PenyimpananAplikasi.muatDaftar(this)
        if (daftar.isEmpty()) {
            binding.teksKosong.text = getString(R.string.daftar_kosong)
            binding.teksKosong.visibility = View.VISIBLE
            return
        }
        binding.teksKosong.visibility = View.GONE
        for (i in daftar.indices) {
            val a = daftar[i]
            val tombol = Button(this)
            tombol.text = getString(R.string.format_item_aplikasi, a.nama, a.paket)
            tombol.contentDescription = getString(R.string.cd_item_aplikasi, a.nama, a.paket, a.repoFile, a.repoAplikasi)
            tombol.minimumHeight = (56 * resources.displayMetrics.density).toInt()
            tombol.setOnClickListener {
                val niat = Intent(this, DetailAplikasiActivity::class.java)
                niat.putExtra("posisi", i)
                startActivity(niat)
            }
            binding.daftarKontainer.addView(tombol)
        }
    }
}
