#!/usr/bin/env python3
"""Generate synthetic Kinako libraries for search/cache measurements.

Creates metadata + sidecar LRC only. Does not write long audio files.
"""
from __future__ import annotations

import argparse
import json
import time
from pathlib import Path


def lyric_for(index: int) -> str:
    lines = []
    for i in range(12):
        stamp = i * 4
        lines.append(f"[{stamp // 60:02d}:{stamp % 60:02d}.00]合成歌词 {index:05d} 第 {i + 1} 行 沿街慢慢走")
    return "\n".join(lines) + "\n"


def build(count: int, root: Path) -> dict:
    root.mkdir(parents=True, exist_ok=True)
    songs = []
    started = time.perf_counter()
    for i in range(count):
        song_id = f"synth-{count}-{i:05d}"
        title = f"合成曲 {i:05d}"
        artist = f"艺人 {i % 97:02d}"
        album = f"专辑 {i % 41:02d}"
        lrc_name = f"{song_id}.lrc"
        (root / lrc_name).write_text(lyric_for(i), encoding="utf-8")
        songs.append(
            {
                "id": song_id,
                "title": title,
                "artist": artist,
                "album": album,
                "durationSeconds": 48,
                "lyricsSidecar": lrc_name,
                "lyricsText": lyric_for(i),
            }
        )
    catalog = root / "catalog.json"
    catalog.write_text(json.dumps(songs, ensure_ascii=False), encoding="utf-8")
    elapsed_ms = (time.perf_counter() - started) * 1000
    return {"count": count, "root": str(root), "catalog": str(catalog), "elapsedMs": round(elapsed_ms, 2)}


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default="build/synth-library")
    parser.add_argument("--sizes", default="100,1000,10000")
    args = parser.parse_args()
    out = Path(args.out)
    reports = [build(int(size), out / f"n{size}") for size in args.sizes.split(",")]
    report_path = out / "generate-report.json"
    report_path.write_text(json.dumps(reports, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(reports, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
