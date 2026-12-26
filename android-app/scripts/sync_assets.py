#!/usr/bin/env python3
"""Sync offline JSON datasets and convert exam PNG screenshots to lossless WebP."""

from pathlib import Path
import shutil
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parents[2]
SRC_DATA = REPO_ROOT / "data"
SRC_MEDIA = SRC_DATA / "media"

APP_ASSETS = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "assets"
DST_DATA = APP_ASSETS / "data"
DST_MEDIA = APP_ASSETS / "media"

JSON_FILES = [
    "arena-levels.json",
    "curriculum.json",
    "question-bank.json",
    "papers.json",
    "labs.json",
]


def main() -> None:
    DST_DATA.mkdir(parents=True, exist_ok=True)
    DST_MEDIA.mkdir(parents=True, exist_ok=True)

    total_json_bytes = 0
    for name in JSON_FILES:
        src = SRC_DATA / name
        dst = DST_DATA / name
        if not src.exists():
            raise FileNotFoundError(f"Missing dataset: {src}")
        shutil.copy2(src, dst)
        total_json_bytes += dst.stat().st_size

    png_files = sorted(SRC_MEDIA.glob("*.png"))
    if not png_files:
        raise RuntimeError(f"No PNG files found in {SRC_MEDIA}")

    orig_bytes = 0
    webp_bytes = 0
    for src in png_files:
        orig_bytes += src.stat().st_size
        dst = DST_MEDIA / f"{src.stem}.webp"
        with Image.open(src) as img:
            if img.mode not in ("RGB", "RGBA"):
                img = img.convert("RGBA" if "A" in img.getbands() else "RGB")
            img.save(dst, format="WEBP", lossless=True, method=4)
        webp_bytes += dst.stat().st_size

    print(
        f"Synced {len(JSON_FILES)} JSON files ({total_json_bytes / 1024:.1f} KB) "
        f"and converted {len(png_files)} PNGs -> lossless WebP "
        f"({orig_bytes / 1024 / 1024:.2f} MB -> {webp_bytes / 1024 / 1024:.2f} MB, "
        f"{webp_bytes / orig_bytes * 100:.1f}%)."
    )


if __name__ == "__main__":
    main()
