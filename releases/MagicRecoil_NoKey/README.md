# MagicRecoil 2.1.15 NoKey (key bypass)

## Cara download & pasang

File APK dipecah jadi beberapa part base64 di folder ini (`MagicRecoil_NoKey.b64.part00` ...).

### Di Termux

```bash
cd /sdcard/Download
# download semua part dari folder releases/MagicRecoil_NoKey di repo ini dulu

cat MagicRecoil_NoKey.b64.part* > all.b64
base64 -d all.b64 > MagicRecoil_NoKey.apk
ls -lh MagicRecoil_NoKey.apk
```

Harus sekitar **54 MB**.

1. Uninstall MagicRecoil lama dulu
2. Install `MagicRecoil_NoKey.apk`

Package: `com.zx.yxt` — signature beda dari original, wajib uninstall total.
