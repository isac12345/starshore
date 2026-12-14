#!/usr/bin/env python3
"""Periksa APK sebelum dianggap lolos.

  python3 tools/check-apk.py APK [--max-bytes 2097152] [--lib libstarshore_core.so]

Memeriksa:
  1. ukuran APK tidak melebihi batas;
  2. library native yang diwajibkan ada di lib/arm64-v8a/;
  3. library native disimpan tanpa kompresi dan awal datanya selaras 16 KB (syarat Android 15 dengan halaman 16 KB);
  4. tidak ada library untuk ABI lain (APK ini sengaja hanya arm64-v8a).
Exit 0 = lolos, 1 = gagal.
"""
import argparse
import os
import struct
import sys
import zipfile

PAGE = 16384


def data_offset(path, info):
    """Posisi awal data entri di dalam berkas zip (setelah header lokal)."""
    with open(path, "rb") as f:
        f.seek(info.header_offset)
        h = f.read(30)
    if h[:4] != b"PK\x03\x04":
        raise ValueError("header lokal rusak: " + info.filename)
    name_len, extra_len = struct.unpack("<HH", h[26:30])
    return info.header_offset + 30 + name_len + extra_len


def check(path, max_bytes, required_libs):
    problems = []
    size = os.path.getsize(path)
    print("ukuran APK: %d byte (%.2f MiB), batas %d byte" % (size, size / 1048576.0, max_bytes))
    if size > max_bytes:
        problems.append("APK %d byte melebihi batas %d byte" % (size, max_bytes))
    with zipfile.ZipFile(path) as z:
        libs = [i for i in z.infolist() if i.filename.startswith("lib/") and i.filename.endswith(".so")]
        for i in libs:
            abi = i.filename.split("/")[1]
            off = data_offset(path, i)
            print("  %s  %d byte, %s, awal data %d (mod 16384 = %d)" % (
                i.filename, i.file_size, "tanpa kompresi" if i.compress_type == 0 else "dikompresi", off, off % PAGE))
            if abi != "arm64-v8a":
                problems.append("library untuk ABI lain: " + i.filename)
            if i.compress_type != 0:
                problems.append("library dikompresi (harus tanpa kompresi): " + i.filename)
            elif off % PAGE != 0:
                problems.append("library tidak selaras 16 KB: " + i.filename)
        have = {i.filename for i in libs}
        for lib in required_libs:
            if "lib/arm64-v8a/" + lib not in have:
                problems.append("library wajib tidak ada: lib/arm64-v8a/" + lib)
    return problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("apk")
    ap.add_argument("--max-bytes", type=int, default=2 * 1024 * 1024)
    ap.add_argument("--lib", action="append", default=[], help="nama library wajib (boleh berulang)")
    a = ap.parse_args()
    problems = check(a.apk, a.max_bytes, a.lib)
    for p in problems:
        print("GAGAL: " + p)
    if problems:
        return 1
    print("LULUS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
