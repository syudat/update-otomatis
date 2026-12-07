package com.kausar.updateotomatis

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.kausar.updateotomatis.databinding.ActivityTokenBinding

class TokenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTokenBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTokenBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.tombolSimpan.setOnClickListener {
            val token = binding.editToken.text.toString().trim()
            if (token.isEmpty()) {
                binding.teksStatus.text = getString(R.string.token_kosong)
                return@setOnClickListener
            }
            PenyimpananAplikasi.simpanToken(this, token)
            binding.teksStatus.text = getString(R.string.token_disimpan)
            val niat = Intent(this, MainActivity::class.java)
            niat.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(niat)
            finish()
        }
        binding.tombolBatal.setOnClickListener { finish() }
    }
}
