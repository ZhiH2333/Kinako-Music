#!/usr/bin/env python3
"""Measure lyric sidecar search and cache P50/P95 on synthetic libraries."""
from __future__ import annotations

import argparse
import json
import statistics
import time
from pathlib import Path


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, int(round((p / 100) * (len(ordered) - 1)))))
    return ordered[index]


def load_catalog(root: Path) -> list[dict]:
    return json.loads((root / "catalog.json").read_text(encoding="utf-8"))


def search(catalog: list[dict], query: str) -> list[dict]:
    q = query.lower()
    hits = []
    for song in catalog:
        blob = f"{song['title']} {song['artist']} {song['album']} {song['lyricsText']}".lower()
        if q in blob:
            hits.append(song)
    return hits


def measure(root: Path, samples: int) -> dict:
    catalog = load_catalog(root)
    cache: dict[str, str] = {}
    search_times = []
    cache_times = []
    queries = [f"合成曲 {i:05d}" for i in range(min(samples, len(catalog)))]
    queries += ["沿街慢慢走", "艺人 03", "专辑 07"]
    for query in queries[:samples]:
        started = time.perf_counter()
        hits = search(catalog, query)
        search_times.append((time.perf_counter() - started) * 1000)
        if hits:
            sidecar = root / hits[0]["lyricsSidecar"]
            started = time.perf_counter()
            cache[hits[0]["id"]] = sidecar.read_text(encoding="utf-8")
            cache_times.append((time.perf_counter() - started) * 1000)
    warm_search = []
    warm_cache = []
    for query in queries[:samples]:
        started = time.perf_counter()
        hits = search(catalog, query)
        warm_search.append((time.perf_counter() - started) * 1000)
        if hits:
            started = time.perf_counter()
            _ = cache[hits[0]["id"]]
            warm_cache.append((time.perf_counter() - started) * 1000)
    def pack(values: list[float]) -> dict:
        return {
            "samples": len(values),
            "p50Ms": round(percentile(values, 50), 3),
            "p95Ms": round(percentile(values, 95), 3),
            "meanMs": round(statistics.fmean(values), 3) if values else 0.0,
        }
    return {
        "root": str(root),
        "count": len(catalog),
        "coldSearch": pack(search_times),
        "coldSidecar": pack(cache_times),
        "warmSearch": pack(warm_search),
        "warmCache": pack(warm_cache),
        "host": "jvm-or-python",
        "note": "Python host measurement of generated catalog/sidecars. Not a device timing.",
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default="build/synth-library")
    parser.add_argument("--samples", type=int, default=80)
    parser.add_argument("--out", default="docs/evidence/lyrics-bench.json")
    args = parser.parse_args()
    root = Path(args.root)
    reports = []
    for child in sorted(root.glob("n*")):
        if (child / "catalog.json").exists():
            reports.append(measure(child, args.samples))
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(reports, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(reports, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
