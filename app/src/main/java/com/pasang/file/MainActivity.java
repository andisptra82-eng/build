package com.pasang.file;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.widget.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private IFileService service;
    private Uri uri;
    private String name;
    private TextView status;
    private EditText folder;
    private CheckBox unzip;
    private Shizuku.UserServiceArgs args;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName c, IBinder b) {
            service = IFileService.Stub.asInterface(b);
            status.setText("Shizuku siap");
        }
        @Override public void onServiceDisconnected(ComponentName c) {
            service = null;
            status.setText("Shizuku terputus");
        }
    };
    private final Shizuku.OnBinderReceivedListener onBinder = this::connect;
    private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> connect();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 48, 48, 48);
        box.setFitsSystemWindows(true);
        status = new TextView(this);
        status.setText("Menunggu Shizuku. Pastikan Shizuku sudah berjalan.");
        Button pick = new Button(this);
        pick.setText("1. Pilih file / ZIP");
        Button browse = new Button(this);
        browse.setText("2. Pilih folder");
        browse.setOnClickListener(v -> browse(""));
        folder = new EditText(this);
        folder.setHint("Folder di Android/data");
        unzip = new CheckBox(this);
        unzip.setText("Ekstrak ZIP");
        Button go = new Button(this);
        go.setText("3. Pasang");
        box.addView(pick);
        box.addView(browse);
        box.addView(folder);
        box.addView(unzip);
        box.addView(go);
        box.addView(status);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);

        folder.setText(getPreferences(MODE_PRIVATE).getString("folder", ""));
        pick.setOnClickListener(v -> startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1));
        go.setOnClickListener(v -> install());

        args = new Shizuku.UserServiceArgs(new ComponentName(getPackageName(), FileService.class.getName()))
                .daemon(false).processNameSuffix("file").version(2);
        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListenerSticky(onBinder);
    }

    private void connect() {
        if (Shizuku.isPreV11()) status.setText("Perbarui aplikasi Shizuku");
        else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) Shizuku.bindUserService(args, connection);
        else if (Shizuku.shouldShowRequestPermissionRationale()) status.setText("Izinkan aplikasi ini di dalam Shizuku");
        else Shizuku.requestPermission(1);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        uri = data.getData();
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            name = c != null && c.moveToFirst() ? c.getString(0) : uri.getLastPathSegment();
        }
        status.setText("Dipilih: " + name);
    }

    private void browse(String path) {
        String[] names = null;
        try {
            if (service != null) names = service.folders(path);
        } catch (RemoteException e) {
            // names tetap null, pesan di bawah
        }
        if (names == null) {
            status.setText("Folder tidak bisa dibuka. Pastikan Shizuku siap.");
            return;
        }
        String[] items = names;
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("Android/data/" + path)
                .setItems(items, (d, i) -> browse(path.isEmpty() ? items[i] : path + "/" + items[i]))
                .setNegativeButton("Batal", null);
        if (!path.isEmpty()) {
            dialog.setPositiveButton("Pakai folder ini", (d, i) -> folder.setText(path));
            dialog.setNeutralButton("Kembali", (d, i) -> browse(path.substring(0, Math.max(0, path.lastIndexOf('/')))));
        }
        dialog.show();
    }

    private void install() {
        String sub = folder.getText().toString().trim();
        if (service == null || uri == null || sub.isEmpty()) {
            status.setText("Cek: Shizuku siap, file sudah dipilih, folder sudah diisi");
            return;
        }
        getPreferences(MODE_PRIVATE).edit().putString("folder", sub).apply();
        boolean extract = unzip.isChecked();
        status.setText("Memasang...");
        new Thread(() -> {
            String result;
            try (ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(uri, "r")) {
                result = service.install(fd, sub, name, extract);
            } catch (Exception e) {
                result = "Gagal: " + e.getMessage();
            }
            String text = result;
            runOnUiThread(() -> status.setText(text));
        }).start();
    }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeRequestPermissionResultListener(onPermission);
        if (service != null) Shizuku.unbindUserService(args, connection, true);
        super.onDestroy();
    }
}
