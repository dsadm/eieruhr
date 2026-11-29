#!/usr/bin/env python3
"""Frame raw device screenshots for the Play Store listing.

Play wants phone screenshots at 9:16 and rejects images whose long side is more
than twice the short side, which rules out raw screenshots of tall phones. This
puts each raw shot on a 1080x1920 canvas with a caption above it and writes
docs/store/<locale>/screenshot-<n>.png.

    python docs/store/screenshots.py <folder with raw shots>

The raw shots are taken without the status bar (dev.py shot) and named
<language>-<n>-<anything>.png, e.g. de-1-einstellen.png and en-1-einstellen.png,
with n from 1 to 4 in the order of CAPTIONS below.
"""

import html
import sys
import tempfile
from pathlib import Path

from feature_graphic import STORE, fail, render

WIDTH, HEIGHT = 1080, 1920

# One caption per motif: setup, several doneness levels, running timer, manual.
CAPTIONS = {
    "de-DE": [
        "Kochzeit berechnet statt geschätzt",
        "Mehrere Garstufen, gleichzeitig fertig",
        "Sagt, wann die nächsten Eier ins Wasser müssen",
        "Alles erklärt, direkt in der App",
    ],
    "en-US": [
        "Boiling time calculated, not guessed",
        "Several doneness levels, done together",
        "Tells you when to add the next eggs",
        "Everything explained in the app",
    ],
}

PAGE = """<!doctype html>
<meta charset="utf-8">
<style>
  html, body {{ margin: 0; width: {width}px; height: {height}px; overflow: hidden; }}
  body {{
    background: #F6ECD6;
    display: flex; flex-direction: column; align-items: center;
    font-family: Georgia, 'Times New Roman', serif;
  }}
  h1 {{
    margin: 0; height: 290px; width: 900px;
    display: flex; align-items: center; justify-content: center;
    font-size: 58px; line-height: 1.2; font-weight: bold;
    color: #2B2420; text-align: center; text-wrap: balance;
  }}
  img {{
    height: 1560px; border-radius: 44px;
    border: 3px solid #D9C9AE;
    box-shadow: 0 14px 40px rgba(62, 39, 35, 0.18);
  }}
</style>
<h1>{caption}</h1>
<img src="{image}">
"""


def main(raw_dir):
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        for locale, captions in CAPTIONS.items():
            language = locale.split("-")[0]
            for number, caption in enumerate(captions, start=1):
                matches = sorted(raw_dir.glob(f"{language}-{number}-*.png"))
                if len(matches) != 1:
                    fail(f"expected exactly one {language}-{number}-*.png in {raw_dir}, found {len(matches)}")
                page = Path(work) / f"{locale}-{number}.html"
                page.write_text(
                    PAGE.format(
                        width=WIDTH,
                        height=HEIGHT,
                        caption=html.escape(caption),
                        image=matches[0].resolve().as_uri(),
                    ),
                    encoding="utf-8",
                )
                target = STORE / locale / f"screenshot-{number}.png"
                render(page, target, Path(work) / "profile", WIDTH, HEIGHT)
                print(target.relative_to(STORE.parents[1]))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    if len(sys.argv) != 2 or not Path(sys.argv[1]).is_dir():
        print(__doc__)
        sys.exit(1)
    main(Path(sys.argv[1]))
