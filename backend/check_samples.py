"""Run the five live FOSTA checks on narrative sections packaged with Book Quest."""
import getpass
import json
import os
import time
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

from quiz_server import ROOT, generate
from fosta_api import FostaError


def samples():
    assets = ROOT.parent / "app/src/main/assets"
    with zipfile.ZipFile(next(assets.rglob("15-peter-pan.epub"))) as book:
        for number in range(8, 13):
            entry = f"Peter_Pan_split_{number:03}.html"
            paragraphs = []
            for p in ET.fromstring(book.read(entry)).iter():
                if p.tag.split("}")[-1] == "p":
                    text = " ".join("".join(p.itertext()).split())
                    if text:
                        paragraphs.append(text)
                if len(" ".join(paragraphs).split()) >= 215:
                    break
            yield entry, "\n\n".join(paragraphs)


if __name__ == "__main__":
    key = os.environ.get("FOSTA_API_KEY") or getpass.getpass("FOSTA API key (hidden): ").strip()
    if not key:
        raise SystemExit("Missing key")
    results = []
    for entry, passage in samples():
        start = time.monotonic()
        row = {"entry": entry, "words": len(passage.split())}
        try:
            row["quiz"] = generate(passage, key)
        except (FostaError, OSError, ValueError) as error:
            row["error"] = str(error)
        row["seconds"] = round(time.monotonic() - start, 1)
        results.append(row)
        (ROOT / "sample-results.json").write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
        print(entry, row.get("error", "OK"), row["seconds"], flush=True)
        if "HTTP 401" in row.get("error", ""):
            break
