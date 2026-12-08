Update Otomatis

Aplikasi pengelola pembaruan untuk aplikasi-aplikasi kamu sendiri. Aplikasi ini mengunggah APK dan berkas pembaruan ke GitHub, lalu aplikasi yang dikelola memeriksa pembaruan dari sana. Aplikasi ini HANYA mengunggah berkas ke GitHub. Aplikasi ini TIDAK membongkar APK, TIDAK mengubah isi APK, dan TIDAK menandatangani APK.

Cara memakai

1. Buka aplikasi, masukkan token GitHub kamu sekali di awal. Token tersimpan di SharedPreferences di HP ini, tidak dikirim ke mana pun selain ke api.github.com.
2. Token yang dipakai: Personal Access Token. Token klasik dengan scope repo bisa membuat repositori dan menulis berkas. Token fine-grained butuh izin Repositories (baca dan tulis) untuk repositori yang dikelola, ditambah izin membuat repositori bila memakai tombol Buat untuk membuat repositori baru.
3. Menu Buat Baru ada di urutan pertama, menu Manajemen Aplikasi ada di urutan kedua.
4. Di Buat Baru: tulis nama aplikasi, pilih APK, isi dua repositori, lalu tekan Buat. Aplikasi membuat kedua repositori bila belum ada, lalu mendaftarkan aplikasi itu. Tautan repositori hanya ditampilkan sebagai teks, TIDAK disalin otomatis ke papan klip.
5. Di Manajemen Aplikasi: ketuk satu aplikasi untuk membuka layarnya. Tampilan seperti WhatsApp: kotak edit pesan server, tombol Lampirkan di sampingnya untuk memilih APK, dan di sebelah kiri kotak edit ada tulisan Memproses beserta kemajuan pengunggahan saat pengiriman berjalan.
6. Tekan Kirim untuk mengirim ke server. Ada dua jenis kiriman, ditentukan oleh lampiran: bila tidak ada APK yang dilampirkan, kiriman itu adalah pesan broadcast; bila ada APK yang dilampirkan, kiriman itu adalah pembaruan. Jenis kiriman terlihat di layar detail sebagai "Jenis: Pesan Broadcast" atau "Jenis: Pembaruan".
7. Setelah pengiriman berhasil, muncul tombol Pasang APK di HP Ini untuk memasang APK yang baru diunggah dan mengujinya.

Pesan broadcast dan pembaruan

Kirim tanpa APK berarti pesan broadcast: hanya pesan yang dikirim, disimpan sebagai siaran.txt di Repo File. Pesan broadcast tidak menaikkan kode versi dan tidak mengubah versi.txt, dialog.txt, atau Repo Aplikasi. Aplikasi yang dikelola menampilkan pesan broadcast dalam dialog sederhana dengan satu tombol Tutup, dan pesan yang sama tidak ditampilkan lagi kecuali isinya berubah.
Kirim dengan APK berarti pembaruan: APK diunggah ke Repo Aplikasi, lalu versi.txt, pesan.txt, dan dialog.txt ditulis ke Repo File. Kode versi naik otomatis 1 setiap kali kirim pembaruan.

Dua repositori

Setiap aplikasi yang dikelola memakai dua repositori sekaligus.
Repo File berisi berkas pembaruan yang dibaca aplikasi yang dikelola: versi.txt, pesan.txt, dialog.txt, dan siaran.txt.
Repo Aplikasi berisi berkas APK hasil pembaruan.

Format berkas di Repo File

versi.txt, empat baris:
Baris 1: kode versi, angka bulat, naik 1 setiap pembaruan.
Baris 2: nama versi, contoh 1.2.
Baris 3: nama berkas APK, contoh capcut-v1.2.apk.
Baris 4: interval pemeriksaan pembaruan dalam detik. 0 berarti hanya saat aplikasi dibuka. Contoh 30 berarti setiap 30 detik, 60 berarti setiap 1 menit, 300 berarti setiap 5 menit, 900 berarti setiap 15 menit, 3600 berarti setiap 1 jam, 86400 berarti setiap 1 hari.

pesan.txt berisi pesan server yang ditampilkan ke pengguna.

dialog.txt, tiga baris:
Baris 1: judul dialog pembaruan.
Baris 2: teks tombol batal.
Baris 3: teks tombol instal.
Bila dialog.txt tidak ada, aplikasi yang dikelola memakai judul Pembaruan Tersedia, tombol batal Nanti, dan tombol instal Perbarui.

siaran.txt berisi pesan broadcast. Pesan ini ditampilkan ke pengguna sebagai pesan biasa, tanpa tombol instal dan tanpa mengubah versi. Bila siaran.txt tidak ada, tidak ada pesan broadcast yang ditampilkan.

Pasang Update ke Aplikasi (otomatis, dari ZIP sumber)

Menu "Pasang Update ke Aplikasi" di layar utama menambahkan kemampuan pembaruan otomatis ke proyek sumber aplikasi lain, tanpa perlu bantuan Muse. Cara pakainya: ketuk menu itu, pilih ZIP proyek sumber aplikasi (bukan APK), isi dua kotak di bawahnya, lalu ketuk Pasang Update. Kotak pertama "Nama Repository Update" diisi nama repository tempat berkas pembaruan dan APK akan diunggah (boleh nama saja, boleh tautan lengkap, boleh juga dengan awalan pemilik). Kotak kedua "Token GitHub" diisi token GitHub; kotak ini sudah terisi otomatis dari token yang tersimpan di manajer, dan bisa diubah bila perlu token yang lain. Manajer mengerjakan langkah-langkah ini dan menampilkan log tiap langkah di layar: Membongkar ZIP, Mendeteksi proyek, Menambahkan folder update, Mengatur izin dan manifest, Menyambungkan cek pembaruan, Menyiapkan build, Menyimpan ZIP hasil. ZIP asli kamu tidak diubah; hasilnya adalah ZIP baru yang bisa dibagikan dari tombol Bagikan ZIP Hasil. Setelah pemasangan berhasil, manajer otomatis memeriksa repository di GitHub dan membuatnya (privat) bila belum ada, lalu mendaftarkan aplikasi ke daftar Manajemen Aplikasi, jadi aplikasi itu langsung muncul di menu Manajemen Aplikasi. Repository file dan repository aplikasi diisi repository yang sama, karena kode update yang disuntikkan memakai satu repository untuk berkas teks dan APK. Bila repository gagal dibuat (misalnya token tidak valid atau tidak ada jaringan), ZIP hasil tetap berlaku dan kegagalannya ditampilkan di log; aplikasi tetap didaftarkan ke daftar.
Yang ditambahkan ke proyek: folder update di bawah paket aplikasi (layar pembaruan, pemeriksa versi, pemasang APK, token terenkripsi, dan pembantu dialog), berkas kunci di assets, skrip enkripsi-token.py di root proyek, layout layar pembaruan, file_paths.xml, dan string pembaruan yang digabung ke strings.xml tanpa menimpa string yang sudah ada. Token GitHub dan tautan repository yang diisi di layar Pasang Update langsung ditulis ke dalam berkas token di folder update dalam keadaan terenkripsi (XOR dengan kunci di assets, format X: ditambah heksadesimal), jadi tidak perlu lagi membuka dan mengisi berkas token secara manual. Skrip enkripsi-token.py tetap disertakan dan akan melewati nilai yang sudah terenkripsi bila dijalankan lagi. Manifest ditambah izin INTERNET dan REQUEST_INSTALL_PACKAGES, entri activity update, dan FileProvider bila belum ada. Cek pembaruan disambungkan ke Activity peluncur dengan satu baris pemicu di dalam onCreate, tepat setelah setContentView (proyek View) atau setelah blok setContent (proyek Compose). Bila ada workflow GitHub Actions yang menjalankan Gradle, ditambahkan langkah enkripsi token sebelum build.
Proyek yang didukung: Android Java, Kotlin, dan Jetpack Compose. Aplikasi WebView tetap proyek Android, jadi ikut tercakup dengan cara yang sama. Manajer memilih template Kotlin atau Java sesuai bahasa Activity peluncur, dan memakai nama paket asli proyek itu. ZIP yang bukan proyek sumber Android (tidak ada AndroidManifest.xml) ditolak dengan pesan yang jelas dan tidak diubah.
Langkah lanjut setelah menerima ZIP hasil: 1) Bangun ZIP hasil menjadi APK. Token dan tautan repository sudah terisi dan terenkripsi di dalam folder update, jadi tidak perlu lagi mengisi token secara manual. 2) Pasang APK itu di HP, lalu unggah versi barunya lewat manajer ini (aplikasi sudah ada di daftar Manajemen Aplikasi).

Batas yang perlu diketahui soal fitur ini

Penyambungan ke Activity peluncur dilakukan dengan penyisipan teks yang mencari onCreate lalu setContentView atau setContent. Bila Activity peluncur bentuknya tidak biasa (tidak ada onCreate yang jelas, atau tidak memakai setContentView/setContent), manajer tidak mengubah berkas itu dan menampilkan pesan yang memberitahu persis satu baris yang harus ditambahkan dan di mana. Template memakai androidx AppCompat (AppCompatActivity dan AlertDialog), jadi proyek target perlu dependensi appcompat, seperti kebanyakan template Android Studio. Manajer ini TIDAK membongkar APK, TIDAK mengubah isi APK, dan TIDAK menandatangani APK; fitur ini hanya bekerja pada ZIP proyek sumber.

Interval update dan dialog

Di layar detail aplikasi ada tombol Atur Interval Update dengan pilihan 30 detik, 1 menit, 5 menit, 15 menit, 1 jam, 1 hari, dan Hanya saat aplikasi dibuka. Ada juga kolom Judul Dialog Pembaruan, Teks Tombol Batal, dan Teks Tombol Instal. Semua pengaturan itu tersimpan per aplikasi dan ikut terkirim saat menekan Kirim. Catatan jujur: interval 30 detik membuat aplikasi memeriksa server sangat sering, jadi kuota dan baterai lebih cepat habis. Pilihan bawaan adalah Hanya saat aplikasi dibuka.

Tanda tangan APK

APK manajer ini dibangun dengan kunci debug tetap di app/debug-tetap.keystore, supaya APK hasil build berikutnya bisa menimpa APK lama tanpa uninstall. Kunci ini sama seperti pola di Game Tukang Servis. Jangan hapus atau ganti berkas itu. Aplikasi ini tidak menandatangani APK lain di dalam aplikasi.

Batas yang perlu diketahui

Tidak ada kompilasi Gradle penuh di mesin ini, jadi proyek ini belum pernah dikompilasi di sini. APK dibangun lewat GitHub Actions dari workflow .github/workflows/bangun-apk.yml. Bila build di GitHub Actions melaporkan galat kompilasi, kirim pesan galatnya untuk diperbaiki.
Aplikasi ini memakai HttpURLConnection dan org.json, tanpa pustaka jaringan tambahan. Unggahan APK memakai GitHub Contents API, jadi ukuran APK dibatasi sekitar 100 MB oleh GitHub. Aplikasi ini membatasi APK yang diunggah sampai 50 MB; APK yang lebih besar ditolak dengan pesan dan tidak diunggah, supaya aplikasi tidak kehabisan memori.
Pengiriman tidak lagi membuat aplikasi berhenti: bila pengunggahan gagal karena alasan apa pun (koneksi putus, token salah, berkas terlalu besar, atau galat lain), aplikasi menampilkan pesan galat di layar, bukan berhenti. Unggahan APK tidak lagi mengunduh isi APK dari server untuk mengambil SHA; aplikasi mencoba mengunggah dulu, dan hanya bila server meminta SHA, aplikasi mengambil SHA lewat Git Trees API tanpa mengunduh isi berkas.
Aplikasi ini hanya mengunggah berkas dan memasang update ke ZIP proyek sumber. Penyisipan kode pembaruan ke dalam APK yang sudah jadi dan penandatanganan di dalam aplikasi TIDAK ada di build ini dan tidak akan ditambahkan, karena APK yang dibongkar lalu dipasang ulang tandatangannya berubah sehingga Android menolaknya sebagai pembaruan.
Aplikasi ini murni Kotlin dan Java tanpa kode native, jadi berjalan di arm64-v8a dan armeabi-v7a. Target SDK 35, jadi berjalan di Android 16.
