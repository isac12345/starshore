#!/bin/sh
# Menguji tools/check-apk.py dengan APK sintetis.
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
T="$(mktemp -d)"
fail=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; fail=1; }

python3 - "$T" <<'PY'
import sys, zipfile, os
t = sys.argv[1]

def make(name, entries):
    # entries: (nama, data, stored, pad_to_16k)
    with zipfile.ZipFile(os.path.join(t, name), "w") as z:
        for n, data, stored, pad in entries:
            zi = zipfile.ZipInfo(n)
            zi.compress_type = zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED
            if pad:
                # sisipkan extra field agar awal data selaras 16 KB
                cur = z.fp.tell()
                base = cur + 30 + len(n.encode())
                need = (-base) % 16384
                if need and need < 4:
                    need += 16384
                zi.extra = b"" if need == 0 else (b"\x00\x00" + (need - 4).to_bytes(2, "little") + b"\x00" * (need - 4))
            z.writestr(zi, data)

blob = os.urandom(5000)
make("good.apk", [("classes.dex", b"x" * 100, False, False), ("lib/arm64-v8a/libstarshore_core.so", blob, True, True)])
make("unaligned.apk", [("lib/arm64-v8a/libstarshore_core.so", blob, True, False), ("pad", b"y" * 7, True, False)])
make("compressed.apk", [("lib/arm64-v8a/libstarshore_core.so", b"a" * 5000, False, False)])
make("otherabi.apk", [("lib/arm64-v8a/libstarshore_core.so", blob, True, True), ("lib/armeabi-v7a/libstarshore_core.so", blob, True, True)])
make("missing.apk", [("classes.dex", b"x" * 100, False, False)])
make("big.apk", [("classes.dex", os.urandom(300000), True, False), ("lib/arm64-v8a/libstarshore_core.so", blob, True, True)])
PY

run() { python3 "$HERE/check-apk.py" "$@" >"$T/out.txt" 2>&1; echo $?; }
L="--lib libstarshore_core.so"
[ "$(run "$T/good.apk" $L)" = 0 ] && ok "apk benar lulus" || bad "apk benar lulus"
[ "$(run "$T/unaligned.apk" $L)" = 1 ] && grep -q "tidak selaras" "$T/out.txt" && ok "tidak selaras ditolak" || bad "tidak selaras ditolak"
[ "$(run "$T/compressed.apk" $L)" = 1 ] && grep -q "dikompresi" "$T/out.txt" && ok "dikompresi ditolak" || bad "dikompresi ditolak"
[ "$(run "$T/otherabi.apk" $L)" = 1 ] && grep -q "ABI lain" "$T/out.txt" && ok "ABI lain ditolak" || bad "ABI lain ditolak"
[ "$(run "$T/missing.apk" $L)" = 1 ] && grep -q "wajib tidak ada" "$T/out.txt" && ok "library hilang ditolak" || bad "library hilang ditolak"
[ "$(run "$T/missing.apk")" = 0 ] && ok "tanpa --lib, tidak wajib" || bad "tanpa --lib"
[ "$(run "$T/big.apk" $L --max-bytes 100000)" = 1 ] && grep -q "melebihi" "$T/out.txt" && ok "terlalu besar ditolak" || bad "terlalu besar ditolak"
[ "$(run "$T/big.apk" $L)" = 0 ] && ok "batas bawaan 2 MiB" || bad "batas bawaan 2 MiB"
rm -rf "$T"
exit $fail
