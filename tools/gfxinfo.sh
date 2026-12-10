#!/bin/sh
# Ukur kelancaran (jank) Starshore lewat dumpsys gfxinfo.
#
#   tools/gfxinfo.sh reset              # nolkan data, lalu pakai aplikasi 30-60 detik (gulir, ganti tab, pindai)
#   tools/gfxinfo.sh check [maks_persen] [min_frame]
#
# check lulus (exit 0) jika persen frame jank <= maks_persen (bawaan 5) dan jumlah frame >= min_frame (bawaan 100).
# Exit 1: terlalu jank. Exit 2: data kurang atau dumpsys gagal.
# DUMPSYS_CMD bisa diganti (mis. "cat sampel.txt") untuk menguji skrip ini.
PKG="${PKG:-app.starshore}"
CMD="${DUMPSYS_CMD:-dumpsys gfxinfo $PKG}"

case "${1:-}" in
  reset)
    ${DUMPSYS_RESET_CMD:-dumpsys gfxinfo $PKG reset} >/dev/null 2>&1 || { echo "dumpsys gagal (butuh izin shell/adb)"; exit 2; }
    echo "data gfxinfo dinolkan; pakai aplikasi lalu jalankan: $0 check"
    ;;
  check)
    MAX="${2:-5}"
    MINF="${3:-100}"
    OUT="$($CMD 2>/dev/null)" || { echo "dumpsys gagal (butuh izin shell/adb)"; exit 2; }
    TOTAL="$(printf '%s\n' "$OUT" | awk '/Total frames rendered:/ {print $4; exit}')"
    LINE="$(printf '%s\n' "$OUT" | awk '/^Janky frames:/ {print; exit}')"
    JANK="$(printf '%s\n' "$LINE" | awk '{print $3}')"
    PCT="$(printf '%s\n' "$LINE" | sed -n 's/.*(\([0-9.]*\)%).*/\1/p')"
    P90="$(printf '%s\n' "$OUT" | awk '/90th percentile:/ {print $3; exit}')"
    P99="$(printf '%s\n' "$OUT" | awk '/99th percentile:/ {print $3; exit}')"
    if [ -z "$TOTAL" ] || [ -z "$PCT" ]; then
      echo "tidak menemukan data frame untuk $PKG"
      exit 2
    fi
    echo "frame: $TOTAL, jank: $JANK ($PCT%), p90: ${P90:-?}, p99: ${P99:-?}, batas jank: $MAX%"
    if [ "$TOTAL" -lt "$MINF" ]; then
      echo "GAGAL: data terlalu sedikit (< $MINF frame); pakai aplikasi lebih lama"
      exit 2
    fi
    if awk -v p="$PCT" -v m="$MAX" 'BEGIN { exit !(p+0 <= m+0) }'; then
      echo "LULUS"
    else
      echo "GAGAL: jank di atas $MAX%"
      exit 1
    fi
    ;;
  *)
    echo "pakai: $0 reset | check [maks_persen] [min_frame]"
    exit 2
    ;;
esac
