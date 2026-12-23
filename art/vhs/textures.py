"""Handwritten paper labels for the decorative home tapes (SIL Open Font fonts Caveat and Permanent Marker from @fontsource)."""
import sys, os, random
from PIL import Image, ImageDraw, ImageFont, ImageFilter
F, O = sys.argv[1], sys.argv[2]; os.makedirs(O, exist_ok=True); R = random.Random(4)
def paper(w, h, line=True, tone=None):
    c = tone or R.choice([(236, 226, 203), (240, 234, 218), (229, 214, 186), (232, 228, 220)]); im = Image.new('RGB', (w, h), c)
    n = Image.effect_noise((w, h), 26).filter(ImageFilter.GaussianBlur(1)); im = Image.blend(im, Image.merge('RGB', (n,) * 3), .06)
    e = Image.new('L', (w, h), 0); ImageDraw.Draw(e).rectangle((10, 10, w - 10, h - 10), fill=255); e = e.filter(ImageFilter.GaussianBlur(16)); return Image.composite(im, Image.new('RGB', (w, h), (186, 160, 120)), e)
def write(im, t, box, font, col, ang=0):
    x0, y0, x1, y1 = box; s = 400
    while s > 10:
        f = ImageFont.truetype(f'{F}/{font}.ttf', s); b = f.getbbox(t)
        if b[2] - b[0] <= x1 - x0 and b[3] - b[1] <= y1 - y0: break
        s -= 4
    l = Image.new('RGBA', im.size, (*col, 0)); ImageDraw.Draw(l).text(((x0 + x1) / 2, (y0 + y1) / 2), t, font=f, fill=(*col, 235), anchor='mm'); l = l.rotate(ang, Image.BICUBIC); im.paste(l, (0, 0), l)
T = ['Jul 1989', 'Skagen · sommer 91', 'Fødselsdag 7 år', 'Fodbold · 2. halvleg', 'Bryllup 1992', 'Natfilm', 'Tegnefilm', 'Musik · blandet', 'Bornholm 88', 'Far 50 år', 'Må ikke slettes!', 'Nytår 90/91']
INK = [(28, 34, 78), (26, 26, 28), (120, 26, 22)]
for i, t in enumerate(T):
    im = paper(1420, 190); d = ImageDraw.Draw(im); d.rectangle((0, 0, 1420, 18), fill=R.choice([(178, 52, 40), (40, 84, 132), (54, 110, 84), (196, 142, 44)])); d.text((1390, 160), f'E-{R.choice([120, 180, 240])}', font=ImageFont.truetype(f'{F}/oswald.ttf', 34), fill=(90, 80, 70), anchor='rm')
    write(im, t, (60, 34, 1200, 170), R.choice(['caveat', 'permanent-marker']), R.choice(INK), R.uniform(-.6, .6)); im.rotate(-90, expand=True).save(f'{O}/spine{i}.png')
for i, t in enumerate(['Sommerferie', 'Familien 1990', 'Blandet']):
    im = paper(1480, 880); d = ImageDraw.Draw(im); d.rectangle((0, 0, 1480, 90), fill=[(178, 52, 40), (40, 84, 132), (54, 110, 84)][i])
    for y in (430, 600, 770): d.line((90, y, 1390, y), fill=(170, 150, 120), width=4)
    write(im, t, (120, 250, 1360, 440), 'caveat', INK[0], .8); write(im, ['Klitmøller', 'Vesterbro', 'side 2'][i], (120, 470, 1000, 610), 'caveat', INK[0], -.5); im.save(f'{O}/face{i}.png')
for i, t in ((1, 'UDLEJET'), (2, 'RETUR')):
    im = paper(1140, 750, tone=(238, 226, 196)); d = ImageDraw.Draw(im); f = ImageFont.truetype(f'{F}/oswald.ttf', 62)
    d.text((570, 90), 'YVONNES VIDEO', font=f, fill=(70, 50, 36), anchor='mm'); d.line((70, 150, 1070, 150), fill=(120, 90, 60), width=5)
    write(im, t, (110, 210, 1030, 520), 'permanent-marker', (150, 30, 24), 2.5); d.text((570, 650), 'Husk at spole tilbage', font=ImageFont.truetype(f'{F}/caveat.ttf', 84), fill=(28, 34, 78), anchor='mm'); im.save(f'{O}/slip{i}.png')
