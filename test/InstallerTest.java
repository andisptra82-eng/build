package com.pasang.file;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import java.util.zip.*;

public class InstallerTest {
    static InputStream text(String s) { return new ByteArrayInputStream(s.getBytes()); }
    static InputStream zip(String entry) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(b)) { z.putNextEntry(new ZipEntry(entry)); z.write('z'); }
        return new ByteArrayInputStream(b.toByteArray());
    }
    static String read(File f) throws IOException { return new String(Files.readAllBytes(f.toPath())); }
    static void rejects(InputStream in, File root, String sub, String name, boolean unzip) {
        try { Installer.install(in, root, sub, name, unzip); } catch (IOException ok) { return; }
        throw new AssertionError("harus ditolak: " + sub + " " + name);
    }

    public static void main(String[] a) throws IOException {
        File root = Files.createTempDirectory("t").toFile();
        File f = new File(root, "app/files/a.txt");
        Installer.install(text("asli"), root, "app/files", "a.txt", false);
        Installer.install(text("baru"), root, "app/files", "a.txt", false);
        Installer.install(text("baru2"), root, "app/files", "a.txt", false);
        assert read(f).equals("baru2");
        assert read(new File(f.getPath() + ".bak")).equals("asli");
        assert Installer.install(zip("x/y.txt"), root, "app", "m.zip", true) == 1;
        assert read(new File(root, "app/x/y.txt")).equals("z");
        rejects(zip("../../jahat"), root, "app", "m.zip", true);
        rejects(text("x"), root, "..", "a", false);
        rejects(text("x"), root, "app", "../../a", false);
        rejects(text("bukan zip"), root, "app", "m.zip", true);
        assert Arrays.equals(Installer.folders(root, ""), new String[]{"app"});
        assert Arrays.equals(Installer.folders(root, "app"), new String[]{"files", "x"});
        try { Installer.folders(root, ".."); throw new AssertionError("harus ditolak"); } catch (IOException ok) {}
        System.out.println("SEMUA TES LULUS");
    }
}
