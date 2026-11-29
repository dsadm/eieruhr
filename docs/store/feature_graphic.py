#!/usr/bin/env python3
"""Build the Play Store feature graphic (1024x500) for each store language.

The chicken is taken from the app's vector drawable, so rerun this after the
drawing changes. Writes feature_graphic.svg and feature_graphic.png into
docs/store/<locale>/. Needs only the Python standard library plus Chrome or
Edge for rendering the PNG.

    python docs/store/feature_graphic.py
"""

import os
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

STORE = Path(__file__).resolve().parent
DRAWABLE = STORE.parents[1] / "app/src/main/res/drawable/chicken_sun.xml"
WIDTH, HEIGHT = 1024, 500

# Title and tagline per store language.
TEXTS = {
    "de-DE": ("Eieruhr", ["Kochzeit berechnet", "statt geschätzt."]),
    "en-US": ("Egg Timer", ["Boiling time calculated,", "not guessed."]),
}

ANDROID = "{http://schemas.android.com/apk/res/android}"
ATTRS = {
    "fillColor": "fill",
    "strokeColor": "stroke",
    "strokeWidth": "stroke-width",
    "strokeLineCap": "stroke-linecap",
    "strokeLineJoin": "stroke-linejoin",
}

BROWSERS = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
]


def fail(message):
    print(f"error: {message}", file=sys.stderr)
    sys.exit(1)


def chicken_paths(drawable=DRAWABLE):
    """The drawable's paths as SVG; the path data syntax is the same."""
    out = []
    for path in ET.parse(drawable).getroot().iter("path"):
        attrs = {"d": path.get(ANDROID + "pathData")}
        for android_name, svg_name in ATTRS.items():
            if path.get(ANDROID + android_name):
                attrs[svg_name] = path.get(ANDROID + android_name)
        attrs.setdefault("fill", "none")
        out.append("<path " + " ".join(f'{k}="{v}"' for k, v in attrs.items()) + "/>")
    return "\n      ".join(out)


def svg(title, lines):
    tagline = "\n    ".join(
        f'<text x="76" y="{316 + i * 46}" font-size="34" fill="#6D5B4F">{line}</text>'
        for i, line in enumerate(lines)
    )
    # The last transform undoes the drawable's own crop offset (its <group>).
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="{WIDTH}" height="{HEIGHT}" viewBox="0 0 {WIDTH} {HEIGHT}">
  <rect width="{WIDTH}" height="{HEIGHT}" fill="#F6ECD6"/>
  <g font-family="Georgia, 'Times New Roman', serif">
    <text x="72" y="218" font-size="86" font-weight="bold" fill="#2B2420">{title}</text>
    <rect x="76" y="262" width="64" height="5" rx="2.5" fill="#D63A2A"/>
    {tagline}
  </g>
  <g transform="translate(566 34) scale(6.3) translate(-21 -19)">
      {chicken_paths()}
  </g>
</svg>
"""


def browser():
    for candidate in BROWSERS:
        if os.path.exists(candidate):
            return candidate
    for name in ("google-chrome", "chromium", "chrome", "msedge"):
        if shutil.which(name):
            return shutil.which(name)
    fail("neither Chrome nor Edge found; the SVG files were written, the PNGs were not.")


def render(source, target, profile, width=WIDTH, height=HEIGHT):
    """Screenshot the page `source` into the PNG `target` at exactly this size."""
    target.unlink(missing_ok=True)
    subprocess.run(
        [
            browser(),
            "--headless=new",
            "--disable-gpu",
            "--hide-scrollbars",
            "--force-device-scale-factor=1",
            f"--window-size={width},{height}",
            f"--user-data-dir={profile}",
            f"--screenshot={target}",
            source.as_uri(),
        ],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    if not target.exists():
        fail(f"the browser wrote no image for {source}")
    # Play accepts only PNGs without alpha: colour type 2 in the header.
    if target.read_bytes()[25] != 2:
        fail(f"{target} has an alpha channel; Play rejects that")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    sources = []
    for locale, (title, lines) in TEXTS.items():
        source = STORE / locale / "feature_graphic.svg"
        source.write_text(svg(title, lines), encoding="utf-8", newline="\n")
        sources.append(source)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile:
        for source in sources:
            target = source.with_suffix(".png")
            render(source, target, profile)
            print(target.relative_to(STORE.parents[1]))
