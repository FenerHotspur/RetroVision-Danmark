"""Turns the renders into the files the app and the web page use.  python3 make.py <render dir> <repo>
A white and a black render of the same object give one picture that is laid over the artwork: colour = black render (gloss, plastic,
shadow), alpha = 1 - (white - black), so any cover underneath gets the light, wear and reflections of the real object."""
import sys, json, os, re, numpy as np, cv2
R, REPO = sys.argv[1], sys.argv[2]; A = REPO + '/app/src/main/res/drawable-nodpi/'; D = REPO + '/docs/vhs/'; os.makedirs(D, exist_ok=True)
def rd(n): return cv2.imread(f'{R}/{n}.png', cv2.IMREAD_UNCHANGED).astype(np.float32) / 65535
def over(n):
    w, b = rd(n + '_w'), rd(n + '_b'); a = b[..., 3:]; wp, bp = w[..., :3] * a, b[..., :3] * a             # straight -> premultiplied
    d = (wp - bp).mean(2, keepdims=True); on = np.clip(d / .3, 0, 1); k = np.clip(d / np.percentile(d[d > .3], 80), 0, 1)
    bp = bp * (1 - .50 * on)                                              # printed parts: half the haze, so the artwork keeps its colours
    al = np.clip(np.maximum(a - k, bp.max(2, keepdims=True)), 0, 1)
    al[al < .004] = 0; return np.dstack([np.where(al > 0, bp / np.maximum(al, 1e-4), 0), al])
def size(i, w): h = round(i.shape[0] * w / i.shape[1]); p = i.copy(); p[..., :3] *= p[..., 3:]; p = cv2.resize(p, (w, h), interpolation=cv2.INTER_AREA); p[..., :3] /= np.maximum(p[..., 3:], 1e-4); return p
def save(i, path, q): cv2.imwrite(path, (np.clip(i, 0, 1) * 255 + .5).astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, q]); print(os.path.basename(path), i.shape[1], 'x', i.shape[0], os.path.getsize(path) // 1024, 'KB')
def both(i, n, aw, dw, q=86): save(size(i, aw), f'{A}vhs_{n}.webp', q); save(size(i, dw), f'{D}{n}.webp', q)
quads = {}
for n, aw, dw in [('hero', 1640, 1640)] + [(f'case{i}', 264, 396) for i in range(4)]:
    if not os.path.exists(f'{R}/{n}_b.png'): continue
    o = over(n)
    if n == 'hero':                                                       # the shadow runs out softly instead of ending at the picture's edge
        y, x = np.mgrid[0:o.shape[0], 0:o.shape[1]]; x = x / o.shape[1]; y = y / o.shape[0]
        o[..., 3] *= np.clip(x / .105, 0, 1) ** 1.5 * np.clip((1 - x) / .066, 0, 1) ** 1.5 * np.clip((1 - y) / .10, 0, 1) ** 1.2
    both(o, n, aw, dw); quads[n] = json.load(open(f'{R}/{n}_w.json'))
if os.path.exists(f'{R}/tape_b.png'): save(size(over('tape'), 1280), f'{A}vhs_tape.webp', 86); quads['tape'] = json.load(open(f'{R}/tape_w.json'))
for i in range(3): both(rd(f'stack{i}'), f'stack{i}', 380, 570); both(rd(f'empty{i}'), f'empty{i}', 220, 330)
room = rd('room'); h = room.shape[0]; f = np.clip(np.arange(h) / (h * .085), 0, 1)[:, None] ** 1.5; room[..., 3] *= f             # the counter fades into the wall
both(room, 'room', 1920, 3840, 84)
for n, a, b in (('counter', 0, 90), ('back', 92, 236), ('board', 236, 274)): save(size(room[round(a * h / 520):round(b * h / 520)], 2560), f'{D}{n}.webp', 84)
os.remove(D + 'room.webp')
if os.path.exists(f'{R}/edge_b.png'): save(size(over('edge'), 120), f'{A}vhs_edge.webp', 90); quads['edge'] = json.load(open(f'{R}/edge_w.json'))
if os.path.exists(f'{R}/hub.png'): save(size(rd('hub'), 216), f'{A}vhs_hub.webp', 90)
# the numbers go straight into the code that uses them
def flat(q): return ', '.join(f'{v}f' for v in q)
J = REPO + '/app/src/main/java/dk/sefblood/retrovision/VhsArt.java'; s = open(J).read()
for tag, v in (('CASE', quads['case0']['cover']), ('COVER', quads['hero']['cover']), ('SPINE', quads['hero']['spine']), ('LABEL', quads['hero']['label']), ('TAPE', quads['tape']['label']), ('EDGE', quads['edge']['spine'])): s = re.sub(r'\{/\*' + tag + r'\*/[^}]*\}', '{/*' + tag + '*/' + flat(v) + '}', s)
open(J, 'w').write(s)
W = REPO + '/docs/cinema.js'; s = open(W).read(); s = re.sub(r'Q=/\*QUADS\*/.*?;\n', lambda m: 'Q=/*QUADS*/' + json.dumps({k: quads[k] for k in ('hero', 'case0')}, separators=(',', ':')) + ';\n', s, count=1); open(W, 'w').write(s)
json.dump(quads, open(os.path.dirname(os.path.abspath(__file__)) + '/quads.json', 'w'), indent=0); print(json.dumps(quads))
