#!/usr/bin/env python3
"""Pack folded, sorted, unique word forms so the IME does not sort them at startup."""

from __future__ import annotations

import argparse
import struct
import sys
from pathlib import Path

MAGIC = b"KLFI"
VERSION = 1


def fold_token(raw: str) -> str:
    out = []
    for ch in raw:
        o = ord(ch)
        if ch in ("ё", "Ё"):
            out.append("е")
        elif "A" <= ch <= "Z":
            out.append(chr(o + 32))
        elif "\u0410" <= ch <= "\u042f":  # А-Я
            out.append(chr(o + 0x20))
        else:
            out.append(ch)
    return "".join(out)


def load_folded(path: Path) -> list[bytes]:
    text = path.read_bytes()
    forms: list[bytes] = []
    for line in text.splitlines():
        token = line.strip().decode("utf-8")
        if not token:
            continue
        forms.append(fold_token(token).encode("utf-8"))
    forms.sort()
    unique: list[bytes] = []
    prev = None
    for item in forms:
        if item != prev:
            unique.append(item)
            prev = item
    return unique


def pack(forms: list[bytes]) -> bytes:
    data = bytearray()
    offsets = [0]
    for item in forms:
        data.extend(item)
        offsets.append(len(data))
    header = MAGIC + struct.pack("<III", VERSION, len(forms), len(data))
    table = struct.pack("<" + "I" * len(offsets), *offsets)
    return header + table + bytes(data)


def build(src: Path, dst: Path) -> int:
    forms = load_folded(src)
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_bytes(pack(forms))
    return len(forms)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--assets", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    args = parser.parse_args()
    pairs = (("forms_ru.txt", "forms_ru.idx"), ("forms_en.txt", "forms_en.idx"))
    for src_name, dst_name in pairs:
        src = args.assets / src_name
        dst = args.out / dst_name
        if not src.is_file():
            print(f"missing {src}", file=sys.stderr)
            return 1
        count = build(src, dst)
        print(f"{dst_name}: {count} forms, {dst.stat().st_size} bytes")
        if src_name == "forms_ru.txt" and count < 1_200_000:
            print("Russian form index is too small", file=sys.stderr)
            return 1
        if src_name == "forms_en.txt" and count < 300_000:
            print("English form index is too small", file=sys.stderr)
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
