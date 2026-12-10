#!/bin/sh
# Tes skrip gfxinfo.sh dengan keluaran dumpsys palsu.
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
T="$(mktemp -d)"
fail=0
ok() { echo "ok   $1"; }
bad() { echo "FAIL $1"; fail=1; }

mk() { # frame jank pct
  cat > "$T/s.txt" <<EOT
Applications Graphics Acceleration Info:
Uptime: 1 Realtime: 1

** Graphics info for pid 1234 [app.starshore] **

Stats since: 1000ns
Total frames rendered: $1
Janky frames: $2 ($3%)
Janky frames (legacy): 9 (9.99%)
50th percentile: 6ms
90th percentile: 11ms
95th percentile: 14ms
99th percentile: 30ms
EOT
}
run() { DUMPSYS_CMD="cat $T/s.txt" sh "$HERE/gfxinfo.sh" check "$@" >"$T/out.txt" 2>&1; echo $?; }

mk 1000 30 3.00; [ "$(run)" = 0 ] && ok "3% lulus" || bad "3% lulus"
grep -q "p90: 11ms" "$T/out.txt" && ok "baca p90" || bad "baca p90"
mk 1000 50 5.00; [ "$(run)" = 0 ] && ok "tepat 5% lulus" || bad "tepat 5% lulus"
mk 1000 51 5.10; [ "$(run)" = 1 ] && ok "5.1% gagal" || bad "5.1% gagal"
mk 50 0 0.00;    [ "$(run)" = 2 ] && ok "data sedikit" || bad "data sedikit"
mk 1000 100 10.00; [ "$(run 12)" = 0 ] && ok "batas kustom" || bad "batas kustom"
mk 40 1 2.50;    [ "$(run 5 10)" = 0 ] && ok "min frame kustom" || bad "min frame kustom"
echo "kosong" > "$T/s.txt"; [ "$(run)" = 2 ] && ok "tanpa data" || bad "tanpa data"
DUMPSYS_CMD="false" sh "$HERE/gfxinfo.sh" check >/dev/null 2>&1; [ $? = 2 ] && ok "dumpsys gagal" || bad "dumpsys gagal"
sh "$HERE/gfxinfo.sh" >/dev/null 2>&1; [ $? = 2 ] && ok "tanpa argumen" || bad "tanpa argumen"
rm -rf "$T"
exit $fail
