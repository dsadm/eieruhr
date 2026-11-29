#!/usr/bin/env python3
"""Build the Play Store app icon (512x512) from the launcher icon drawables.

Play wants a full square without rounded corners or shadow and applies its own
mask. So this is the launcher foreground on the launcher background colour,
showing the 72dp of the 108dp canvas that a launcher shows. Writes
docs/store/icon.svg and docs/store/icon.png; the icon is the same for all
languages.

    python docs/store/icon.py
"""

import re
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

from feature_graphic import ANDROID, STORE, chicken_paths, fail, render

RES = STORE.parents[1] / "app/src/main/res"
FOREGROUND = RES / "drawable/ic_launcher_foreground.xml"
COLORS = RES / "values/colors.xml"
SIZE = 512


def background_color():
    match = re.search(r'name="ic_launcher_background">(#[0-9A-Fa-f]{6})<', COLORS.read_text(encoding="utf-8"))
    if not match:
        fail(f"ic_launcher_background not found in {COLORS}")
    return match.group(1)


def group_transform():
    """The foreground's <group> as an SVG transform (scale around the pivot, then move)."""
    group = ET.parse(FOREGROUND).getroot().find("group")

    def number(name, default):
        return float(group.get(ANDROID + name, default))

    pivot_x, pivot_y = number("pivotX", 0), number("pivotY", 0)
    return (
        f"translate({number('translateX', 0) + pivot_x} {number('translateY', 0) + pivot_y}) "
        f"scale({number('scaleX', 1)} {number('scaleY', 1)}) "
        f"translate({-pivot_x} {-pivot_y})"
    )


def svg():
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="{SIZE}" height="{SIZE}" viewBox="18 18 72 72">
  <rect x="18" y="18" width="72" height="72" fill="{background_color()}"/>
  <g transform="{group_transform()}">
      {chicken_paths(FOREGROUND)}
  </g>
</svg>
"""


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    source = STORE / "icon.svg"
    source.write_text(svg(), encoding="utf-8", newline="\n")
    target = source.with_suffix(".png")
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile:
        render(source, target, profile, SIZE, SIZE)
    data = target.read_bytes()
    if (int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")) != (SIZE, SIZE):
        fail(f"{target} is not {SIZE}x{SIZE}")
    print(target.relative_to(STORE.parents[1]))
