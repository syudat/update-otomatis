package com.kausar.updateotomatis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class AplikasiTerkelola(
    var nama: String,
    var paket: String,
    var repoFile: String,
    var repoAplikasi: String,
    var intervalDetik: Int = 0,
    var judulDialog: String = "Pembaruan Tersedia",
    var tombolBatal: String = "Nanti",
    var tombolPasang: String = "Perbarui",
    var pesanTerakhir: String = "",
    var namaApkTerakhir: String = "",
    var kodeVersiTerakhir: Int = 0
)

object PenyimpananAplikasi {

    private const val PREFS = "update_otomatis"
    private const val KUNCI_TOKEN = "github_token"
    private const val KUNCI_DAFTAR = "daftar_aplikasi"

    fun token(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KUNCI_TOKEN, "") ?: ""
    }

    fun simpanToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KUNCI_TOKEN, token).apply()
    }

    fun tokenTersamar(context: Context): String {
        val token = token(context)
        if (token.isEmpty()) return ""
        return if (token.length <= 8) token.substring(0, 1) + "..." else token.substring(0, 4) + "..."
    }

    fun muatDaftar(context: Context): MutableList<AplikasiTerkelola> {
        val hasil = mutableListOf<AplikasiTerkelola>()
        val teks = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KUNCI_DAFTAR, "") ?: ""
        if (teks.isEmpty()) return hasil
        try {
            val larik = JSONArray(teks)
            for (i in 0 until larik.length()) {
                val o = larik.getJSONObject(i)
                hasil.add(
                    AplikasiTerkelola(
                        o.optString("nama", ""),
                        o.optString("paket", ""),
                        o.optString("repoFile", ""),
                        o.optString("repoAplikasi", ""),
                        o.optInt("intervalDetik", 0),
                        o.optString("judulDialog", "Pembaruan Tersedia"),
                        o.optString("tombolBatal", "Nanti"),
                        o.optString("tombolPasang", "Perbarui"),
                        o.optString("pesanTerakhir", ""),
                        o.optString("namaApkTerakhir", ""),
                        o.optInt("kodeVersiTerakhir", 0)
                    )
                )
            }
        } catch (e: Exception) {
        }
        return hasil
    }

    fun simpanDaftar(context: Context, daftar: List<AplikasiTerkelola>) {
        val larik = JSONArray()
        for (a in daftar) {
            val o = JSONObject()
            o.put("nama", a.nama)
            o.put("paket", a.paket)
            o.put("repoFile", a.repoFile)
            o.put("repoAplikasi", a.repoAplikasi)
            o.put("intervalDetik", a.intervalDetik)
            o.put("judulDialog", a.judulDialog)
            o.put("tombolBatal", a.tombolBatal)
            o.put("tombolPasang", a.tombolPasang)
            o.put("pesanTerakhir", a.pesanTerakhir)
            o.put("namaApkTerakhir", a.namaApkTerakhir)
            o.put("kodeVersiTerakhir", a.kodeVersiTerakhir)
            larik.put(o)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KUNCI_DAFTAR, larik.toString()).apply()
    }
}
