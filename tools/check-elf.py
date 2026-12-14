#!/usr/bin/env python3
"""Periksa library native (ELF 64-bit little-endian) untuk Android dengan halaman memori 16 KB.

  python3 tools/check-elf.py LIB.so [--machine aarch64|x86_64] [--symbol NAMA ...]

Gagal bila: bukan ELF64 LE, mesin tidak cocok, ada segmen LOAD dengan p_align < 16384, atau
(p_offset mod p_align) != (p_vaddr mod p_align), atau simbol wajib tidak diekspor.
"""
import argparse
import struct
import sys

PAGE = 16384
MACHINES = {"aarch64": 183, "x86_64": 62}


def exported_symbols(data):
    """Nama simbol dinamis (hanya yang terdefinisi) dari .dynsym lewat tabel section."""
    shoff, = struct.unpack_from("<Q", data, 0x28)
    shentsize, shnum, shstrndx = struct.unpack_from("<HHH", data, 0x3A)
    sections = []
    for i in range(shnum):
        o = shoff + i * shentsize
        name, typ, flags, addr, off, size, link, info, align, entsize = struct.unpack_from("<IIQQQQIIQQ", data, o)
        sections.append((typ, off, size, link, entsize))
    names = set()
    for typ, off, size, link, entsize in sections:
        if typ != 11:  # SHT_DYNSYM
            continue
        stroff = sections[link][1]
        for k in range(size // entsize):
            st_name, st_info, st_other, st_shndx, st_value, st_size = struct.unpack_from("<IBBHQQ", data, off + k * entsize)
            if st_shndx == 0:
                continue
            end = data.index(b"\0", stroff + st_name)
            names.add(data[stroff + st_name:end].decode("ascii", "replace"))
    return names


def check(path, machine, symbols):
    problems = []
    with open(path, "rb") as f:
        data = f.read()
    if data[:4] != b"\x7fELF" or data[4] != 2 or data[5] != 1:
        return ["bukan ELF 64-bit little-endian"]
    e_machine, = struct.unpack_from("<H", data, 0x12)
    if machine and e_machine != MACHINES[machine]:
        problems.append("mesin %d bukan %s (%d)" % (e_machine, machine, MACHINES[machine]))
    phoff, = struct.unpack_from("<Q", data, 0x20)
    phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
    loads = 0
    for i in range(phnum):
        o = phoff + i * phentsize
        p_type, p_flags, p_offset, p_vaddr, p_paddr, p_filesz, p_memsz, p_align = struct.unpack_from("<IIQQQQQQ", data, o)
        if p_type != 1:
            continue
        loads += 1
        print("  LOAD offset=0x%x vaddr=0x%x align=0x%x" % (p_offset, p_vaddr, p_align))
        if p_align < PAGE:
            problems.append("segmen LOAD p_align=0x%x (< 0x%x)" % (p_align, PAGE))
        elif (p_offset % p_align) != (p_vaddr % p_align):
            problems.append("segmen LOAD tidak konsisten: offset 0x%x vaddr 0x%x" % (p_offset, p_vaddr))
    if loads == 0:
        problems.append("tidak ada segmen LOAD")
    if symbols:
        have = exported_symbols(data)
        for s in symbols:
            if s not in have:
                problems.append("simbol tidak diekspor: " + s)
    return problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("lib")
    ap.add_argument("--machine", choices=sorted(MACHINES))
    ap.add_argument("--symbol", action="append", default=[])
    a = ap.parse_args()
    problems = check(a.lib, a.machine, a.symbol)
    for p in problems:
        print("GAGAL: " + p)
    if problems:
        return 1
    print("LULUS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
