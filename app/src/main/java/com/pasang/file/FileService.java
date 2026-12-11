package com.pasang.file;

import android.os.ParcelFileDescriptor;
import java.io.*;

// Berjalan di proses Shizuku (izin shell), sehingga bisa menulis ke Android/data
public class FileService extends IFileService.Stub {
    private static final File ROOT = new File("/storage/emulated/0/Android/data");

    @Override
    public String[] folders(String sub) {
        try {
            return Installer.folders(ROOT, sub);
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public String install(ParcelFileDescriptor src, String sub, String name, boolean unzip) {
        try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(src)) {
            int n = Installer.install(in, ROOT, sub, name, unzip);
            return "Berhasil: " + n + " file dipasang";
        } catch (Exception e) {
            return "Gagal: " + e.getMessage();
        }
    }

    @Override
    public void destroy() {
        System.exit(0);
    }
}
