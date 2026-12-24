"""Verify the complete unmodified Glasmio index and working files, offline."""
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[3]
PREFIX = 'vendor/glasmio/'
UPSTREAM = '07832192ffc83ca268d17aa97f5efbde59a4ae33'
TREE = 'c90f4179ed44a6004014800da5c9722257c84d6f'


def git(*args, data=None):
    return subprocess.check_output(['git', *args], cwd=ROOT, input=data)


def main():
    tree = git('write-tree', '--prefix=' + PREFIX).decode().strip()
    if tree != TREE:
        raise SystemExit(f'Unexpected index {tree}, expected {TREE}')
    records = git('ls-tree', '-rz', TREE).split(b'\0')[:-1]
    paths, ids = [], []
    for record in records:
        meta, name = record.split(b'\t', 1)
        paths.append(PREFIX.encode() + name)
        ids.append(meta.split()[2])
    actual = git('hash-object', '--no-filters', '--stdin-paths', data=b'\n'.join(paths)+b'\n').splitlines()
    if actual != ids:
        raise SystemExit('Glasmio byte mismatch: ' + ', '.join(p.decode() for p, a, b in zip(paths, actual, ids) if a != b))
    extra = git('ls-files', '--others', '--exclude-standard', '--', PREFIX)
    if extra:
        raise SystemExit('Unexpected untracked files: ' + extra.decode())
    print(f'{UPSTREAM} tree {tree} verified {len(paths)} unmodified files')


if __name__ == '__main__':
    main()
