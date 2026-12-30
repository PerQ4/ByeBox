#!/usr/bin/env python3
"""Rebuild ByeBox's pinned Xray AAR and DAT files. Already cached input works offline."""
import hashlib
from pathlib import Path
import shutil
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "build/network"
ASSETS = ROOT / "app/src/main/assets"
CORE = "2dust/AndroidLibXrayLite/releases/download/v26.12.22"
RULES = "runetfreedom/russia-v2ray-rules-dat/releases/download/202612291129"


def fetch(release, name, digest):
    path = CACHE / name
    if not path.exists() or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
        tmp = path.with_suffix(".part")
        with urllib.request.urlopen(f"https://github.com/{release}/{name}", timeout=90) as src:
            with tmp.open("wb") as target:
                shutil.copyfileobj(src, target)
        if hashlib.sha256(tmp.read_bytes()).hexdigest() != digest:
            raise ValueError(f"{name} checksum mismatch")
        tmp.replace(path)
    return path


def varint(data, i):
    value = 0
    for shift in range(0, 35, 7):
        byte = data[i]
        i += 1
        value |= (byte & 127) << shift
        if byte < 128:
            return value, i
    raise ValueError("Invalid protobuf length")


def groups(data):
    """Keep entire serialized GeoIP/GeoSite records including attributes, in input order."""
    i = 0
    while i < len(data):
        start = i
        size, j = varint(data, i + 1)
        end = j + size
        if data[start] != 10 or end > len(data) or data[j] != 10:
            raise ValueError("Unexpected DAT envelope")
        length, k = varint(data, j + 1)
        if not length or k + length > end:
            raise ValueError("Bad country code")
        yield data[k:k + length].decode("ascii").upper(), data[start:end]
        i = end


def main():
    CACHE.mkdir(parents=True, exist_ok=True)
    aar = fetch(CORE, "libv2ray.aar", "6dd2e2a0d7a07713790b96109020667594db920153c5a0e924a7dbfa166330e0")
    ip = fetch(RULES, "geoip.dat", "f945a388dc8591df663736c797ae35c0942ef13285d8c6ff931feab3d16dfccf")
    site = fetch(RULES, "geosite.dat", "2a191db8e4db4341c6a37d7af47309350e56e67a8442beeb05617a5e6641f500")
    with zipfile.ZipFile(aar) as archive:
        ips = dict(groups(archive.read("assets/geoip.dat")))
        sites = dict(groups(archive.read("assets/geosite.dat")))
    for name, record in groups(ip.read_bytes()):
        ips.setdefault(name, record)
    for name, record in groups(site.read_bytes()):
        # Skip the two ~43 MB lists on mobile and retain the standard global groups.
        if name not in ("RU-BLOCKED-ALL", "ANTIFILTER-DOWNLOAD"):
            sites.setdefault(name, record)
    # Groups present in ByeBox a6cf0d0 but missing in the upstream global database.
    for name, record in groups(Path(__file__).with_name("compat-geosite.dat").read_bytes()):
        sites.setdefault(name, record)
    if not ({"PRIVATE", "RU", "RU-BLOCKED"} <= ips.keys() and
            {"PRIVATE", "CATEGORY-RU", "RU-BLOCKED"} <= sites.keys()):
        raise ValueError("Missing groups required by the Russia preset")
    shutil.copyfile(aar, ROOT / "app/libs/libv2ray.aar")
    for destination, records in (("geoip.dat", ips), ("geosite.dat", sites)):
        content = b"".join(records.values())
        (ASSETS / destination).write_bytes(content)
        print(destination, len(records), "groups", hashlib.sha256(content).hexdigest())


if __name__ == "__main__":
    main()
