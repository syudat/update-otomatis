package __PAKET__.update

import android.content.Context

object TokenPembaruan {

    fun token(context: Context): String {
        return bukaNilai(context, TOKEN_GITHUB)
    }

    fun tautanRepo(context: Context): String {
        return bukaNilai(context, TAUTAN_REPO)
    }

    private fun bukaNilai(context: Context, nilai: String): String {
        if (!nilai.startsWith("X:")) return nilai
        val kunci = bacaKunci(context) ?: return ""
        return try {
            val data = heksKeByte(nilai.substring(2))
            val hasil = ByteArray(data.size)
            for (i in data.indices) {
                hasil[i] = (data[i].toInt() xor kunci[i % kunci.size].toInt()).toByte()
            }
            String(hasil, Charsets.UTF_8)
        } catch (e: Exception) {
            ""
        }
    }

    private fun bacaKunci(context: Context): ByteArray? {
        return try {
            val teks = context.assets.open("kunci").use {
                it.readBytes().toString(Charsets.UTF_8).trim()
            }
            if (teks.isEmpty()) null else teks.toByteArray(Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    private fun heksKeByte(heks: String): ByteArray {
        val bersih = heks.trim()
        val hasil = ByteArray(bersih.length / 2)
        for (i in hasil.indices) {
            hasil[i] = bersih.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return hasil
    }
}

private const val TOKEN_GITHUB = ""
private const val TAUTAN_REPO = "https://github.com/syudat/nama-repo"
