"""Download the universal APK that Google Play signed for one version of the Eieruhr.

That APK carries Google's app signing key, so it installs over the Play version and vice versa;
it is the file for a GitHub release. Needs only the Python standard library and `cryptography`.

    python .claude/skills/android/scripts/play_apk.py [--version-code N] [--key FILE] [--out FILE]

Defaults: the versionCode and versionName in app/build.gradle.kts, the service account in
play-service-account.json (project root) or else the environment variable
ANDROID_PUBLISHER_CREDENTIALS (the JSON itself, as for Gradle Play Publisher), and
app/build/outputs/play-apk/Eieruhr-<versionName>.apk. Google builds the APK some minutes after
the bundle upload; until then the script says so and exits with an error.
"""
import argparse
import base64
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding

PACKAGE = "com.dsadm.eieruhr"
ROOT = Path(__file__).resolve().parents[4]
API = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PACKAGE}/generatedApks"


def gradle_version() -> tuple[int, str]:
    text = (ROOT / "app" / "build.gradle.kts").read_text(encoding="utf-8")
    code = re.search(r"versionCode\s*=\s*(\d+)", text)
    name = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    if not code or not name:
        sys.exit("versionCode/versionName not found in app/build.gradle.kts")
    return int(code.group(1)), name.group(1)


def service_account(key: str | None) -> dict:
    if key:
        return json.loads(Path(key).read_text(encoding="utf-8"))
    file = ROOT / "play-service-account.json"
    if file.exists():
        return json.loads(file.read_text(encoding="utf-8"))
    env = os.environ.get("ANDROID_PUBLISHER_CREDENTIALS")
    if env:
        return json.loads(env)
    sys.exit("No service account: pass --key, put play-service-account.json in the project root "
             "or set ANDROID_PUBLISHER_CREDENTIALS")


def b64(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()


def access_token(sa: dict) -> str:
    now = int(time.time())
    header = b64(json.dumps({"alg": "RS256", "typ": "JWT"}).encode())
    claims = b64(json.dumps({
        "iss": sa["client_email"],
        "scope": "https://www.googleapis.com/auth/androidpublisher",
        "aud": sa["token_uri"],
        "iat": now,
        "exp": now + 600,
    }).encode())
    key = serialization.load_pem_private_key(sa["private_key"].encode(), password=None)
    signature = key.sign(f"{header}.{claims}".encode(), padding.PKCS1v15(), hashes.SHA256())
    body = urllib.parse.urlencode({
        "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
        "assertion": f"{header}.{claims}.{b64(signature)}",
    }).encode()
    with urllib.request.urlopen(sa["token_uri"], body) as response:
        return json.load(response)["access_token"]


def main() -> None:
    code, name = gradle_version()
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--version-code", type=int, default=code)
    parser.add_argument("--key", help="service account JSON file")
    parser.add_argument("--out", help="target file")
    args = parser.parse_args()
    if args.version_code != code and not args.out:
        parser.error("--out is required with a --version-code other than the one in build.gradle.kts")
    out = Path(args.out) if args.out else ROOT / "app" / "build" / "outputs" / "play-apk" / f"Eieruhr-{name}.apk"

    token = access_token(service_account(args.key))

    def get(url: str):
        return urllib.request.urlopen(urllib.request.Request(url, headers={"Authorization": f"Bearer {token}"}))

    base = f"{API}/{args.version_code}"
    try:
        with get(base) as response:
            listing = json.load(response)
        ids = [g["generatedUniversalApk"]["downloadId"]
               for g in listing.get("generatedApks", []) if "generatedUniversalApk" in g]
        if not ids:
            sys.exit(f"Google has no universal APK for versionCode {args.version_code} yet; "
                     "try again in a few minutes.")
        out.parent.mkdir(parents=True, exist_ok=True)
        with get(f"{base}/downloads/{urllib.parse.quote(ids[0], safe='')}:download?alt=media") as response:
            out.write_bytes(response.read())
    except urllib.error.HTTPError as error:
        sys.exit(f"Play API: HTTP {error.code} {error.reason}: {error.read().decode(errors='replace')[:300]}")
    print(out)


if __name__ == "__main__":
    main()
