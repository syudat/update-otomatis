package com.kausar.updateotomatis

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

object PemasangApk {

    const val KODE_MINTA_IZIN = 9001

    private var berkasTertunda: File? = null

    fun pasang(activity: Activity, berkas: File) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            berkasTertunda = berkas
            val niat = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            niat.data = Uri.parse("package:" + activity.packageName)
            activity.startActivityForResult(niat, KODE_MINTA_IZIN)
            return
        }
        bukaPemasang(activity, berkas)
    }

    fun lanjutkanSetelahIzin(activity: Activity, kodeMinta: Int, kodeHasil: Int): Boolean {
        if (kodeMinta != KODE_MINTA_IZIN) return false
        val berkas = berkasTertunda
        berkasTertunda = null
        if (berkas != null && berkas.exists() && (Build.VERSION.SDK_INT < 26 || activity.packageManager.canRequestPackageInstalls())) {
            bukaPemasang(activity, berkas)
        }
        return true
    }

    private fun bukaPemasang(activity: Activity, berkas: File) {
        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", berkas)
        val niat = Intent(Intent.ACTION_VIEW)
        niat.setDataAndType(uri, "application/vnd.android.package-archive")
        niat.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        niat.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(niat)
    }
}
