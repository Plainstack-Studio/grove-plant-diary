#!/usr/bin/env python3
"""Import pest reference pictures and credits into Grove - Plant Diary.

Usage:
    python3 scripts/import_pest_images.py <source-dir> [--check]

<source-dir> must contain one <pest-id>.webp per pest in
app/src/main/assets/pest_guides.json, plus a CREDITS.json array of
{id, title, author, source_url, license, license_url, modified}.

The script checks that every pest id has an image and a credit entry, that no
image or credit refers to an unknown pest, that required credit fields are
filled, and that each image is a WebP file of at most 60 KB. If every check
passes, it copies the images to app/src/main/assets/pests/<id>.webp, writes
app/src/main/assets/pests/credits.json, and regenerates the root CREDITS.md.
With --check it only validates and writes nothing.
"""
import json
import shutil
import sys
from pathlib import Path

MAX_BYTES = 60 * 1024
ROOT = Path(__file__).resolve().parent.parent
GUIDES = ROOT / "app/src/main/assets/pest_guides.json"
DEST = ROOT / "app/src/main/assets/pests"
CREDITS_MD = ROOT / "CREDITS.md"


def is_webp(path: Path) -> bool:
    head = path.read_bytes()[:12]
    return len(head) == 12 and head[:4] == b"RIFF" and head[8:12] == b"WEBP"


def is_modified(value) -> bool:
    """CREDITS.json stores modified as a boolean; also accept a non-empty description."""
    if isinstance(value, bool):
        return value
    if value is None:
        return False
    text = str(value).strip().lower()
    return text not in ("", "false", "no", "none")


def md_escape(text: str) -> str:
    return str(text).replace("|", "\\|").replace("\n", " ").strip()


def main(argv):
    args = [a for a in argv if a != "--check"]
    check_only = "--check" in argv
    if len(args) != 1:
        print(__doc__)
        return 2
    src = Path(args[0])
    if not src.is_dir():
        print(f"Source directory not found: {src}")
        return 2

    guides = json.loads(GUIDES.read_text(encoding="utf-8"))
    pest_ids = [g["id"] for g in guides]
    names = {g["id"]: g.get("name", g["id"]) for g in guides}
    problems = []

    credits_file = src / "CREDITS.json"
    credits = []
    if not credits_file.is_file():
        problems.append(f"Missing {credits_file.name} in {src}")
    else:
        try:
            credits = json.loads(credits_file.read_text(encoding="utf-8"))
        except json.JSONDecodeError as e:
            problems.append(f"CREDITS.json is not valid JSON: {e}")
        if not isinstance(credits, list):
            problems.append("CREDITS.json must be a JSON array")
            credits = []

    images = {p.stem: p for p in sorted(src.glob("*.webp"))}
    for pid in pest_ids:
        if pid not in images:
            problems.append(f"Missing image for '{pid}' (expected {pid}.webp)")
    for pid, path in images.items():
        if pid not in pest_ids:
            problems.append(f"Image '{path.name}' does not match any pest id")
        size = path.stat().st_size
        if size > MAX_BYTES:
            problems.append(f"Image '{path.name}' is {size} bytes, over the {MAX_BYTES} byte limit")
        if size == 0 or not is_webp(path):
            problems.append(f"Image '{path.name}' is not a valid WebP file")

    by_id = {}
    for entry in credits:
        if not isinstance(entry, dict):
            problems.append("CREDITS.json contains an entry that is not an object")
            continue
        cid = str(entry.get("id") or "").strip()
        if not cid:
            problems.append("CREDITS.json contains an entry without an id")
            continue
        if cid in by_id:
            problems.append(f"Duplicate credit entry for '{cid}'")
        by_id[cid] = entry
        if cid not in pest_ids:
            problems.append(f"Credit entry '{cid}' does not match any pest id")
        for field in ("author", "license", "source_url"):
            if not str(entry.get(field) or "").strip():
                problems.append(f"Credit entry '{cid}' has no {field}")
        for field in ("source_url", "license_url"):
            url = str(entry.get(field) or "").strip()
            if url and not url.startswith(("https://", "http://")):
                problems.append(f"Credit entry '{cid}' has a {field} that is not http(s): {url}")
    for pid in pest_ids:
        if pid not in by_id:
            problems.append(f"Missing credit entry for '{pid}'")

    if problems:
        print("Pest image import failed:")
        for p in problems:
            print(f"  - {p}")
        return 1

    total = sum(p.stat().st_size for p in images.values())
    if check_only:
        print(f"OK: {len(pest_ids)} images and credits validated ({total} bytes total). Nothing written.")
        return 0

    DEST.mkdir(parents=True, exist_ok=True)
    for old in DEST.glob("*.webp"):
        old.unlink()
    for pid in pest_ids:
        shutil.copyfile(images[pid], DEST / f"{pid}.webp")

    ordered = []
    for pid in pest_ids:
        e = by_id[pid]
        ordered.append({
            "id": pid,
            "title": str(e.get("title") or "").strip(),
            "author": str(e.get("author") or "").strip(),
            "source_url": str(e.get("source_url") or "").strip(),
            "license": str(e.get("license") or "").strip(),
            "license_url": str(e.get("license_url") or "").strip(),
            "modified": is_modified(e.get("modified")),
        })
    (DEST / "credits.json").write_text(json.dumps(ordered, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    lines = [
        "# Image credits",
        "",
        "Reference pictures in the Grove - Plant Diary Pest Guide, with their sources and licenses.",
        "",
        "| Pest | Picture | Author | License | Changes |",
        "| --- | --- | --- | --- | --- |",
    ]
    for c in ordered:
        title = md_escape(c["title"]) or f"{c['id']}.webp"
        picture = f"[{title}]({c['source_url']})" if c["source_url"] else title
        license_text = md_escape(c["license"])
        if c["license_url"]:
            license_text = f"[{license_text}]({c['license_url']})"
        lines.append(
            f"| {md_escape(names[c['id']])} | {picture} | {md_escape(c['author'])} | "
            f"{license_text} | {'Resized/cropped' if c['modified'] else 'None'} |"
        )
    lines.append("")
    CREDITS_MD.write_text("\n".join(lines), encoding="utf-8")

    print(f"Imported {len(pest_ids)} pest images ({total} bytes total) and wrote credits.json and CREDITS.md.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
