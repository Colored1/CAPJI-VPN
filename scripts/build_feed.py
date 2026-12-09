#!/usr/bin/env python3
"""Builds the server lists used by CAPJI VPN (VPNGate CSV format).

Modes
  mirror   (default)  whole VPNGate list -> --out. Published to the `data` branch by
                      .github/workflows/mirror-servers.yml so the app can download it from
                      raw.githubusercontent.com / jsDelivr when vpngate.net itself is blocked.
  --starter           small curated pack (a few servers per priority country, TCP-reachable
                      first) -> --out. Bundled in the APK as assets/starter_servers.csv.

Input: --input FILE (offline use / tests) or the sources below, tried in order.
Only the Python standard library is used.
"""
import argparse
import base64
import concurrent.futures
import json
import re
import socket
import sys
import time
import urllib.request

SOURCES = [
    "https://www.vpngate.net/api/iphone/",
    "http://www.vpngate.net/api/iphone/",
    "https://raw.githubusercontent.com/Colored1/CAPJI-VPN/data/vpngate.csv",
    "https://cdn.jsdelivr.net/gh/Colored1/CAPJI-VPN@data/vpngate.csv",
]
HEADER = ("#HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,"
          "TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64")
PRIORITY = ["GB", "US", "DE", "JP", "SG", "NL", "KR", "FR", "CA", "AU"]
MIN_COLUMNS = 15


class Row:
    def __init__(self, raw, cols, config):
        self.raw = raw
        self.ip = cols[1].strip()
        self.score = to_int(cols[2])
        self.country = cols[6].strip().upper()
        self.config = config
        self.proto, self.port = proto_and_port(config)
        self.reachable = None  # unknown (UDP can't be probed)


def to_int(text):
    try:
        return int(text.strip())
    except ValueError:
        return 0


def proto_and_port(config):
    proto = "udp"
    m = re.search(r"^\s*proto\s+(\S+)", config, re.M)
    if m:
        proto = m.group(1).lower()
    port = 443
    m = re.search(r"^\s*remote\s+\S+\s+(\d+)", config, re.M)
    if m:
        port = int(m.group(1))
    return proto, port


def parse(text):
    rows = []
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("*") or line.startswith("#"):
            continue
        cols = line.split(",")
        if len(cols) < MIN_COLUMNS:
            continue
        country = cols[6].strip().upper()
        if len(country) != 2 or not country.isalpha():
            continue
        try:
            config = base64.b64decode(cols[-1].strip(), validate=False).decode("utf-8", "replace")
        except Exception:
            continue
        if "remote" not in config or "client" not in config:
            continue
        rows.append(Row(line, cols, config))
    return rows


def fetch(url, timeout=25):
    req = urllib.request.Request(url, headers={"User-Agent": "CAPJI-VPN-feed-builder/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read().decode("utf-8", "replace")


def load(args):
    if args.input:
        with open(args.input, encoding="utf-8") as f:
            return parse(f.read()), args.input
    for url in SOURCES:
        try:
            rows = parse(fetch(url))
            if len(rows) >= args.min_servers:
                return rows, url
            print(f"skip {url}: only {len(rows)} usable servers", file=sys.stderr)
        except Exception as e:  # noqa: BLE001 - any failure moves on to the next source
            print(f"skip {url}: {e}", file=sys.stderr)
    return [], None


def probe(row, timeout=3.0):
    """TCP servers can be checked with a connect; UDP ones stay 'unknown'."""
    if not row.proto.startswith("tcp"):
        return
    try:
        with socket.create_connection((row.ip, row.port), timeout=timeout):
            row.reachable = True
    except OSError:
        row.reachable = False


def probe_all(rows):
    with concurrent.futures.ThreadPoolExecutor(max_workers=32) as pool:
        list(pool.map(probe, rows))


def starter(rows, per_country, min_total=0):
    probe_all(rows)
    picked, missing = [], []
    for code in PRIORITY:
        pool = [r for r in rows if r.country == code and r.reachable is not False]
        # verified TCP first, then unknown (UDP), each by score
        pool.sort(key=lambda r: (r.reachable is True, r.score), reverse=True)
        if not pool:
            missing.append(code)
        picked.extend(pool[:per_country])
    # Not every priority country has a server right now: top up with the best of the rest
    if len(picked) < min_total:
        chosen = {id(r) for r in picked}
        rest = [r for r in rows if id(r) not in chosen and r.reachable is not False]
        rest.sort(key=lambda r: (r.reachable is True, r.score), reverse=True)
        per = {}
        for r in rest:
            if len(picked) >= min_total:
                break
            if per.get(r.country, 0) >= per_country:
                continue
            per[r.country] = per.get(r.country, 0) + 1
            picked.append(r)
    return picked, missing


def write(rows, path):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("*vpn_servers\n" + HEADER + "\n")
        for r in rows:
            f.write(r.raw + "\n")
        f.write("*\n")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--input")
    ap.add_argument("--starter", action="store_true")
    ap.add_argument("--per-country", type=int, default=3)
    ap.add_argument("--min-total", type=int, default=0,
                    help="starter pack: top up with other countries until it has this many servers")
    ap.add_argument("--min-servers", type=int, default=10,
                    help="a source with fewer usable servers is ignored")
    ap.add_argument("--meta", help="also write a small JSON summary here")
    args = ap.parse_args()

    rows, origin = load(args)
    if not rows:
        print("ERROR: no source returned a usable list", file=sys.stderr)
        return 1

    missing = []
    if args.starter:
        rows, missing = starter(rows, args.per_country, args.min_total)
        if not rows:
            print("ERROR: starter pack would be empty", file=sys.stderr)
            return 1
    write(rows, args.out)

    countries = sorted({r.country for r in rows})
    print(f"{len(rows)} servers, {len(countries)} countries from {origin} -> {args.out}")
    if missing:
        print("priority countries without a server right now: " + ", ".join(missing))
    if args.meta:
        with open(args.meta, "w", encoding="utf-8") as f:
            json.dump({"generated": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
                       "servers": len(rows), "countries": countries, "source": origin,
                       "missing_priority": missing}, f, indent=2)
    return 0


if __name__ == "__main__":
    sys.exit(main())
