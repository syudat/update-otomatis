package com.kausar.updateotomatis

import android.util.Base64
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GalatToken : Exception()
class GalatJaringan : Exception()

data class BerkasGithub(val isi: String, val sha: String)

object GithubApi {

    private const val DASAR = "https://api.github.com"

    fun loginPengguna(token: String): String? {
        val jawaban = panggil("GET", "$DASAR/user", token, null) ?: return null
        return try {
            JSONObject(jawaban).optString("login", "")
        } catch (e: Exception) {
            null
        }
    }

    fun repoAda(pemilik: String, repo: String, token: String): Boolean? {
        val kode = kodeStatus("GET", "$DASAR/repos/$pemilik/$repo", token, null)
        if (kode == 200) return true
        if (kode == 404) return false
        if (kode == 401 || kode == 403) throw GalatToken()
        if (kode < 0) throw GalatJaringan()
        return null
    }

    fun buatRepo(nama: String, token: String): Boolean {
        val badan = JSONObject()
        badan.put("name", nama)
        badan.put("private", true)
        badan.put("description", "Repositori pembaruan aplikasi")
        val kode = kodeStatus("POST", "$DASAR/user/repos", token, badan.toString())
        if (kode == 201) return true
        if (kode == 422) return true
        if (kode == 401 || kode == 403) throw GalatToken()
        if (kode < 0) throw GalatJaringan()
        return false
    }

    fun bacaBerkas(pemilik: String, repo: String, jalur: String, token: String): BerkasGithub? {
        val alamat = "$DASAR/repos/$pemilik/$repo/contents/" + enkodeJalur(jalur)
        val jawaban = panggil("GET", alamat, token, null) ?: return null
        return try {
            val o = JSONObject(jawaban)
            val isi = o.optString("content", "").replace("\\s".toRegex(), "")
            val teks = if (isi.isEmpty()) "" else String(Base64.decode(isi, Base64.DEFAULT), Charsets.UTF_8)
            BerkasGithub(teks, o.optString("sha", ""))
        } catch (e: Exception) {
            null
        }
    }

    fun shaBerkas(pemilik: String, repo: String, jalur: String, token: String): String? {
        val infoRepo = panggil("GET", "$DASAR/repos/$pemilik/$repo", token, null) ?: return null
        val cabang = try {
            JSONObject(infoRepo).optString("default_branch", "")
        } catch (e: Exception) {
            ""
        }
        if (cabang.isEmpty()) return null
        val ref = panggil("GET", "$DASAR/repos/$pemilik/$repo/git/refs/heads/$cabang", token, null) ?: return null
        val commitSha = try {
            JSONObject(ref).getJSONObject("object").optString("sha", "")
        } catch (e: Exception) {
            ""
        }
        if (commitSha.isEmpty()) return null
        val pohon = panggil("GET", "$DASAR/repos/$pemilik/$repo/git/trees/$commitSha?recursive=1", token, null) ?: return null
        return try {
            val larik = JSONObject(pohon).optJSONArray("tree") ?: return null
            for (i in 0 until larik.length()) {
                val item = larik.getJSONObject(i)
                if (item.optString("path", "") == jalur && item.optString("type", "") == "blob") {
                    return item.optString("sha", "")
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    fun tulisBerkas(pemilik: String, repo: String, jalur: String, isi: String, token: String, shaLama: String?, saatKemajuan: ((Int) -> Unit)? = null): Boolean {
        return tulisBerkasBiner(pemilik, repo, jalur, isi.toByteArray(Charsets.UTF_8), token, shaLama, saatKemajuan)
    }

    fun tulisBerkasBiner(pemilik: String, repo: String, jalur: String, data: ByteArray, token: String, shaLama: String?, saatKemajuan: ((Int) -> Unit)? = null): Boolean {
        val alamat = "$DASAR/repos/$pemilik/$repo/contents/" + enkodeJalur(jalur)
        val isiBase64 = Base64.encodeToString(data, Base64.NO_WRAP)
        val kode = tulisSekali(alamat, token, isiBase64, jalur, shaLama, saatKemajuan)
        if (kode == 200 || kode == 201) return true
        if (kode == 401 || kode == 403) throw GalatToken()
        if (kode < 0) throw GalatJaringan()
        if (kode == 422 && shaLama.isNullOrEmpty()) {
            val sha = shaBerkas(pemilik, repo, jalur, token)
            if (!sha.isNullOrEmpty()) {
                val kodeUlang = tulisSekali(alamat, token, isiBase64, jalur, sha, saatKemajuan)
                if (kodeUlang == 200 || kodeUlang == 201) return true
                if (kodeUlang == 401 || kodeUlang == 403) throw GalatToken()
                if (kodeUlang < 0) throw GalatJaringan()
            }
        }
        return false
    }

    private fun tulisSekali(alamat: String, token: String, isiBase64: String, jalur: String, sha: String?, saatKemajuan: ((Int) -> Unit)?): Int {
        val badan = JSONObject()
        badan.put("message", "Pembaruan $jalur")
        badan.put("content", isiBase64)
        if (!sha.isNullOrEmpty()) badan.put("sha", sha)
        return kirimBadan("PUT", alamat, token, badan.toString(), saatKemajuan)
    }

    private fun enkodeJalur(jalur: String): String {
        return jalur.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    }

    private fun sambung(metode: String, alamat: String, token: String): HttpURLConnection? {
        return try {
            val koneksi = URL(alamat).openConnection() as HttpURLConnection
            koneksi.requestMethod = metode
            koneksi.setRequestProperty("Authorization", "token $token")
            koneksi.setRequestProperty("Accept", "application/vnd.github+json")
            koneksi.setRequestProperty("User-Agent", "UpdateOtomatis")
            koneksi.connectTimeout = 15000
            koneksi.readTimeout = 60000
            koneksi
        } catch (e: Exception) {
            null
        }
    }

    private fun panggil(metode: String, alamat: String, token: String, badan: String?): String? {
        var koneksi: HttpURLConnection? = null
        try {
            koneksi = sambung(metode, alamat, token) ?: return null
            if (badan != null) {
                koneksi.doOutput = true
                koneksi.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                koneksi.outputStream.use { it.write(badan.toByteArray(Charsets.UTF_8)) }
            }
            val kode = koneksi.responseCode
            if (kode == 401 || kode == 403) throw GalatToken()
            if (kode < 200 || kode >= 300) return null
            val hasil = StringBuilder()
            BufferedReader(InputStreamReader(koneksi.inputStream, Charsets.UTF_8)).use { pembaca ->
                var baris = pembaca.readLine()
                while (baris != null) {
                    hasil.append(baris)
                    baris = pembaca.readLine()
                }
            }
            return hasil.toString()
        } catch (e: GalatToken) {
            throw e
        } catch (e: Exception) {
            return null
        } finally {
            koneksi?.disconnect()
        }
    }

    private fun kodeStatus(metode: String, alamat: String, token: String, badan: String?): Int {
        var koneksi: HttpURLConnection? = null
        try {
            koneksi = sambung(metode, alamat, token) ?: return -1
            if (badan != null) {
                koneksi.doOutput = true
                koneksi.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                koneksi.outputStream.use { it.write(badan.toByteArray(Charsets.UTF_8)) }
            }
            return koneksi.responseCode
        } catch (e: Exception) {
            return -1
        } finally {
            koneksi?.disconnect()
        }
    }

    private fun kirimBadan(metode: String, alamat: String, token: String, badan: String, saatKemajuan: ((Int) -> Unit)?): Int {
        var koneksi: HttpURLConnection? = null
        try {
            koneksi = sambung(metode, alamat, token) ?: return -1
            koneksi.doOutput = true
            koneksi.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            val data = badan.toByteArray(Charsets.UTF_8)
            koneksi.setFixedLengthStreamingMode(data.size)
            koneksi.connect()
            val keluar: OutputStream = koneksi.outputStream
            var terkirim = 0
            var persenTerakhir = -1
            val potong = 8192
            while (terkirim < data.size) {
                val ujung = minOf(terkirim + potong, data.size)
                keluar.write(data, terkirim, ujung - terkirim)
                terkirim = ujung
                val persen = terkirim * 100 / data.size
                if (persen != persenTerakhir) {
                    persenTerakhir = persen
                    saatKemajuan?.invoke(persen)
                }
            }
            keluar.flush()
            keluar.close()
            return koneksi.responseCode
        } catch (e: Exception) {
            return -1
        } finally {
            koneksi?.disconnect()
        }
    }
}
