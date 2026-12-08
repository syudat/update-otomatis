package com.kausar.updateotomatis

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

class GalatPasang(pesan: String) : Exception(pesan)

data class InfoProyek(
    val modul: File,
    val utama: File,
    val manifest: File,
    val paket: String,
    val peluncur: File,
    val namaPeluncur: String,
    val kotlin: Boolean,
    val compose: Boolean,
    val akarSumber: File,
    val rootProyek: File
)

data class HasilPasang(
    val berhasil: Boolean,
    val berkasHasil: File?,
    val pesanManual: String?,
    val namaPaket: String?
)

object PemasangUpdate {

    fun pasang(context: Context, zipSumber: File, token: String, tautanRepo: String, saatStatus: (String) -> Unit): HasilPasang {
        val dasarKerja = File(context.cacheDir, "pasang-update")
        val kerja = File(dasarKerja, "proyek")
        try {
            if (kerja.exists()) kerja.deleteRecursively()
            kerja.mkdirs()
            langkah("Membongkar ZIP", saatStatus) {
                bongkarZip(zipSumber, kerja)
                null
            }
            val info = langkah("Mendeteksi proyek", saatStatus) {
                deteksiProyek(kerja)
            }
            langkah("Menambahkan folder update", saatStatus) {
                val catatan = tambahFolderUpdate(context, info, token, tautanRepo)
                val bahasa = if (info.kotlin) "Kotlin" else "Java"
                val dasar = "paket " + info.paket + ", " + bahasa + if (info.compose) ", Compose" else ""
                if (catatan != null) dasar + " (" + catatan + ")" else dasar
            }
            langkah("Mengatur izin dan manifest", saatStatus) {
                aturManifest(info)
                null
            }
            var pesanManual: String? = null
            langkah("Menyambungkan cek pembaruan", saatStatus) {
                val hasil = sambungkanActivity(info)
                if (hasil != null) {
                    pesanManual = hasil
                    "perlu satu baris manual"
                } else {
                    "tersambung ke " + info.namaPeluncur
                }
            }
            langkah("Menyiapkan build", saatStatus) {
                siapkanBuild(info.rootProyek)
            }
            val berkasHasil = langkah("Menyimpan ZIP hasil", saatStatus) {
                val nama = zipSumber.nameWithoutExtension.replace("[^A-Za-z0-9._-]+".toRegex(), "-") + "-update-otomatis.zip"
                val tujuan = File(dasarKerja, nama)
                simpanZip(kerja, tujuan)
                tujuan
            }
            saatStatus("Selesai: ZIP hasil " + berkasHasil.name)
            return HasilPasang(true, berkasHasil, pesanManual, info.paket)
        } catch (e: Throwable) {
            val pesan = e.message ?: "galat tidak dikenal"
            saatStatus("Gagal: " + pesan)
            return HasilPasang(false, null, null, null)
        }
    }

    private fun <T> langkah(nama: String, saatStatus: (String) -> Unit, blok: () -> T): T {
        saatStatus("Memulai: " + nama)
        try {
            val hasil = blok()
            val tambahan = if (hasil is String) " - " + hasil else ""
            saatStatus("OK: " + nama + tambahan)
            return hasil
        } catch (e: GalatPasang) {
            saatStatus("Gagal: " + nama + " - " + (e.message ?: ""))
            throw e
        } catch (e: Throwable) {
            saatStatus("Gagal: " + nama + " - " + (e.message ?: "galat tidak dikenal"))
            throw GalatPasang(e.message ?: "galat tidak dikenal")
        }
    }

    private fun bongkarZip(sumber: File, tujuan: File) {
        val dasar = tujuan.canonicalPath
        ZipInputStream(BufferedInputStream(FileInputStream(sumber))).use { masuk ->
            var entri: ZipEntry? = masuk.nextEntry
            var jumlah = 0
            while (entri != null) {
                val keluar = File(tujuan, entri.name)
                val jalur = keluar.canonicalPath
                if (!jalur.startsWith(dasar + File.separator) && jalur != dasar) {
                    throw GalatPasang("ZIP berisi jalur tidak aman: " + entri.name)
                }
                if (entri.isDirectory) {
                    keluar.mkdirs()
                } else {
                    keluar.parentFile?.mkdirs()
                    FileOutputStream(keluar).use { tulis ->
                        val bufer = ByteArray(8192)
                        var dibaca: Int
                        while (masuk.read(bufer).also { dibaca = it } != -1) {
                            tulis.write(bufer, 0, dibaca)
                        }
                    }
                    jumlah++
                }
                masuk.closeEntry()
                entri = masuk.nextEntry
            }
            if (jumlah == 0) throw GalatPasang("ZIP kosong.")
        }
    }

    private fun deteksiProyek(kerja: File): InfoProyek {
        val manifest = cariManifest(kerja) ?: throw GalatPasang("Bukan proyek sumber Android: AndroidManifest.xml tidak ditemukan.")
        val modul = manifest.parentFile?.parentFile?.parentFile ?: throw GalatPasang("Struktur proyek tidak dikenal.")
        val utama = File(modul, "src/main")
        if (!utama.isDirectory) throw GalatPasang("Folder src/main tidak ditemukan.")
        val dok = bacaXml(manifest)
        val paket = deteksiPaket(dok, modul) ?: throw GalatPasang("Nama paket aplikasi tidak ditemukan.")
        val namaPeluncur = cariPeluncur(dok, paket) ?: throw GalatPasang("Activity peluncur (MAIN/LAUNCHER) tidak ditemukan di manifest.")
        val sederhana = namaPeluncur.substringAfterLast('.')
        val peluncur = cariBerkasSumber(utama, sederhana) ?: throw GalatPasang("Berkas sumber " + sederhana + " tidak ditemukan.")
        val kotlin = peluncur.name.endsWith(".kt")
        val isi = peluncur.readText(Charsets.UTF_8)
        val compose = isi.contains("setContent(")
        val akarSumber = if (peluncur.path.contains(File.separator + "kotlin" + File.separator)) {
            File(utama, "kotlin")
        } else {
            File(utama, "java")
        }
        return InfoProyek(modul, utama, manifest, paket, peluncur, sederhana, kotlin, compose, akarSumber, cariRootProyek(kerja, modul))
    }

    private fun cariRootProyek(kerja: File, modul: File): File {
        var jalan: File? = modul
        val dasar = kerja.canonicalPath
        while (jalan != null && jalan.canonicalPath.startsWith(dasar)) {
            if (File(jalan, "settings.gradle").isFile || File(jalan, "settings.gradle.kts").isFile) return jalan
            if (jalan.canonicalPath == dasar) break
            jalan = jalan.parentFile
        }
        val induk = modul.parentFile
        if (induk != null && induk.canonicalPath.startsWith(dasar)) return induk
        return kerja
    }

    private fun cariManifest(kerja: File): File? {
        val langsung = File(kerja, "app/src/main/AndroidManifest.xml")
        if (langsung.isFile) return langsung
        val hasil = ArrayList<File>()
        kumpulkanBerkas(kerja, "AndroidManifest.xml", hasil)
        val disaring = hasil.filter { it.path.contains("src" + File.separator + "main" + File.separator) }
        if (disaring.isEmpty()) return null
        return disaring.sortedBy { it.path.length }.first()
    }

    private fun kumpulkanBerkas(dasar: File, nama: String, hasil: MutableList<File>) {
        val daftar = dasar.listFiles() ?: return
        for (f in daftar) {
            if (f.isDirectory) {
                if (f.name == "build" || f.name == ".git") continue
                kumpulkanBerkas(f, nama, hasil)
            } else if (f.name == nama) {
                hasil.add(f)
            }
        }
    }

    private fun deteksiPaket(dok: Document, modul: File): String? {
        val dariManifest = dok.documentElement.getAttribute("package")
        if (dariManifest.isNotEmpty()) return dariManifest
        val gradle = File(modul, "build.gradle")
        val gradleKts = File(modul, "build.gradle.kts")
        val berkasGradle = if (gradle.isFile) gradle else if (gradleKts.isFile) gradleKts else null
        if (berkasGradle != null) {
            val isi = berkasGradle.readText(Charsets.UTF_8)
            val polaNamespace = Regex("namespace\\s*(?:=|\\()\\s*['\"]([^'\"]+)['\"]")
            val cocokNamespace = polaNamespace.find(isi)
            if (cocokNamespace != null) return cocokNamespace.groupValues[1]
            val polaId = Regex("applicationId\\s*(?:=|\\()\\s*['\"]([^'\"]+)['\"]")
            val cocokId = polaId.find(isi)
            if (cocokId != null) return cocokId.groupValues[1]
        }
        val utama = File(modul, "src/main")
        val akarJava = File(utama, "java")
        val akarKotlin = File(utama, "kotlin")
        val akar = if (akarJava.isDirectory) akarJava else if (akarKotlin.isDirectory) akarKotlin else null
        if (akar != null) {
            val pertama = cariBerkasSumberPertama(akar)
            if (pertama != null) {
                val relatif = pertama.parentFile.relativeTo(akar).path.replace(File.separator, ".")
                if (relatif.isNotEmpty() && relatif.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))) return relatif
            }
        }
        return null
    }

    private fun cariBerkasSumberPertama(akar: File): File? {
        val daftar = akar.listFiles() ?: return null
        for (f in daftar.sortedBy { it.name }) {
            if (f.isDirectory) {
                if (f.name == "build") continue
                val dalam = cariBerkasSumberPertama(f)
                if (dalam != null) return dalam
            } else if (f.name.endsWith(".kt") || f.name.endsWith(".java")) {
                return f
            }
        }
        return null
    }

    private fun cariPeluncur(dok: Document, paket: String): String? {
        val daftar = dok.getElementsByTagName("activity")
        for (i in 0 until daftar.length) {
            val aktivitas = daftar.item(i) as? Element ?: continue
            val nama = aktivitas.getAttribute("android:name")
            if (nama.isEmpty()) continue
            val penyaring = aktivitas.getElementsByTagName("intent-filter")
            for (j in 0 until penyaring.length) {
                val saring = penyaring.item(j) as? Element ?: continue
                var adaMain = false
                var adaLauncher = false
                val anak = saring.childNodes
                for (k in 0 until anak.length) {
                    val simpul = anak.item(k) as? Element ?: continue
                    if (simpul.tagName == "action" && simpul.getAttribute("android:name") == "android.intent.action.MAIN") adaMain = true
                    if (simpul.tagName == "category" && simpul.getAttribute("android:name") == "android.intent.category.LAUNCHER") adaLauncher = true
                }
                if (adaMain && adaLauncher) {
                    if (nama.startsWith(".")) return paket + nama
                    if (!nama.contains(".")) return paket + "." + nama
                    return nama
                }
            }
        }
        return null
    }

    private fun cariBerkasSumber(utama: File, namaSederhana: String): File? {
        val hasil = ArrayList<File>()
        for (akarNama in listOf("java", "kotlin")) {
            val akar = File(utama, akarNama)
            if (!akar.isDirectory) continue
            kumpulkanBerkas(akar, namaSederhana + ".kt", hasil)
            kumpulkanBerkas(akar, namaSederhana + ".java", hasil)
        }
        if (hasil.isEmpty()) return null
        return hasil.sortedBy { it.path.length }.first()
    }

    private fun tambahFolderUpdate(context: Context, info: InfoProyek, token: String, tautanRepo: String): String? {
        val bahasa = if (info.kotlin) "kt" else "java"
        val akhiran = if (info.kotlin) "kt" else "java"
        val jalurPaket = info.paket.replace(".", File.separator)
        val folderUpdate = File(File(info.akarSumber, jalurPaket), "update")
        folderUpdate.mkdirs()
        val kunci = bacaKunciEnkripsi(context)
        val tokenTerenkripsi = enkripsiNilai(token, kunci)
        val tautanTerenkripsi = enkripsiNilai(tautanRepo, kunci)
        val daftar = listOf("MainActivity", "PemeriksaPembaruan", "PemasangPembaruan", "TokenPembaruan", "PembantuPembaruan")
        for (nama in daftar) {
            var teks = bacaAsetTeks(context, "template/" + bahasa + "/" + nama + "." + akhiran)
            teks = teks.replace("__PAKET__", info.paket)
            if (nama == "TokenPembaruan") {
                teks = teks.replace("TOKEN_GITHUB = \"\"", "TOKEN_GITHUB = \"" + tokenTerenkripsi + "\"")
                teks = teks.replace("TAUTAN_REPO = \"https://github.com/syudat/nama-repo\"", "TAUTAN_REPO = \"" + tautanTerenkripsi + "\"")
                if (!teks.contains("TOKEN_GITHUB = \"" + tokenTerenkripsi + "\"") || !teks.contains("TAUTAN_REPO = \"" + tautanTerenkripsi + "\"")) {
                    throw GalatPasang("Berkas token tidak berisi placeholder yang diharapkan.")
                }
            }
            File(folderUpdate, nama + "." + akhiran).writeText(teks, Charsets.UTF_8)
        }
        val folderAset = File(info.utama, "assets")
        folderAset.mkdirs()
        context.assets.open("template/kunci").use { masuk ->
            FileOutputStream(File(folderAset, "kunci")).use { keluar ->
                val bufer = ByteArray(8192)
                var dibaca: Int
                while (masuk.read(bufer).also { dibaca = it } != -1) {
                    keluar.write(bufer, 0, dibaca)
                }
            }
        }
        val proyek = info.rootProyek
        val skrip = bacaAsetTeks(context, "template/enkripsi-token.py")
        File(proyek, "enkripsi-token.py").writeText(skrip, Charsets.UTF_8)
        val folderLayout = File(File(info.utama, "res"), "layout")
        folderLayout.mkdirs()
        val berkasLayout = File(folderLayout, "activity_update.xml")
        var catatan: String? = null
        if (berkasLayout.isFile) {
            catatan = "activity_update.xml sudah ada, tidak ditimpa"
        } else {
            val layout = bacaAsetTeks(context, "template/activity_update.xml")
            berkasLayout.writeText(layout, Charsets.UTF_8)
        }
        val folderXml = File(File(info.utama, "res"), "xml")
        folderXml.mkdirs()
        val berkasJalur = File(folderXml, "file_paths.xml")
        if (!berkasJalur.isFile) {
            val jalur = bacaAsetTeks(context, "template/file_paths.xml")
            berkasJalur.writeText(jalur, Charsets.UTF_8)
        }
        gabungStrings(context, info)
        return catatan
    }

    private fun bacaAsetTeks(context: Context, jalur: String): String {
        return context.assets.open(jalur).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    private fun enkripsiNilai(nilai: String, kunci: ByteArray): String {
        val data = nilai.toByteArray(Charsets.UTF_8)
        val hasil = ByteArray(data.size)
        for (i in data.indices) {
            hasil[i] = (data[i].toInt() xor kunci[i % kunci.size].toInt()).toByte()
        }
        val digit = "0123456789abcdef"
        val pembangun = StringBuilder()
        for (b in hasil) {
            val v = b.toInt() and 0xFF
            pembangun.append(digit[v shr 4])
            pembangun.append(digit[v and 0x0F])
        }
        return "X:" + pembangun.toString()
    }

    private fun bacaKunciEnkripsi(context: Context): ByteArray {
        return try {
            val teks = context.assets.open("template/kunci").use {
                it.readBytes().toString(Charsets.UTF_8).trim()
            }
            if (teks.isEmpty()) "KausarUpdate2026".toByteArray(Charsets.UTF_8)
            else teks.toByteArray(Charsets.UTF_8)
        } catch (e: Exception) {
            "KausarUpdate2026".toByteArray(Charsets.UTF_8)
        }
    }

    private fun gabungStrings(context: Context, info: InfoProyek) {
        val folderValues = File(File(info.utama, "res"), "values")
        folderValues.mkdirs()
        val berkasStrings = File(folderValues, "strings.xml")
        val dokTemplate = bacaXmlDariTeks(bacaAsetTeks(context, "template/update_strings.xml"))
        if (!berkasStrings.isFile) {
            tulisXml(dokTemplate, berkasStrings)
            return
        }
        val dok = bacaXml(berkasStrings)
        val akar = dok.documentElement
        val ada = HashSet<String>()
        val daftar = dok.getElementsByTagName("string")
        for (i in 0 until daftar.length) {
            val simpul = daftar.item(i) as? Element ?: continue
            ada.add(simpul.getAttribute("name"))
        }
        val baru = dokTemplate.getElementsByTagName("string")
        for (i in 0 until baru.length) {
            val simpul = baru.item(i) as? Element ?: continue
            val nama = simpul.getAttribute("name")
            if (nama.isEmpty() || ada.contains(nama)) continue
            val salinan = dok.importNode(simpul, true)
            akar.appendChild(salinan)
        }
        tulisXml(dok, berkasStrings)
    }

    private fun aturManifest(info: InfoProyek) {
        val dok = bacaXml(info.manifest)
        val akar = dok.documentElement
        tambahIzin(dok, akar, "android.permission.INTERNET")
        tambahIzin(dok, akar, "android.permission.REQUEST_INSTALL_PACKAGES")
        val aplikasi = dok.getElementsByTagName("application").item(0) as? Element
            ?: throw GalatPasang("Elemen application tidak ditemukan di manifest.")
        tambahActivityUpdate(dok, aplikasi, info.paket)
        tambahFileProvider(dok, aplikasi)
        tulisXml(dok, info.manifest)
    }

    private fun tambahIzin(dok: Document, akar: Element, nama: String) {
        val daftar = dok.getElementsByTagName("uses-permission")
        for (i in 0 until daftar.length) {
            val simpul = daftar.item(i) as? Element ?: continue
            if (simpul.getAttribute("android:name") == nama) return
        }
        val izin = dok.createElement("uses-permission")
        izin.setAttribute("android:name", nama)
        akar.insertBefore(izin, akar.firstChild)
    }

    private fun tambahActivityUpdate(dok: Document, aplikasi: Element, paket: String) {
        val daftar = dok.getElementsByTagName("activity")
        for (i in 0 until daftar.length) {
            val simpul = daftar.item(i) as? Element ?: continue
            val nama = simpul.getAttribute("android:name")
            if (nama == ".update.MainActivity" || nama == paket + ".update.MainActivity") return
        }
        val aktivitas = dok.createElement("activity")
        aktivitas.setAttribute("android:name", ".update.MainActivity")
        aktivitas.setAttribute("android:exported", "false")
        aktivitas.setAttribute("android:label", "@string/judul_update")
        aplikasi.appendChild(aktivitas)
    }

    private fun tambahFileProvider(dok: Document, aplikasi: Element) {
        val daftar = dok.getElementsByTagName("provider")
        for (i in 0 until daftar.length) {
            val simpul = daftar.item(i) as? Element ?: continue
            if (simpul.getAttribute("android:name") == "androidx.core.content.FileProvider") return
        }
        val penyedia = dok.createElement("provider")
        penyedia.setAttribute("android:name", "androidx.core.content.FileProvider")
        penyedia.setAttribute("android:authorities", "\${applicationId}.fileprovider")
        penyedia.setAttribute("android:exported", "false")
        penyedia.setAttribute("android:grantUriPermissions", "true")
        val meta = dok.createElement("meta-data")
        meta.setAttribute("android:name", "android.support.FILE_PROVIDER_PATHS")
        meta.setAttribute("android:resource", "@xml/file_paths")
        penyedia.appendChild(meta)
        aplikasi.appendChild(penyedia)
    }

    private fun sambungkanActivity(info: InfoProyek): String? {
        val isi = info.peluncur.readText(Charsets.UTF_8)
        if (isi.contains("PembantuPembaruan.periksaDanTampilkan")) return null
        val pemicu = if (info.kotlin) {
            info.paket + ".update.PembantuPembaruan.periksaDanTampilkan(this)"
        } else {
            info.paket + ".update.PembantuPembaruan.periksaDanTampilkan(this);"
        }
        val barisSisip = sambungkanKeOnCreate(isi, info.kotlin, pemicu)
        if (barisSisip == null) {
            return "Tidak ditemukan titik aman di " + info.namaPeluncur + ". Tambahkan baris ini sendiri di dalam onCreate, tepat setelah setContentView atau setContent:\n" + pemicu
        }
        info.peluncur.writeText(barisSisip, Charsets.UTF_8)
        return null
    }

    private fun sambungkanKeOnCreate(isi: String, kotlin: Boolean, pemicu: String): String? {
        val awalOnCreate = cariAwalOnCreate(isi, kotlin) ?: return null
        val bukaBadan = isi.indexOf('{', awalOnCreate)
        if (bukaBadan < 0) return null
        val tutupBadan = indeksTutup(isi, bukaBadan, '{', '}')
        if (tutupBadan < 0) return null
        val badan = isi.substring(bukaBadan, tutupBadan)
        val jangkarView = badan.indexOf("setContentView(")
        val jangkarCompose = cariSetContent(badan)
        val baris = isi.lines()
        if (jangkarView >= 0 && (jangkarCompose < 0 || jangkarView < jangkarCompose)) {
            val posisiMutlak = bukaBadan + jangkarView
            val bukaKurung = isi.indexOf('(', posisiMutlak)
            val tutupKurung = indeksTutup(isi, bukaKurung, '(', ')')
            if (tutupKurung < 0) return null
            val barisSisip = nomorBaris(isi, tutupKurung)
            return sisipkanBaris(baris, barisSisip, pemicu)
        }
        if (jangkarCompose >= 0) {
            val posisiMutlak = bukaBadan + jangkarCompose
            var i = posisiMutlak + "setContent".length
            while (i < isi.length && (isi[i] == ' ' || isi[i] == '\t')) i++
            if (i < isi.length && isi[i] == '{') {
                val tutupKurawal = indeksTutup(isi, i, '{', '}')
                if (tutupKurawal < 0) return null
                val barisSisip = nomorBaris(isi, tutupKurawal)
                return sisipkanBaris(baris, barisSisip, pemicu)
            }
            if (i < isi.length && isi[i] == '(') {
                val tutupKurung = indeksTutup(isi, i, '(', ')')
                if (tutupKurung < 0) return null
                val barisSisip = nomorBaris(isi, tutupKurung)
                return sisipkanBaris(baris, barisSisip, pemicu)
            }
            return null
        }
        return null
    }

    private fun cariSetContent(badan: String): Int {
        var dari = 0
        while (true) {
            val posisi = badan.indexOf("setContent", dari)
            if (posisi < 0) return -1
            val sesudah = posisi + "setContent".length
            if (badan.startsWith("View", sesudah)) {
                dari = sesudah
                continue
            }
            return posisi
        }
    }

    private fun cariAwalOnCreate(isi: String, kotlin: Boolean): Int? {
        val pola = if (kotlin) "override fun onCreate(" else "onCreate("
        val posisi = isi.indexOf(pola)
        if (posisi < 0) return null
        return posisi
    }

    private fun nomorBaris(isi: String, posisi: Int): Int {
        var nomor = 0
        var i = 0
        while (i < posisi && i < isi.length) {
            if (isi[i] == '\n') nomor++
            i++
        }
        return nomor
    }

    private fun sisipkanBaris(baris: List<String>, sesudahBaris: Int, pemicu: String): String {
        val lekukan = baris[sesudahBaris].takeWhile { it == ' ' || it == '\t' }
        val baru = baris.toMutableList()
        baru.add(sesudahBaris + 1, lekukan + pemicu)
        return baru.joinToString("\n")
    }

    private fun indeksTutup(teks: String, awal: Int, buka: Char, tutup: Char): Int {
        var dalam = 1
        var i = awal + 1
        while (i < teks.length) {
            val c = teks[i]
            if (c == '/' && i + 1 < teks.length && teks[i + 1] == '/') {
                val akhir = teks.indexOf('\n', i)
                i = if (akhir < 0) teks.length else akhir
                continue
            }
            if (c == '/' && i + 1 < teks.length && teks[i + 1] == '*') {
                val akhir = teks.indexOf("*/", i + 2)
                i = if (akhir < 0) teks.length else akhir + 2
                continue
            }
            if (c == '"' && i + 2 < teks.length && teks[i + 1] == '"' && teks[i + 2] == '"') {
                val akhir = teks.indexOf("\"\"\"", i + 3)
                i = if (akhir < 0) teks.length else akhir + 3
                continue
            }
            if (c == '"') {
                i++
                while (i < teks.length) {
                    if (teks[i] == '\\') {
                        i += 2
                        continue
                    }
                    if (teks[i] == '"') {
                        i++
                        break
                    }
                    i++
                }
                continue
            }
            if (c == '\'') {
                i++
                while (i < teks.length) {
                    if (teks[i] == '\\') {
                        i += 2
                        continue
                    }
                    if (teks[i] == '\'') {
                        i++
                        break
                    }
                    i++
                }
                continue
            }
            if (c == buka) dalam++
            if (c == tutup) {
                dalam--
                if (dalam == 0) return i
            }
            i++
        }
        return -1
    }

    private fun siapkanBuild(kerja: File): String? {
        val folder = File(kerja, ".github/workflows")
        if (!folder.isDirectory) return "tidak ada workflow, dilewati"
        val berkas = folder.listFiles()?.filter { it.isFile && (it.name.endsWith(".yml") || it.name.endsWith(".yaml")) } ?: emptyList()
        var diubah = 0
        for (f in berkas) {
            val isi = f.readText(Charsets.UTF_8)
            if (!isi.contains("gradle", true)) continue
            if (isi.contains("enkripsi-token.py")) continue
            val baru = sisipkanLangkahEnkripsi(isi) ?: continue
            f.writeText(baru, Charsets.UTF_8)
            diubah++
        }
        return if (diubah > 0) diubah.toString() + " workflow diubah" else "tidak ada yang perlu diubah"
    }

    private fun sisipkanLangkahEnkripsi(isi: String): String? {
        val baris = isi.lines()
        var barisGradle = -1
        for (i in baris.indices) {
            if (baris[i].contains("gradle", true)) {
                barisGradle = i
                break
            }
        }
        if (barisGradle < 0) return null
        var awalLangkah = -1
        for (i in barisGradle downTo 0) {
            if (baris[i].trimStart().startsWith("- ")) {
                awalLangkah = i
                break
            }
        }
        if (awalLangkah < 0) return null
        val lekukan = baris[awalLangkah].takeWhile { it == ' ' }
        val blok = listOf(
            lekukan + "- name: Enkripsi token pembaruan",
            lekukan + "  run: |",
            lekukan + "    SKRIP=$(find . -maxdepth 4 -name enkripsi-token.py ! -path \"*/build/*\" | head -n 1)",
            lekukan + "    if [ -n \"\$SKRIP\" ]; then",
            lekukan + "      python3 \"\$SKRIP\"",
            lekukan + "    fi"
        )
        val baru = baris.toMutableList()
        baru.addAll(awalLangkah, blok)
        return baru.joinToString("\n")
    }

    private fun simpanZip(kerja: File, tujuan: File) {
        tujuan.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(tujuan))).use { keluar ->
            val dasar = kerja.canonicalPath
            val semua = ArrayList<File>()
            kumpulkanSemua(kerja, semua)
            for (f in semua.sortedBy { it.path }) {
                val relatif = f.canonicalPath.substring(dasar.length + 1).replace(File.separator, "/")
                val entri = ZipEntry(relatif)
                entri.time = f.lastModified()
                keluar.putNextEntry(entri)
                FileInputStream(f).use { masuk ->
                    val bufer = ByteArray(8192)
                    var dibaca: Int
                    while (masuk.read(bufer).also { dibaca = it } != -1) {
                        keluar.write(bufer, 0, dibaca)
                    }
                }
                keluar.closeEntry()
            }
        }
    }

    private fun kumpulkanSemua(dasar: File, hasil: MutableList<File>) {
        val daftar = dasar.listFiles() ?: return
        for (f in daftar.sortedBy { it.name }) {
            if (f.isDirectory) {
                kumpulkanSemua(f, hasil)
            } else {
                hasil.add(f)
            }
        }
    }

    private fun bacaXml(berkas: File): Document {
        val pabrik = DocumentBuilderFactory.newInstance()
        pabrik.isNamespaceAware = false
        return pabrik.newDocumentBuilder().parse(berkas)
    }

    private fun bacaXmlDariTeks(teks: String): Document {
        val pabrik = DocumentBuilderFactory.newInstance()
        pabrik.isNamespaceAware = false
        return pabrik.newDocumentBuilder().parse(teks.byteInputStream(Charsets.UTF_8))
    }

    private fun tulisXml(dok: Document, berkas: File) {
        val pengubah = TransformerFactory.newInstance().newTransformer()
        pengubah.setOutputProperty(OutputKeys.INDENT, "yes")
        pengubah.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4")
        pengubah.setOutputProperty(OutputKeys.ENCODING, "UTF-8")
        pengubah.transform(DOMSource(dok), StreamResult(berkas))
    }
}
