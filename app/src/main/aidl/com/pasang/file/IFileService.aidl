package com.pasang.file;

interface IFileService {
    String install(in ParcelFileDescriptor src, String sub, String name, boolean unzip) = 1;
    String[] folders(String sub) = 2;
    void destroy() = 16777114; // id wajib dari Shizuku
}
