#!/usr/bin/env python3
"""Check PT_LOAD and direct APK mapping alignment without extracting native libraries."""
import argparse
import json
from pathlib import Path
import struct
import sys
from zipfile import ZIP_STORED, ZipFile

PAGE_SIZE = 16_384
ABI_MACHINE = {"arm64-v8a": 183, "x86_64": 62}


def load_segments(data, machine):
    if data[:6] != b"\x7fELF\x02\x01" or len(data) < 64:
        raise ValueError("expected a little-endian ELF64 file")
    if struct.unpack_from("<H", data, 18)[0] != machine:
        raise ValueError("ELF machine disagrees with APK ABI")
    header_offset = struct.unpack_from("<Q", data, 32)[0]
    entry_size, count = struct.unpack_from("<HH", data, 54)
    if entry_size < 56 or header_offset + count * entry_size > len(data):
        raise ValueError("invalid program header table")
    segments = []
    for index in range(count):
        kind, _, offset, address, _, _, _, alignment = struct.unpack_from(
            "<IIQQQQQQ", data, header_offset + index * entry_size
        )
        if kind == 1:
            segments.append({
                "offset": offset, "virtualAddress": address, "alignment": alignment,
                "aligned": alignment >= PAGE_SIZE and alignment & (alignment - 1) == 0
                and (offset - address) % PAGE_SIZE == 0,
            })
    if not segments:
        raise ValueError("no PT_LOAD segments")
    return segments


def scan(apk):
    libraries = []
    with ZipFile(apk) as archive, apk.open("rb") as raw:
        for entry in archive.infolist():
            parts = entry.filename.split("/")
            if len(parts) != 3 or parts[0] != "lib" or not parts[2].endswith(".so"):
                continue
            abi = parts[1]
            if abi not in ABI_MACHINE:
                continue
            raw.seek(entry.header_offset)
            local_header = raw.read(30)
            if local_header[:4] != b"PK\x03\x04":
                raise ValueError(f"invalid ZIP local header for {entry.filename}")
            name_size, extra_size = struct.unpack_from("<HH", local_header, 26)
            offset = entry.header_offset + 30 + name_size + extra_size
            stored = entry.compress_type == ZIP_STORED
            record = {"path": entry.filename, "stored": stored, "zipDataOffset": offset,
                      "zipAligned": stored and offset % PAGE_SIZE == 0}
            try:
                segments = load_segments(archive.read(entry), ABI_MACHINE[abi])
                record.update(loadSegments=segments, elfAligned=all(s["aligned"] for s in segments))
            except ValueError as error:
                record.update(elfAligned=False, error=str(error))
            libraries.append(record)
    return {"apk": apk.name, "libraries": libraries,
            "passed": bool(libraries) and all(r["elfAligned"] and r["zipAligned"] for r in libraries)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path, nargs="+")
    parser.add_argument("--json", type=Path, help="write a detailed report")
    args = parser.parse_args()
    results = [scan(apk) for apk in args.apk]
    if args.json:
        args.json.write_text(json.dumps(results, indent=2) + "\n", encoding="utf-8")
    for result in results:
        records = result["libraries"]
        print(f"{result['apk']}: {len(records)} libraries, "
              f"{sum(not r['elfAligned'] for r in records)} ELF failures, "
              f"{sum(not r['zipAligned'] for r in records)} ZIP mapping failures")
        for record in records:
            if not record["elfAligned"]:
                print(f"  ELF {record['path']}: " + str(record.get("error") or
                      [hex(s["alignment"]) for s in record["loadSegments"]]))
    return 0 if all(result["passed"] for result in results) else 1


if __name__ == "__main__":
    sys.exit(main())
