package com.kausar.updateotomatis

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.kausar.updateotomatis.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (PenyimpananAplikasi.token(this).isEmpty()) {
            startActivity(Intent(this, TokenActivity::class.java))
            finish()
            return
        }
        binding.tombolBuatBaru.setOnClickListener {
            startActivity(Intent(this, BuatBaruActivity::class.java))
        }
        binding.tombolManajemen.setOnClickListener {
            startActivity(Intent(this, DaftarAplikasiActivity::class.java))
        }
        binding.tombolPasangUpdate.setOnClickListener {
            startActivity(Intent(this, PasangUpdateActivity::class.java))
        }
        binding.tombolGantiToken.setOnClickListener {
            startActivity(Intent(this, TokenActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        val tersamar = PenyimpananAplikasi.tokenTersamar(this)
        binding.teksToken.text = if (tersamar.isEmpty()) getString(R.string.token_belum) else getString(R.string.token_tersimpan, tersamar)
    }
}
