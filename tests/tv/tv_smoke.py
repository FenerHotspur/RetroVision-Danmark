#!/usr/bin/env python3
"""Remote-control smoke test on an Android TV emulator. usage: tv_smoke.py <apk> <package> <activity> <out dir>
Proves behaviour (starts, survives keys / offline / background, BACK works), not the speed of a real TV.
Never run it on the owner's TV: it reinstalls the app and clears nothing it did not create itself."""
import os, random, re, subprocess, sys, time
APK, PK, ACT, OUT = sys.argv[1:5]; os.makedirs(OUT, exist_ok=True); res = []
def run(a, t=120):
    try: return subprocess.run(a, capture_output=True, text=True, timeout=t, errors="replace").stdout
    except subprocess.TimeoutExpired: return "TIMEOUT"
def adb(*a, t=120): return run(["adb", *a], t)
def sh(c, t=60): return adb("shell", c, t=t)
def keys(ks, d=.12):
    for k in ks: sh(f"input keyevent {k}"); time.sleep(d)
def pid(): return sh(f"pidof {PK}").strip()
def focus():
    m = re.search(r"mCurrentFocus=.*? (\S+)}", sh("dumpsys window")); return m.group(1) if m else "none"
def shot(n):
    p = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    open(f"{OUT}/{n}.png", "wb").write(p); return p
def sheet():
    """Small contact sheet in the log, so results can be read without downloading the artifact."""
    try:
        from PIL import Image
        import base64, glob, io
        fs = sorted(glob.glob(f"{OUT}/*.png")); W, H = 480, 270; im = Image.new("RGB", (W * 4, H * ((len(fs) + 3) // 4)))
        for i, f in enumerate(fs):
            try: im.paste(Image.open(f).convert("RGB").resize((W, H)), (i % 4 * W, i // 4 * H))
            except Exception as e: print("SHEET skip", f, e)
        b = io.BytesIO(); im.save(b, "JPEG", quality=62); d = base64.b64encode(b.getvalue()).decode()
        print("SHEET files", " ".join(os.path.basename(f) for f in fs))
        for i in range(0, len(d), 3000): print("SHEETDATA", d[i:i + 3000])
    except ImportError: print("SHEET no Pillow")
def pss():
    m = re.search(r"TOTAL PSS:\s+(\d+)", sh(f"dumpsys meminfo {PK}")); return int(m.group(1)) // 1024 if m else -1
def wv():
    ps = [x for x in sh('dumpsys meminfo').split('\n') if 'sandboxed_process' in x]; return ' | '.join(x.strip()[:90] for x in ps[:2])
def start(): sh(f"am start -n {PK}/{ACT}"); time.sleep(5)
def check(n, ok, info=""): res.append(bool(ok)); print("PASS" if ok else "FAIL", n, info, flush=True)
def info(*a): print("INFO", *a, flush=True)
def crashes():
    l = adb("logcat", "-d", "-v", "brief"); return l.count("FATAL EXCEPTION") + l.count(f"ANR in {PK}") + l.count("Render process's crash"), l

adb("uninstall", PK); for _ in range(3):                      # a cold emulator can hang on the first install
    r = adb("install", "-r", APK, t=240)
    if "Success" in r: break
    info("install retry", r.strip()[-80:]); time.sleep(20)
check("install", "Success" in r, r.strip()[-80:])
if "Success" not in r: print("RESULT not run: the app could not be installed"); sys.exit(1)
info("webview", sh("dumpsys webviewupdate | grep 'Current WebView'").strip()); adb("logcat", "-c")
cold = []
for _ in range(5):
    sh(f"am force-stop {PK}"); time.sleep(1); m = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {PK}/{ACT}")); cold.append(int(m.group(1)) if m else -1); time.sleep(3)
check("cold start x5", min(cold) > 0, f"ms={cold}"); time.sleep(6); shot("1_start")
check("running after start", pid() != "", focus()); info("memory MB after start", pss())
if not pid(): start()
p0 = pid(); random.seed(11); m0 = pss()
for i in range(8):
    keys(random.choices([19, 20, 21, 22, 23, 82, 4], weights=[3, 5, 3, 5, 2, 1, 1], k=30))
    if i % 2: shot(f"2_keys{i}")
    if not focus().startswith(PK): info("left the app after round", i, focus()); start()
n, log = crashes(); check("240 random remote keys: same process, no crash", p0 != "" and pid() == p0 and n == 0, f"pid {p0}->{pid()} crashes={n} mem {m0}->{pss()} MB")
sh(f"am force-stop {PK}"); start(); time.sleep(3)
left = -1
for i in range(1, 9):
    keys([4], 1.5)
    if not focus().startswith(PK): left = i; break
info("BACK presses to leave from the start screen:", left)
start(); p1 = pid()
for _ in range(5): sh("input keyevent 3"); time.sleep(1.5); start()
check("5x HOME and back: process survives", p1 != "" and pid() == p1 and focus().startswith(PK), f"{p1}->{pid()} {focus()}"); shot("3_resume")
sh("svc wifi disable; svc data disable; cmd connectivity airplane-mode enable"); time.sleep(3); info("ping while offline:", "blocked" if "bytes from" not in sh("ping -c1 -W2 8.8.8.8") else "STILL ONLINE"); sh(f"am force-stop {PK}"); start(); time.sleep(20); shot("4_offline")
keys([20, 22, 23, 20, 20, 23, 4, 22, 23], .6); time.sleep(3); shot("5_offline_keys"); n2, log = crashes()
check("offline start and keys: no crash", pid() != "" and n2 == n, f"crashes={n2 - n}")
sh("cmd connectivity airplane-mode disable; svc wifi enable; svc data enable"); time.sleep(12); check("alive after the network is back", pid() != "" and focus().startswith(PK), focus()); shot("6_online_again")
info("memory MB at the end", pss(), "web renderer:", wv())
_, log = crashes(); open(f"{OUT}/logcat.txt", "w").write(log)
for l in [x for x in adb('logcat','-d','-b','all','-v','time').split('\n') if PK in x and re.search(r'Killing|am_kill|am_proc_died|has died|am_crash|am_anr|Force stopping|wm_finish',x)][-25:]: info('LIFE', l[:190])
for l in [x for x in log.split("\n") if "FATAL" in x or "ANR in" in x or ("AndroidRuntime" in x and "at " in x)][:15]: info(l[:180])
sheet(); print(f"RESULT {sum(res)} PASS / {len(res) - sum(res)} FAIL"); sys.exit(0 if all(res) else 1)
