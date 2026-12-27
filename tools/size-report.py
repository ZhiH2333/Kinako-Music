#!/usr/bin/env python3
"""Reproducible APK/AAB size report. Does not classify resources.arsc as language."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import subprocess
import sys
import zipfile
from collections import defaultdict
from datetime import datetime, timezone
from pathlib import Path


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def zip_entries(path: Path) -> list[dict]:
    rows = []
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            rows.append(
                {
                    "name": info.filename,
                    "compress_size": info.compress_size,
                    "file_size": info.file_size,
                    "compress_type": info.compress_type,
                }
            )
    rows.sort(key=lambda row: row["compress_size"], reverse=True)
    return rows


def classify(name: str) -> str:
    lower = name.lower()
    if lower.startswith("lib/") and lower.endswith(".so"):
        return "native_lib"
    if lower.endswith(".dex"):
        return "dex"
    if lower == "resources.arsc":
        return "resources.arsc"
    if lower.startswith("res/font"):
        return "res_font"
    if lower.startswith("assets/"):
        return "assets"
    if lower.startswith("res/"):
        return "res_other"
    if lower.startswith("meta-inf/"):
        return "meta_inf"
    return "other"


def summarize(entries: list[dict]) -> dict:
    buckets: dict[str, dict[str, int]] = defaultdict(lambda: {"compress": 0, "raw": 0, "count": 0})
    abi: dict[str, int] = defaultdict(int)
    for row in entries:
        kind = classify(row["name"])
        buckets[kind]["compress"] += row["compress_size"]
        buckets[kind]["raw"] += row["file_size"]
        buckets[kind]["count"] += 1
        if kind == "native_lib":
            parts = row["name"].split("/")
            if len(parts) >= 2:
                abi[parts[1]] += row["compress_size"]
    return {"buckets": buckets, "abi_compress": dict(abi)}


def run_apkanalyzer(apk: Path) -> str | None:
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    candidates = []
    if sdk:
        candidates.extend(
            [
                Path(sdk) / "cmdline-tools/latest/bin/apkanalyzer",
                Path(sdk) / "cmdline-tools/latest-2/bin/apkanalyzer",
            ]
        )
    for tool in candidates:
        if tool.exists():
            try:
                return subprocess.check_output(
                    [str(tool), "apk", "summary", str(apk)],
                    text=True,
                    stderr=subprocess.STDOUT,
                )
            except subprocess.CalledProcessError as error:
                return error.output
    return None


def report_archive(path: Path) -> dict:
    entries = zip_entries(path)
    payload = {
        "path": str(path),
        "exists": path.exists(),
        "bytes": path.stat().st_size if path.exists() else None,
        "sha256": sha256(path) if path.exists() else None,
        "entry_count": len(entries),
        "top20": entries[:20],
        "summary": summarize(entries),
        "apkanalyzer": run_apkanalyzer(path) if path.suffix == ".apk" else None,
    }
    return payload


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", action="append", default=[])
    parser.add_argument("--aab", action="append", default=[])
    parser.add_argument("--variant", default="debug")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    archives = [Path(item) for item in args.apk + args.aab]
    result = {
        "generated_at_utc": datetime.now(timezone.utc).isoformat(),
        "variant": args.variant,
        "java": subprocess.check_output(["java", "-version"], stderr=subprocess.STDOUT, text=True).splitlines()[0],
        "archives": [report_archive(path) for path in archives],
        "notes": [
            "resources.arsc is the compiled resource table, not a language pack.",
            "Universal APK size is not the same as a single-device download.",
            "Unknown measurements stay unknown.",
        ],
    }
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(out)
    for archive in result["archives"]:
        print(f"{archive['path']}: {archive['bytes']} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
