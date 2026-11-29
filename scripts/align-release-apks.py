#!/usr/bin/env python3
"""Align extracted-but-stored native libraries and restore the release signature."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory


def align_apk(apk, zipalign, signer, keystore, alias):
    with TemporaryDirectory(prefix="apk-align-", dir=apk.parent) as work:
        aligned = Path(work) / apk.name
        subprocess.run([zipalign, "-P", "16", "-f", "4", apk, aligned], check=True)
        subprocess.run([
            *signer, "sign", "--ks", keystore, "--ks-key-alias", alias,
            "--ks-pass", "env:ZEROAGENT_STORE_PASSWORD",
            "--key-pass", "env:ZEROAGENT_KEY_PASSWORD",
            "--v4-signing-enabled", "false", aligned,
        ], check=True)
        subprocess.run([zipalign, "-P", "16", "-c", "4", aligned], check=True)
        subprocess.run([*signer, "verify", aligned], check=True)
        os.replace(aligned, apk)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--build-tools", type=Path, required=True)
    parser.add_argument("--keystore", type=Path, required=True)
    parser.add_argument("--alias", required=True)
    parser.add_argument("apk", type=Path, nargs="+")
    args = parser.parse_args()
    for name in ("ZEROAGENT_STORE_PASSWORD", "ZEROAGENT_KEY_PASSWORD"):
        if name not in os.environ:
            parser.error(f"Set the {name} environment variable")
    suffix = ".exe" if os.name == "nt" else ""
    zipalign = args.build_tools / f"zipalign{suffix}"
    java = Path(os.environ["JAVA_HOME"]) / "bin" / f"java{suffix}" if "JAVA_HOME" in os.environ else f"java{suffix}"
    signer = [java, "-jar", args.build_tools / "lib" / "apksigner.jar"]
    for apk in args.apk:
        align_apk(apk.resolve(strict=True), zipalign, signer, args.keystore, args.alias)


if __name__ == "__main__":
    main()
