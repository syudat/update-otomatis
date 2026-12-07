package __PAKET__.update;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.appcompat.app.AlertDialog;
import __PAKET__.R;

public class PembantuPembaruan {

    public static void periksaDanTampilkan(final Activity activity) {
        final Context konteks = activity.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final InfoPembaruan info = PemeriksaPembaruan.periksa(konteks);
                if (info != null) {
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (activity.isFinishing()) return;
                            tampilkanPembaruanDanSiaran(activity, info);
                        }
                    });
                }
            }
        }).start();
    }

    private static void tampilkanPembaruanDanSiaran(final Activity activity, final InfoPembaruan info) {
        final boolean adaPembaruan = info.kodeVersi > PemeriksaPembaruan.kodeVersiTerpasang(activity);
        boolean siaranBaru = !info.siaran.isEmpty() && !info.siaran.equals(siaranTerakhir(activity));
        if (siaranBaru) {
            AlertDialog dialogSiaran = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.judul_siaran))
                .setMessage(info.siaran)
                .setPositiveButton(activity.getString(R.string.tombol_tutup), null)
                .create();
            dialogSiaran.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface dialog) {
                    simpanSiaranTerakhir(activity, info.siaran);
                    if (adaPembaruan && !activity.isFinishing()) tampilkanDialogPembaruan(activity, info);
                }
            });
            dialogSiaran.show();
        } else if (adaPembaruan) {
            tampilkanDialogPembaruan(activity, info);
        }
    }

    private static void tampilkanDialogPembaruan(final Activity activity, final InfoPembaruan info) {
        String judulDialog = info.judulDialog.trim().isEmpty() ? activity.getString(R.string.dialog_update_judul) : info.judulDialog;
        String tombolBatal = info.tombolBatal.trim().isEmpty() ? activity.getString(R.string.dialog_update_nanti) : info.tombolBatal;
        String tombolPasang = info.tombolPasang.trim().isEmpty() ? activity.getString(R.string.dialog_update_perbarui) : info.tombolPasang;
        new AlertDialog.Builder(activity)
            .setTitle(judulDialog)
            .setMessage(activity.getString(R.string.format_dialog_update, info.namaVersi, info.pesan))
            .setPositiveButton(tombolPasang, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    Intent niat = new Intent(activity, MainActivity.class);
                    niat.putExtra("kode_versi", info.kodeVersi);
                    niat.putExtra("nama_versi", info.namaVersi);
                    niat.putExtra("nama_apk", info.namaApk);
                    niat.putExtra("pesan", info.pesan);
                    niat.putExtra("pemilik", info.pemilik);
                    niat.putExtra("repo", info.repo);
                    niat.putExtra("cabang", info.cabang);
                    niat.putExtra("interval_detik", info.intervalDetik);
                    niat.putExtra("judul_dialog", info.judulDialog);
                    niat.putExtra("tombol_batal", info.tombolBatal);
                    niat.putExtra("tombol_pasang", info.tombolPasang);
                    activity.startActivity(niat);
                }
            })
            .setNegativeButton(tombolBatal, null)
            .show();
    }

    private static String siaranTerakhir(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("update_otomatis", Context.MODE_PRIVATE);
        String nilai = prefs.getString("siaran_terakhir", "");
        return nilai == null ? "" : nilai;
    }

    private static void simpanSiaranTerakhir(Context context, String teks) {
        context.getSharedPreferences("update_otomatis", Context.MODE_PRIVATE).edit().putString("siaran_terakhir", teks).apply();
    }
}
