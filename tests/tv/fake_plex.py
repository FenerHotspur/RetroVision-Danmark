#!/usr/bin/env python3
"""A made-up Plex server for the emulator test: one series (3 episodes), one film, a 12,000-channel playlist. No real data, no real server.
usage: fake_plex.py <video.mp4> <port>. Every request goes to requests.log; /ctl?down=N cuts all video for N seconds."""
import http.server, io, json, os, re, socketserver, sys, threading, time
from urllib.parse import urlparse, parse_qs
VIDEO, PORT = sys.argv[1], int(sys.argv[2]); SIZE = os.path.getsize(VIDEO); DUR = int(float(os.environ["DUR"]) * 1000)
down = 0.0; lock = threading.Lock(); LOG = open("requests.log", "a", buffering=1)
def jpg(w, h, text):
    from PIL import Image, ImageDraw
    im = Image.new("RGB", (w, h), (40 + hash(text) % 120, 60, 110)); ImageDraw.Draw(im).text((10, h // 2), text, fill="white", font_size=max(14, h // 8)); b = io.BytesIO(); im.save(b, "JPEG"); return b.getvalue()
def media(i): return [{"videoCodec": "h264", "audioCodec": "aac", "Part": [{"id": i, "key": f"/library/parts/{i}/file.mp4", "indexes": "sd", "Stream": [{"streamType": 3, "key": f"/library/streams/{i}", "languageCode": "dan", "displayTitle": "Dansk (SRT)"}]}]}]
def ep(n):
    m = {"ratingKey": str(100 + n), "type": "episode", "title": f"Afsnit {n}", "grandparentTitle": "Prøveserien", "grandparentRatingKey": "100", "parentIndex": 1, "index": n, "duration": DUR, "thumb": f"/t/{n}", "grandparentThumb": "/t/s", "art": "/t/a", "Media": media(100 + n)}
    if n == 1: m["viewCount"] = 1
    if n == 3: m["Marker"] = [{"type": "intro", "startTimeOffset": 2000, "endTimeOffset": 90000}]
    return m
FILM = {"ratingKey": "200", "type": "movie", "title": "En meget lang filmtitel der ikke kan være på en enkelt linje i afspilleren, ligegyldigt hvor bredt fjernsynet er", "year": 1987, "duration": DUR, "thumb": "/t/f", "art": "/t/a", "Genre": [{"tag": "Drama"}], "Media": media(200)}
SHOW = {"ratingKey": "100", "type": "show", "title": "Prøveserien", "year": 2020, "leafCount": 3, "viewedLeafCount": 1, "thumb": "/t/s", "art": "/t/a"}
class H(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self, *a): pass
    def out(self, b, t="application/json"):
        if isinstance(b, (dict, list)): b = json.dumps({"MediaContainer": b}).encode()
        self.send_response(200); self.send_header("Content-Type", t); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        global down
        u = urlparse(self.path); p, q = u.path, parse_qs(u.query)
        LOG.write(f"{time.time():.1f} {re.sub('X-Plex-Token=[^&]*', '', self.path)[:200]} {self.headers.get('Range', '')}\n")
        try:
            if p == "/ctl": down = time.time() + float(q["down"][0]); return self.out(b"ok", "text/plain")
            if p == "/list.m3u": return self.out(("#EXTM3U\n" + "".join(f'#EXTINF:-1 group-title="Gruppe {i % 40}",Kanal nummer {i} med et navn\nhttp://10.0.2.2:{PORT}/live/{i}.mp4\n' for i in range(1, 12001))).encode(), "audio/x-mpegurl")
            if "/file.mp4" in p or p.startswith("/live/"): return self.video()
            if p == "/library/sections": return self.out({"Directory": [{"key": "1", "type": "movie", "title": "Film"}, {"key": "2", "type": "show", "title": "Serier"}]})
            if p.startswith("/library/streams/"): return self.out("1\n00:00:01,000 --> 00:30:00,000\nRødgrød med fløde på en ø, skrevet i Windows-1252\n".encode("cp1252"), "text/plain")
            if "/indexes/sd/" in p: return self.out(jpg(320, 180, p.rsplit("/", 1)[1]), "image/jpeg")
            if p.startswith("/photo/"): return self.out(jpg(480, 270 if q.get("height", ["0"])[0] < "4" else 700, q.get("url", ["?"])[0]), "image/jpeg")
            if p.endswith("/allLeaves"): return self.out({"Metadata": [ep(1), ep(2), ep(3)]})
            m = re.match(r"/library/metadata/(\d+)$", p)
            if m: i = int(m[1]); return self.out({"Metadata": [SHOW if i == 100 else FILM if i == 200 else ep(i - 100)]})
            if p.startswith("/library/sections/1/") and ("all" in p or "recently" in p): return self.out({"Metadata": [FILM]})
            if p.startswith("/library/sections/2/") and ("all" in p or "recently" in p): return self.out({"Metadata": [SHOW]})
            return self.out({"Metadata": [], "Directory": []})
        except (BrokenPipeError, ConnectionResetError): pass
    def video(self):
        if time.time() < down: self.send_response(503); self.send_header("Content-Length", "0"); self.end_headers(); return
        m = re.match(r"bytes=(\d+)-(\d*)", self.headers.get("Range", "")); a = int(m[1]) if m else 0; b = int(m[2]) if m and m[2] else SIZE - 1
        self.send_response(206 if m else 200); self.send_header("Content-Type", "video/mp4"); self.send_header("Accept-Ranges", "bytes"); self.send_header("Content-Length", str(b - a + 1))
        if m: self.send_header("Content-Range", f"bytes {a}-{b}/{SIZE}")
        self.end_headers()
        with open(VIDEO, "rb") as f:
            f.seek(a); left = b - a + 1
            while left > 0:
                if time.time() < down: self.close_connection = True; self.connection.close(); return
                d = f.read(min(65536, left)); self.wfile.write(d); left -= len(d); time.sleep(0.03)     # ~2 MB/s, so the player can't keep the whole file
class S(socketserver.ThreadingMixIn, http.server.HTTPServer): daemon_threads = True; allow_reuse_address = True
S(("0.0.0.0", PORT), H).serve_forever()
