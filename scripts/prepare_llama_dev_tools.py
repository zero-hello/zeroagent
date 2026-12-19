#!/usr/bin/env python3
"""Prepare an isolated copy of llama.cpp Web UI and QDC test dependencies.

Run `python scripts/prepare_llama_dev_tools.py` with the submodule initialized,
Python 3.9+, pip 22.2+ and npm 11. An optional --temp-dir selects the parent
of the new directory. Use only the reported copy for development. This does
not install packages, launch servers, submit QDC jobs or change the gitlink.
"""

import argparse
import io
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LLAMA = Path("llama-cpp/native/llama.cpp")
PIN = "596a5795bdd6da317ea103fc06c0a71c296e3669"
UI = "tools/ui"
QDC = "scripts/snapdragon/qdc"
CERTIFI = "2026.10.18"
# Keep the peer families in sync. Storybook 10.6.11 includes the 10.6.2 fix.
PINS = {
    "vite": "7.3.8",
    **dict.fromkeys(("vitest", "@vitest/browser", "@vitest/browser-playwright",
                     "@vitest/coverage-v8"), "4.1.10"),
    **dict.fromkeys(("storybook", "eslint-plugin-storybook", "@storybook/sveltekit",
                     "@storybook/addon-a11y", "@storybook/addon-docs",
                     "@storybook/addon-vitest"), "10.6.11"),
}
OVERRIDES = {"proxy-addr": "2.0.8"}


def export_sources(output):
    link = subprocess.check_output(
        ["git", "ls-tree", "HEAD", "--", LLAMA.as_posix()], cwd=ROOT, text=True
    )
    if not link.startswith(f"160000 commit {PIN}\t"):
        raise ValueError("The llama.cpp gitlink changed. Review the development pins first.")
    archive = subprocess.check_output(
        ["git", "archive", "--format=zip", PIN, "--", UI, QDC], cwd=ROOT / LLAMA
    )
    with zipfile.ZipFile(io.BytesIO(archive)) as files:
        files.extractall(output)


def verify_lock(packages):
    # Examine every location, including nested node_modules and npm aliases.
    expected = {**PINS, **OVERRIDES}
    found = set()
    for location, info in packages.items():
        name = info.get("name", location.rsplit("node_modules/", 1)[-1])
        if name in expected:
            if info.get("version") != expected[name] or not info.get("integrity"):
                raise ValueError(f"Unverified dependency {location} ({name})")
            found.add(name)
    if expected.keys() - found:
        raise ValueError(f"Missing dependencies {sorted(expected.keys() - found)}")


def prepare_ui(ui):
    npm = shutil.which("npm.cmd" if os.name == "nt" else "npm")
    if not npm:
        raise RuntimeError("npm is required")
    manifest = ui / "package.json"
    package = json.loads(manifest.read_text(encoding="utf-8"))
    package["devDependencies"].update(PINS)
    package["overrides"].update(OVERRIDES)
    manifest.write_text(json.dumps(package, indent=2) + "\n", encoding="utf-8")

    # npm otherwise retains old, mutually incompatible Vitest and Storybook peers.
    lockfile = ui / "package-lock.json"
    lock = json.loads(lockfile.read_text(encoding="utf-8"))
    affected = re.compile(r"(^|/)node_modules/(@vitest/|@storybook/|"
                          r"(vitest|storybook|eslint-plugin-storybook|vite|proxy-addr)(/|$))")
    lock["packages"] = {k: v for k, v in lock["packages"].items() if not affected.search(k)}
    lockfile.write_text(json.dumps(lock, indent=2) + "\n", encoding="utf-8")
    options = ["--package-lock-only", "--ignore-scripts", "--no-audit", "--no-fund",
               "--registry=https://registry.npmjs.org/"]
    subprocess.run([npm, "install", *options], cwd=ui, check=True)
    packages = json.loads(lockfile.read_text(encoding="utf-8"))["packages"]
    verify_lock(packages)
    subprocess.run([npm, "ci", "--dry-run", "--offline", *options], cwd=ui, check=True)
    print(f"npm verified {len(packages) - 1} package records including nested dependencies")


def prepare_qdc(qdc):
    requirements = qdc / "requirements.txt"
    content, count = re.subn(r"(?im)^certifi==[0-9.]+$", f"certifi=={CERTIFI}",
                             requirements.read_text(encoding="utf-8"))
    if count != 1:
        raise ValueError("Expected exactly one pinned certifi requirement in QDC")
    requirements.write_text(content, encoding="utf-8")
    report = qdc / "pip-report.json"
    subprocess.run([
        sys.executable, "-m", "pip", "--isolated", "--disable-pip-version-check", "install",
        "--ignore-installed", "--dry-run", "--only-binary=:all:", "--no-input", "--quiet",
        "--index-url", "https://pypi.org/simple", "--report", report.name, "-r", requirements.name,
    ], cwd=qdc, check=True)
    packages = json.loads(report.read_text(encoding="utf-8"))["install"]
    versions = [p["metadata"]["version"] for p in packages
                if p["metadata"]["name"].lower() == "certifi"]
    if versions != [CERTIFI]:
        raise ValueError(f"QDC requires certifi {CERTIFI}, resolver returned {versions}")
    print(f"pip verified {len(packages)} packages including certifi {CERTIFI}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--temp-dir", type=Path, default=Path(tempfile.gettempdir()))
    parent = parser.parse_args().temp_dir.resolve(strict=True)
    if parent.is_relative_to(ROOT):
        parser.error("Choose a temporary directory outside the repository")
    # Publish the freshly generated directory only after both resolvers succeed.
    with tempfile.TemporaryDirectory(prefix="za-prepare-", dir=parent) as scratch:
        staging = Path(scratch) / "staging"
        export_sources(staging)
        prepare_ui(staging / UI)
        prepare_qdc(staging / QDC)
        output = Path(tempfile.mkdtemp(prefix="za-llama-", dir=parent)) / "llama.cpp"
        staging.rename(output)
    print(f"Verified development copy at {output}")


if __name__ == "__main__":
    main()
