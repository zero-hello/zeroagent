"""Prepare the release archive before zipalign and signing. Leave vendored JNI inputs intact."""
import argparse
import re
import struct
import subprocess
import tempfile
import zipfile
from pathlib import Path


def load_regions(data):
    if data[:6] != b'\x7fELF\x02\x01':
        raise ValueError('Expected little-endian ELF64')
    base = struct.unpack_from('<Q', data, 32)[0]
    stride, count = struct.unpack_from('<HH', data, 54)
    result = []
    for i in range(count):
        item = struct.unpack_from('<IIQQQQQQ', data, base + stride * i)
        if item[0] == 1:
            offset, size = item[2], item[5]
            # llvm-strip updates only the section-table fields of the ELF header.
            section_metadata = (range(40, 48), range(58, 64))
            chunk = bytearray(data[offset:offset + size])
            if offset == 0:
                for indexes in section_metadata:
                    for index in indexes:
                        chunk[index] = 0
            result.append((item, chunk))
    if not result:
        raise ValueError('Missing ELF load segments')
    return result


def prepare(source, dest, strip):
    with tempfile.TemporaryDirectory(dir=dest.parent) as temp, zipfile.ZipFile(source) as src, zipfile.ZipFile(dest, 'x') as dst:
        processed = 0
        for entry in src.infolist():
            if re.fullmatch(r'META-INF/[^/]+\.(?:SF|RSA|EC|DSA|MF)', entry.filename, re.I):
                continue
            payload = src.read(entry)
            if re.fullmatch(r'lib/(arm64-v8a|x86_64)/libsimple\.so', entry.filename):
                path = Path(temp) / 'libsimple.so'
                path.write_bytes(payload)
                subprocess.run([strip, '--strip-debug', str(path)], check=True)
                cleaned = path.read_bytes()
                if load_regions(cleaned) != load_regions(payload):
                    raise ValueError('Native load segments changed')
                payload = cleaned
                processed += 1
            # Discard old alignment padding. The release pipeline aligns the rebuilt ZIP.
            entry.extra = b''
            dst.writestr(entry, payload)
        if not processed:
            raise ValueError('No libsimple.so found in input archive')


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('source', type=Path)
    cli.add_argument('unsigned_output', type=Path)
    cli.add_argument('--llvm-strip', required=True)
    args = cli.parse_args()
    prepare(args.source, args.unsigned_output, args.llvm_strip)
