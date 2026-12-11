package com.pasang.file;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.OpenableColumns;
import android.widget.*;
import java.io.IOException;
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
        Button pickFolder = new Button(this);
        pickFolder.setText("1. Atau pilih folder sumber");
        pickFolder.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 2));
        Button browse = new Button(this);
        browse.setText("2. Pilih folder tujuan");
        browse.setOnClickListener(v -> browse(""));
        folder = new EditText(this);
        folder.setHint("Folder di Android/data");
        unzip = new CheckBox(this);
        unzip.setText("Ekstrak ZIP");
        Button go = new Button(this);
        go.setText("3. Pasang");
        box.addView(pick);
        box.addView(pickFolder);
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
        go.setOnClickListener(v -> install(go));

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
        Uri doc = DocumentsContract.isTreeUri(uri)
                ? DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri)) : uri;
        try (Cursor c = getContentResolver().query(doc, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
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

    private void install(Button go) {
        String sub = folder.getText().toString().trim();
        if (service == null || uri == null || sub.isEmpty()) {
            status.setText("Cek: Shizuku siap, sumber sudah dipilih, folder tujuan sudah diisi");
            return;
        }
        getPreferences(MODE_PRIVATE).edit().putString("folder", sub).apply();
        boolean extract = unzip.isChecked();
        Uri source = uri;
        String sourceName = name;
        go.setEnabled(false);
        status.setText("Memasang...");
        new Thread(() -> {
            String result;
            try {
                if (DocumentsContract.isTreeUri(source)) {
                    int n = copyFolder(source, DocumentsContract.getTreeDocumentId(source), sub + "/" + safe(sourceName));
                    result = "Berhasil: " + n + " file dipasang";
                } else {
                    result = send(source, sub, sourceName, extract);
                }
            } catch (Exception e) {
                result = "Gagal: " + e.getMessage();
            }
            String text = result;
            runOnUiThread(() -> {
                status.setText(text);
                go.setEnabled(true);
            });
        }).start();
    }

    private String send(Uri file, String sub, String fileName, boolean extract) throws IOException, RemoteException {
        try (ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(file, "r")) {
            return service.install(fd, sub, fileName, extract);
        }
    }

    // shortcut: folder kosong tidak ikut disalin, tambahkan mkdir di service kalau dibutuhkan
    private int copyFolder(Uri tree, String id, String target) throws IOException, RemoteException {
        int count = 0;
        String[] columns = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE};
        try (Cursor c = getContentResolver().query(
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, id), columns, null, null, null)) {
            if (c == null) throw new IOException("Folder sumber tidak bisa dibaca");
            while (c.moveToNext()) {
                String child = safe(c.getString(1));
                if (Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                    count += copyFolder(tree, c.getString(0), target + "/" + child);
                } else {
                    String result = send(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)), target, child, false);
                    if (!result.startsWith("Berhasil")) throw new IOException(child + ": " + result);
                    count++;
                }
            }
        }
        return count;
    }

    private static String safe(String part) throws IOException {
        if (part.equals("..") || part.contains("/")) throw new IOException("Nama tidak diizinkan: " + part);
        return part;
    }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeRequestPermissionResultListener(onPermission);
        if (service != null) Shizuku.unbindUserService(args, connection, true);
        super.onDestroy();
    }
}
