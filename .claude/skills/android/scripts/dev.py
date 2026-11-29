#!/usr/bin/env python3
"""Build, install and drive the Eieruhr app on a connected Android device.

Needs only the Python standard library. Neither adb nor Java has to be on
PATH: adb is taken from sdk.dir in local.properties, and a JDK for Gradle is
looked up when JAVA_HOME is not set.

    dev.py env                      show what was found and which devices are attached
    dev.py gradle <args...>         run the Gradle wrapper, e.g. gradle installDebug
    dev.py adb <args...>            run adb
    dev.py launch [soft|medium|hard]  open the app; with a doneness, start that timer
    dev.py texts                    list what is on screen (text, tap position)
    dev.py tap "<text>"             tap the element with this text or description
    dev.py shot <file.png>          screenshot without the status bar
    dev.py shot <file.png> --full   screenshot of the whole screen
"""

import os
import re
import struct
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
import zlib
from pathlib import Path

PACKAGE = "com.dsadm.eieruhr"
ACTIVITY = f"{PACKAGE}/.MainActivity"
SHORTCUT_ACTIONS = {
    "soft": f"{PACKAGE}.action.START_SOFT",
    "medium": f"{PACKAGE}.action.START_MEDIUM",
    "hard": f"{PACKAGE}.action.START_HARD",
}


def fail(message):
    print(f"error: {message}", file=sys.stderr)
    sys.exit(1)


def project_root():
    for folder in Path(__file__).resolve().parents:
        if (folder / "gradlew.bat").exists() or (folder / "gradlew").exists():
            return folder
    fail("no gradlew found above this script; is the skill inside the project?")


ROOT = project_root()
EXE = ".exe" if os.name == "nt" else ""


def sdk_dir():
    props = ROOT / "local.properties"
    if props.exists():
        for line in props.read_text(encoding="utf-8").splitlines():
            if line.startswith("sdk.dir="):
                # .properties escapes ':' and '\' with a backslash
                return Path(re.sub(r"\\(.)", r"\1", line.split("=", 1)[1].strip()))
    for name in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        if os.environ.get(name):
            return Path(os.environ[name])
    return None


def adb_path():
    sdk = sdk_dir()
    if sdk and (sdk / "platform-tools" / f"adb{EXE}").exists():
        return str(sdk / "platform-tools" / f"adb{EXE}")
    return "adb"  # hope it is on PATH


def is_jdk(home):
    # Android Studio's bundled "jbr" folder can be an incomplete stub, so check
    # for the file the launcher actually needs, not just for java.exe.
    return (home / "bin" / f"java{EXE}").exists() and (home / "lib" / "jvm.cfg").exists()


def java_home():
    if os.environ.get("JAVA_HOME") and is_jdk(Path(os.environ["JAVA_HOME"])):
        return os.environ["JAVA_HOME"]
    candidates = []
    provisioned = Path.home() / ".gradle" / "jdks"  # JDKs Gradle downloaded itself
    if provisioned.exists():
        candidates += sorted(p for p in provisioned.iterdir() if p.is_dir())
    candidates += [
        Path(r"C:\Program Files\Android\Android Studio\jbr"),
        Path("/Applications/Android Studio.app/Contents/jbr/Contents/Home"),
        Path("/opt/android-studio/jbr"),
    ]
    for home in candidates:
        if is_jdk(home):
            return str(home)
    return None


def adb(*args, capture=False, binary=False):
    command = [adb_path(), *args]
    try:
        if capture:
            result = subprocess.run(command, capture_output=True)
            if result.returncode != 0:
                fail(f"adb {' '.join(args)}: {result.stderr.decode(errors='replace').strip()}")
            return result.stdout if binary else result.stdout.decode("utf-8", errors="replace")
        return subprocess.run(command).returncode
    except FileNotFoundError:
        fail("adb not found. Set sdk.dir in local.properties or put adb on PATH.")


# ---------------------------------------------------------------- commands


def cmd_env(_):
    print(f"project    {ROOT}")
    print(f"sdk        {sdk_dir() or 'not found'}")
    print(f"adb        {adb_path()}")
    print(f"JAVA_HOME  {java_home() or 'no JDK found'}")
    print(adb("devices", "-l", capture=True).strip())


def cmd_gradle(args):
    env = dict(os.environ)
    home = java_home()
    if not home:
        fail("no JDK found. Install JDK 21 or set JAVA_HOME.")
    env["JAVA_HOME"] = home
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    command = [str(wrapper), "--console=plain", *args]
    if os.name == "nt":
        command = ["cmd", "/c", *command]
    sys.exit(subprocess.run(command, cwd=ROOT, env=env).returncode)


def cmd_adb(args):
    sys.exit(adb(*args))


def cmd_launch(args):
    if args and args[0] not in SHORTCUT_ACTIONS:
        fail(f"unknown doneness '{args[0]}'; use soft, medium or hard")
    command = ["shell", "am", "start", "-n", ACTIVITY]
    if args:
        command += ["-a", SHORTCUT_ACTIONS[args[0]]]
    sys.exit(adb(*command))


def screen_nodes():
    """Visible elements as (label, x, y, clickable), read from the accessibility tree."""
    xml = ""
    for _ in range(3):
        # A screen that never stops animating can make the dump fail; retry.
        out = adb("exec-out", "uiautomator", "dump", "/dev/tty", capture=True)
        start, end = out.find("<?xml"), out.rfind("</hierarchy>")
        if start != -1 and end != -1:
            xml = out[start : end + len("</hierarchy>")]
            break
        time.sleep(0.5)
    if not xml:
        fail("could not read the screen (uiautomator dump failed). "
             "Take a screenshot with 'shot' and tap by position with "
             "'adb shell input tap X Y' instead.")
    nodes = []

    def walk(node, selected):
        # Compose puts the "checked" state on the button and the label on a
        # child, so the state is handed down to the label.
        if node.get("checkable") == "true":
            selected = node.get("checked") == "true"
        label = node.get("text") or node.get("content-desc") or ""
        bounds = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if label and bounds:
            left, top, right, bottom = map(int, bounds.groups())
            nodes.append((label, (left + right) // 2, (top + bottom) // 2, selected))
        for child in node:
            walk(child, selected)

    walk(ET.fromstring(xml), None)
    return nodes


def cmd_texts(_):
    """One line per element: x, y, selection mark, label. [x] selected, [ ] not."""
    for label, x, y, selected in screen_nodes():
        mark = {True: "[x]", False: "[ ]", None: "   "}[selected]
        print(f"{x:5d} {y:5d} {mark} {short(label)}")


def short(label, limit=70):
    """Long paragraphs (help texts) would drown the list; keep the first line's start."""
    label = " ".join(label.split())
    return label if len(label) <= limit else label[: limit - 1] + "…"


def cmd_tap(args):
    if not args:
        fail('usage: tap "<text>"')
    wanted = args[0]
    nodes = screen_nodes()
    matches = [n for n in nodes if n[0] == wanted]
    if not matches:
        matches = [n for n in nodes if wanted.lower() in n[0].lower()]
    if not matches:
        on_screen = " | ".join(sorted({short(n[0], 40) for n in nodes})) or "nothing readable"
        fail(f'"{wanted}" is not on screen. Visible: {on_screen}')
    if len(matches) > 1 and len({n[0] for n in matches}) > 1:
        fail(f'"{wanted}" is ambiguous: ' + " | ".join(sorted({short(n[0], 40) for n in matches})))
    # The same word can appear as a plain caption and as a button (the egg
    # preview repeats the doneness names). The button is the one to tap.
    buttons = [n for n in matches if n[3] is not None]
    label, x, y, _ = (buttons or matches)[0]
    adb("shell", "input", "tap", str(x), str(y))
    print(f'tapped "{label}" at {x},{y}')


def status_bar_height():
    out = adb("shell", "dumpsys", "window", capture=True)
    match = re.search(r"type=statusBars frame=\[0,0\]\[\d+,(\d+)\]", out)
    if not match:
        fail("could not read the status bar height; use --full and crop by hand")
    return int(match.group(1))


def cmd_shot(args):
    full = "--full" in args
    paths = [a for a in args if not a.startswith("--")]
    if len(paths) != 1:
        fail("usage: shot <file.png> [--full]")
    target = Path(paths[0])
    png = adb("exec-out", "screencap", "-p", capture=True, binary=True)
    if not png.startswith(b"\x89PNG"):
        fail("the device returned no image; is the screen on and unlocked?")
    if not full:
        png = crop_top(png, status_bar_height())
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(png)
    width, height = struct.unpack(">II", png[16:24])
    print(f"{target}  {width}x{height}")


# ---------------------------------------------------------------- PNG crop


def crop_top(png, rows):
    """Remove the top `rows` pixel rows of an 8-bit RGB/RGBA PNG (stdlib only)."""
    pos, idat, header = 8, [], None
    while pos < len(png):
        length, kind = struct.unpack(">I4s", png[pos : pos + 8])
        body = png[pos + 8 : pos + 8 + length]
        pos += 12 + length
        if kind == b"IHDR":
            header = struct.unpack(">IIBBBBB", body)
        elif kind == b"IDAT":
            idat.append(body)
    width, height, depth, color, _, _, interlace = header
    if depth != 8 or interlace != 0 or color not in (2, 6):
        fail("unexpected PNG format from screencap; use --full and crop by hand")
    bpp = 4 if color == 6 else 3
    stride = width * bpp
    raw = zlib.decompress(b"".join(idat))

    previous = bytearray(stride)
    kept = bytearray()
    for y in range(height):
        offset = y * (stride + 1)
        filter_type = raw[offset]
        line = bytearray(raw[offset + 1 : offset + 1 + stride])
        if filter_type == 1:  # Sub
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 255
        elif filter_type == 2:  # Up
            for i in range(stride):
                line[i] = (line[i] + previous[i]) & 255
        elif filter_type == 3:  # Average
            for i in range(stride):
                left = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((left + previous[i]) >> 1)) & 255
        elif filter_type == 4:  # Paeth
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                b = previous[i]
                c = previous[i - bpp] if i >= bpp else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                predictor = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[i] = (line[i] + predictor) & 255
        if y >= rows:
            kept += b"\x00" + line
        previous = line

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    ihdr = struct.pack(">IIBBBBB", width, height - rows, 8, color, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(bytes(kept), 9)) + chunk(b"IEND", b""))


COMMANDS = {
    "env": cmd_env,
    "gradle": cmd_gradle,
    "adb": cmd_adb,
    "launch": cmd_launch,
    "texts": cmd_texts,
    "tap": cmd_tap,
    "shot": cmd_shot,
}

if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    if len(sys.argv) < 2 or sys.argv[1] not in COMMANDS:
        print(__doc__)
        sys.exit(0 if len(sys.argv) < 2 else 1)
    COMMANDS[sys.argv[1]](sys.argv[2:])
