package __PAKET__.update;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import __PAKET__.R;

public class MainActivity extends AppCompatActivity {

    private InfoPembaruan info = null;
    private boolean sedangMengunduh = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_update);
        setTitle(R.string.judul_update);
        ((Button) findViewById(R.id.tombol_unduh)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mulaiUnduh();
            }
        });
        ((Button) findViewById(R.id.tombol_kembali)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        InfoPembaruan dariIntent = bacaDariIntent(getIntent());
        if (dariIntent != null) {
            tampilkan(dariIntent);
        } else {
            periksaUlang();
        }
    }

    @Override
    protected void onActivityResult(int kodeMinta, int kodeHasil, Intent data) {
        super.onActivityResult(kodeMinta, kodeHasil, data);
        if (PemasangPembaruan.lanjutkanSetelahIzin(this, kodeMinta, kodeHasil)) {
            umumkan(getString(R.string.status_update_siap));
        }
    }

    private InfoPembaruan bacaDariIntent(Intent niat) {
        if (!niat.hasExtra("kode_versi")) return null;
        int kode = niat.getIntExtra("kode_versi", 0);
        String nama = niat.getStringExtra("nama_versi");
        if (nama == null) return null;
        String apk = niat.getStringExtra("nama_apk");
        if (apk == null) return null;
        String pesan = niat.getStringExtra("pesan");
        if (pesan == null) pesan = "";
        String pemilik = niat.getStringExtra("pemilik");
        if (pemilik == null) return null;
        String repo = niat.getStringExtra("repo");
        if (repo == null) return null;
        String cabang = niat.getStringExtra("cabang");
        if (cabang == null) return null;
        int interval = niat.getIntExtra("interval_detik", 0);
        String judul = niat.getStringExtra("judul_dialog");
        if (judul == null) judul = "Pembaruan Tersedia";
        String batal = niat.getStringExtra("tombol_batal");
        if (batal == null) batal = "Nanti";
        String pasang = niat.getStringExtra("tombol_pasang");
        if (pasang == null) pasang = "Perbarui";
        return new InfoPembaruan(kode, nama, apk, pesan, pemilik, repo, cabang, interval, judul, batal, pasang, "");
    }

    private void tampilkan(InfoPembaruan data) {
        info = data;
        teks(R.id.info_versi, getString(R.string.info_update_versi, data.namaVersi));
        teks(R.id.pesan, data.pesan);
        ((Button) findViewById(R.id.tombol_unduh)).setEnabled(true);
        umumkan(getString(R.string.status_update_tersedia));
    }

    private void periksaUlang() {
        ((Button) findViewById(R.id.tombol_unduh)).setEnabled(false);
        umumkan(getString(R.string.status_update_memeriksa));
        final android.content.Context konteks = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final InfoPembaruan hasil = PemeriksaPembaruan.periksa(konteks);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        if (hasil != null) {
                            tampilkan(hasil);
                        } else {
                            teks(R.id.info_versi, getString(R.string.info_update_tidak_ada));
                            teks(R.id.pesan, "");
                            umumkan(getString(R.string.status_update_tidak_tersedia));
                        }
                    }
                });
            }
        }).start();
    }

    private void mulaiUnduh() {
        final InfoPembaruan data = info;
        if (data == null) return;
        if (sedangMengunduh) return;
        sedangMengunduh = true;
        ((Button) findViewById(R.id.tombol_unduh)).setEnabled(false);
        teks(R.id.kemajuan, getString(R.string.format_kemajuan, 0));
        ((ProgressBar) findViewById(R.id.kemajuan_bar)).setProgress(0);
        umumkan(getString(R.string.status_update_mengunduh));
        PemasangPembaruan.unduhDanPasang(this, data,
            new PemasangPembaruan.KemajuanListener() {
                @Override
                public void saatKemajuan(int persen) {
                    teks(R.id.kemajuan, getString(R.string.format_kemajuan, persen));
                    ((ProgressBar) findViewById(R.id.kemajuan_bar)).setProgress(persen);
                }
            },
            new PemasangPembaruan.SelesaiListener() {
                @Override
                public void saatSelesai(boolean berhasil) {
                    sedangMengunduh = false;
                    if (berhasil) {
                        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                            umumkan(getString(R.string.status_update_izin));
                        } else {
                            umumkan(getString(R.string.status_update_siap));
                        }
                    } else {
                        ((Button) findViewById(R.id.tombol_unduh)).setEnabled(true);
                        umumkan(getString(R.string.status_update_gagal));
                    }
                }
            }
        );
    }

    private void teks(int id, String nilai) {
        TextView tampilan = (TextView) findViewById(id);
        tampilan.setText(nilai);
        tampilan.setContentDescription(nilai);
    }

    private void umumkan(String nilai) {
        teks(R.id.status, nilai);
    }
}
