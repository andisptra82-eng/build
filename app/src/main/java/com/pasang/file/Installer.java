package com.pasang.file;

import java.io.*;
import java.util.Arrays;
import java.util.zip.*;

final class Installer {
    static int install(InputStream in, File root, String sub, String name, boolean unzip) throws IOException {
        File dir = child(root, sub);
        if (!unzip) {
            write(in, child(dir, name));
            return 1;
        }
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                if (e.isDirectory()) continue;
                write(zip, child(dir, e.getName()));
                count++;
            }
        }
        if (count == 0) throw new IOException("ZIP kosong atau bukan ZIP");
        return count;
    }

    static String[] folders(File root, String sub) throws IOException {
        File[] found = (sub.isEmpty() ? root : child(root, sub)).listFiles(File::isDirectory);
        if (found == null) throw new IOException("Folder tidak bisa dibuka: " + sub);
        String[] names = new String[found.length];
        for (int i = 0; i < found.length; i++) names[i] = found[i].getName();
        Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    // Tolak "../" agar tidak ada file yang keluar dari folder tujuan
    private static File child(File parent, String path) throws IOException {
        File f = new File(parent, path).getCanonicalFile();
        if (!f.getPath().startsWith(parent.getCanonicalPath() + File.separator))
            throw new IOException("Path tidak diizinkan: " + path);
        return f;
    }

    // Tulis ke file sementara dulu; file asli disimpan sekali sebagai .bak
    private static void write(InputStream in, File target) throws IOException {
        File dir = target.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Gagal membuat folder: " + dir);
        File tmp = new File(target.getPath() + ".tmp");
        try {
            try (OutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) != -1; ) out.write(buf, 0, n);
            }
            File bak = new File(target.getPath() + ".bak");
            if (target.exists() && !bak.exists() && !target.renameTo(bak))
                throw new IOException("Gagal backup: " + target);
            if (!tmp.renameTo(target)) throw new IOException("Gagal menyimpan: " + target);
        } finally {
            tmp.delete();
        }
    }
}
