#!/usr/bin/env python3
"""Analyse the output of scripts/45_lyd_langtest.bat for one device.

Usage: analyze_longtest.py <test-dir> <ip>
Reads test/lyd_<ip>.txt (one sample per minute) and test/lyd_<ip>_events.txt
(the app's /log, filtered, appended every minute -> duplicates are removed here).
Prints: minutes sampled, app alive, audio events, segment variety, start times, Plex timings.
"""
import os, re, sys, statistics as st
from collections import Counter

def pct(v, p):
    if not v: return None
    v = sorted(v); k = (len(v) - 1) * p / 100
    f = int(k); c = min(f + 1, len(v) - 1)
    return v[f] + (v[c] - v[f]) * (k - f)

def fmt(v):
    if not v: return "-"
    return f"n={len(v)} median={pct(v,50):.0f} p90={pct(v,90):.0f} max={max(v):.0f}"

def main(d, ip):
    samples = open(os.path.join(d, f"lyd_{ip}.txt"), encoding="utf-8", errors="replace").read()
    ev_path = os.path.join(d, f"lyd_{ip}_events.txt")
    raw = open(ev_path, encoding="utf-8", errors="replace").read().splitlines() if os.path.exists(ev_path) else []
    seen, ev = set(), []
    for l in raw:
        l = l.strip()
        if l and l not in seen: seen.add(l); ev.append(l)

    mins = re.findall(r"--- min (\d+)", samples)
    dead = samples.count("APP KOERER IKKE")
    pss = [int(x) for x in re.findall(r"TOTAL PSS:\s+(\d+)", samples)]
    blocks = samples.split("--- min ")[1:]
    not_player = sum(1 for b in blocks if "PlayerActivity" not in b)
    print(f"== {ip}")
    print(f"minutes sampled {len(mins)}, app not running {dead}, player not in front {not_player}")
    if pss: print(f"PSS MB start {pss[0]//1024} max {max(pss)//1024} end {pss[-1]//1024}")
    m = re.search(r"versionName=(\S+)", samples)
    if m: print("version", m.group(1))

    lyd = [l for l in ev if "lyd:" in l]
    print(f"audio log lines {len(lyd)}")
    for l in lyd[:40]: print("   ", l)

    segs = [l for l in ev if " segment " in f" {l}"]
    titles = [re.sub(r"^.*?segment \S+ · ", "", l).split(" · codec")[0] for l in segs]
    srcs = Counter(re.search(r"segment (\S+)", l).group(1) for l in segs)
    print(f"segments {len(segs)} sources {dict(srcs)} distinct titles {len(set(titles))}")
    rep = [t for t, c in Counter(titles).items() if c > 1]
    print(f"titles repeated {len(rep)}: {rep[:10]}")
    close = sum(1 for i in range(len(titles)) if titles[i] in titles[max(0, i - 20):i])
    print(f"same title again within 20 segments: {close}")

    ms = lambda key: [int(x) for x in re.findall(key + r".*?(\d+) ms", "\n".join(l for l in ev if key in l))]
    print("prepared ms   ", fmt([int(x) for l in ev if "prepared" in l for x in re.findall(r"· (\d+) ms", l)]))
    print("picture ok ms ", fmt([int(x) for l in ev if "picture ok" in l for x in re.findall(r"· (\d+) ms", l)]))
    plex = [(int(a), int(b), p) for l in ev for a, b, p in re.findall(r"PLEX (\d+) ms (\d+) KB (\S+)", l)]
    print("PLEX request ms", fmt([a for a, _, _ in plex]))
    for a, b, p in sorted(plex, reverse=True)[:5]: print(f"    {a} ms {b} KB {p}")
    rc = [l for l in ev if "genforbind" in l]
    print(f"reconnect lines {len(rc)}")
    for l in rc[:10]: print("   ", l)

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
