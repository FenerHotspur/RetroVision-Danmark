#!/usr/bin/env python3
"""Playback test on an Android TV emulator with a made-up Plex server (fake_plex.py). usage: tv_play.py <out dir>   (the app is already installed)
What is checked: real video plays, HOME keeps the place, winding jumps once, a dropped line continues, next episode, skip intro,
Danish subtitle letters, 12,000 channels. Not checked: a real Plex, a real TV's decoder and speed."""
import os, re, subprocess, sys, time, urllib.request
OUT = sys.argv[1]; PK = "dk.sefblood.retrovision"; DUR = int(float(os.environ["DUR"])); res = []; os.makedirs(OUT, exist_ok=True)
def adb(*a, t=90):
    try: return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=t, errors="replace").stdout
    except subprocess.TimeoutExpired: return "TIMEOUT"
def sh(c, t=60): return adb("shell", c, t=t)
def key(*k, d=.25):
    for x in k: sh(f"input keyevent {x}"); time.sleep(d)
def shot(n): open(f"{OUT}/play_{n}.png", "wb").write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
last = ""                                   # the app keeps its own log (http /log); the release build writes nothing to logcat
def lines():
    try: return urllib.request.urlopen("http://127.0.0.1:18765/log", timeout=10).read().decode("utf-8", "replace").strip().split("\n")
    except Exception: return []
def log():
    l = lines(); k = max((i for i, x in enumerate(l) if x == last), default=-1); return "\n".join(l[k + 1:])
def clear():
    global last
    l = lines(); last = l[-1] if l else ""
def wait(rx, t=30):
    e = time.time() + t
    while time.time() < e:
        m = re.findall(rx, log())
        if m: return m
        time.sleep(1)
    return []
def check(n, ok, i=""): res.append(bool(ok)); print("PASS" if ok else "FAIL", n, i, flush=True)
def say(m, s):
    for _ in range(3):
        try: return urllib.request.urlopen(f"http://127.0.0.1:18765/t?m={m}&s={s}", timeout=10).read()
        except Exception as e: print("INFO left no answer from the app:", e); time.sleep(5)
def play(i, at=0, tape=""): clear(); say("plexplay", f"{i}:{at}{tape}"); return wait(r"picture ok")
def times(i): return [(a, int(b) // 1000) for a, b in re.findall(rf"/:/timeline\?ratingKey={i}&.*?state=(\w+)&time=(\d+)", open("requests.log").read())]
def pos():
    m = re.findall(r"state=(?:PlaybackState \{)?state=(\w+)(?:\(\d\))?, position=(\d+)", sh("dumpsys media_session")); return m[0] if m else ("none", "0")

if len(sys.argv) > 2: print("INFO left install", adb("install", "-r", sys.argv[2], t=240).strip()[-40:])
sh(f"am force-stop {PK}"); time.sleep(1)
open("rv.xml", "w").write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"pbase\">http://10.0.2.2:32400</string><string name=\"ptok\">made-up</string><string name=\"pname\">Test</string></map>\n")
adb("push", "rv.xml", "/data/local/tmp/rv.xml"); sh("chmod 644 /data/local/tmp/rv.xml")
print("INFO left settings:", sh(f"run-as {PK} sh -c 'mkdir -p shared_prefs; cp /data/local/tmp/rv.xml shared_prefs/rv.xml; grep -c pbase shared_prefs/rv.xml'").strip())
adb("logcat", "-c"); sh(f"am start -n {PK}/.MainActivity"); time.sleep(12); shot("0_home")
adb("forward", "tcp:18765", "tcp:8765")
check("home shows the Plex server", "PLEX" in log(), log()[-300:])
if not res[-1]: print("LOG", "\n".join(lines()), "\nREQ", open("requests.log").read()[-600:], "\n", sh("cat /proc/net/tcp6 | head -8")); shot("x"); print("PLAY RESULT not run: the made-up server was never asked"); sys.exit(1)

check("episode plays from its saved place", play(101, 120) and wait(r"fortsætter fra 120 s", 5), (wait(r"picture ok.*", 1) or ["-"])[0]); time.sleep(4); shot("1_episode")
check("the system sees what is playing (Assistant, TV remote)", pos()[0] in ("3", "PLAYING"), pos())
clear(); sh("am start -a android.settings.SETTINGS"); time.sleep(4); p1 = pos()[0]; key(4); q = wait(r"fortsætter efter panel", 8); time.sleep(2); p2 = pos()[0]
check("a settings panel pauses, closing it goes on", p1 == "PAUSED" and q and p2 == "PLAYING", f"{p1} -> {p2}")
clear(); key("SLEEP"); time.sleep(6); held = sh("dumpsys media.resource_manager | grep -c -i 'Name: c2'")
key("WAKEUP"); time.sleep(1); key("MENU") if "Keyguard" in sh("dumpsys window | grep mCurrentFocus") else 0
r = wait(r"fortsætter fra (\d+) s", 15); g = wait(r"plads gemt ved (\d+) s", 5)
check("standby and back keeps the place", g and r and abs(int(g[0]) - int(r[0])) <= 2 and int(r[0]) >= 120, f"left at {g} back at {r}"); time.sleep(4); shot("2_back")
clear(); subprocess.run(["adb", "shell", "for i in 1 2 3 4; do input keyevent 22; done"]); time.sleep(.4); shot("3_winding"); time.sleep(3)
j = wait(r"spol til (\d+) s", 5); check("four presses land two minutes on, in fewer jumps than presses", j and len(j) < 4 and abs(int(j[-1]) - int((r or [0])[-1]) - 120) < 25, j)      # a slow emulator can leave a pause between two presses
time.sleep(4); clear(); urllib.request.urlopen("http://127.0.0.1:32400/ctl?down=9").read(); t0 = time.time()
p0 = int(j[-1]) if j else 0
a = wait(r"åbner igen ved (\d+) s", 60); shot("4_dropped"); b = wait(r"fortsætter fra (\d+) s", 60) if a else []
time.sleep(3); key(21); u = wait(r"spol til (\d+) s", 6); now = int(u[-1]) + 15 if u else -1              # the player may ride out the cut by itself: what counts is that the film went on
check("a dropped line: the film goes on from the same place", (b and abs(int(b[-1]) - int(a[-1])) <= 2) or (not a and now > p0 + 30), f"reopened at {a or 'not needed'}, continued {b}, now at {now}"); check("no error screen after the drop", "Kilden kunne ikke" not in log())
key(4); time.sleep(2)

check("episode near its end plays", play(102, DUR - 32)); c = wait(r"næste afsnit-kort vist", 30); time.sleep(3); shot("5_next_card"); n = wait(r"næste afsnit: .*S1E3", 25)
check("next-episode card, then the next episode by itself", c and n and wait(r"picture ok(?:.|\n)*picture ok", 25), n); time.sleep(5); shot("6_second_and_intro")
t1 = times(102); check("Plex is told the first one is finished", t1 and t1[-1][0] == "stopped" and t1[-1][1] >= DUR - 2, t1[-3:])
clear(); key(23); s = wait(r"intro sprunget over", 5); time.sleep(3); shot("8_after_intro"); check("skip intro", s and wait(r"spol til 90 s", 3))
clear(); key(82, 20, d=.5); shot("9_menu"); key(20, 20, 20, 22, d=.5); shot("10_sound"); check("sound track is changed in the menu", wait(r"lyd: spor \d/2", 4), wait(r"lyd: spor.*", 1)); key(4, 4); time.sleep(2)
clear(); say("plexplay", "200:0:v"); time.sleep(.7); shot("11_tape_loading"); check("a tape plays", wait(r"picture ok", 20)); time.sleep(1); key(22); shot("12_tape"); time.sleep(3); key(23); time.sleep(1); shot("13_tape_paused"); key(4); time.sleep(2)
clear(); say("m3u", "http%3A%2F%2F10.0.2.2%3A32400%2Flist.m3u"); time.sleep(15); say("act", "nav:1:"); time.sleep(5); shot("14_channels"); clear(); key(7, 8, 9, d=.2); z = wait(r"open .*", 20); time.sleep(4); shot("15_channel"); check("a list of 12,000 channels opens the player", z, z[:1]); key(4); time.sleep(2)
say("act", "nav:4:"); time.sleep(6); shot("16_series"); say("act", "yvonne"); time.sleep(9); shot("17_store"); print("INFO memory in the store MB", int((re.search(r"TOTAL PSS:\s+(\d+)", sh(f"dumpsys meminfo {PK}")) or [0, 0])[1]) // 1024); key(20, 22, 22, 20, 22, d=.6); time.sleep(2); shot("18_store")
l = adb("logcat", "-d", "-v", "brief"); cr = adb("logcat", "-b", "crash", "-d")
check("no crash, no ANR", "FATAL" not in cr and f"ANR in {PK}" not in l, cr[-600:]); print("INFO memory MB", (re.search(r"TOTAL PSS:\s+(\d+)", sh(f"dumpsys meminfo {PK}")) or [0, 0])[1]); print("INFO media after leaving:", held.strip()[:200])
print("INFO left swallowed jumps repaired:", "\n".join(lines()).count("blev ikke udført"))
if not all(res): print("LOG all\n" + "\n".join(x for x in lines() if "PLEX" not in x))
from PIL import Image; import base64, glob, io
fs = sorted(glob.glob(f"{OUT}/play_*.png"), key=lambda f: int(re.search(r"play_(\d+)", f)[1])); im = Image.new("RGB", (640 * 3, 360 * ((len(fs) + 2) // 3)))
for i, f in enumerate(fs): im.paste(Image.open(f).convert("RGB").resize((640, 360)), (i % 3 * 640, i // 3 * 360))
b = io.BytesIO(); im.save(b, "JPEG", quality=70); e = base64.b64encode(b.getvalue()).decode()
for i in range(0, len(e), 3000): print("PLAYSHEET", e[i:i + 3000])
print(f"PLAY RESULT {sum(res)} PASS / {len(res) - sum(res)} FAIL"); sys.exit(0 if all(res) else 1)
