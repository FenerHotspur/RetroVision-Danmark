"""RetroVision's VHS objects, modelled and lit in Blender (Cycles). Original work: no film artwork, no logos, no AI pictures.
Real sizes in cm: cassette 18.7 x 10.3 x 2.5, rental case 12.4 x 20.3 x 3.0.
  pip install bpy ; python3 render.py <shot> <out.png> <width> <samples> [white|black]
Cover, spine and label are rendered once white and once black; make.py turns the pair into one overlay that shades and
glosses whatever the app puts underneath."""
import bpy, sys, math, json, random, os
from mathutils import Vector, Euler
from bpy_extras.object_utils import world_to_camera_view
SHOT, OUT, WID, SMP = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4]); PAPER = sys.argv[5] if len(sys.argv) > 5 else 'white'
T = os.environ.get('TEX', '/tmp/tex')
bpy.ops.wm.read_factory_settings(use_empty=True)
S = bpy.context.scene; S.render.engine = 'CYCLES'; C = S.cycles
C.samples = SMP; C.use_denoising = True; C.denoiser = 'OPENIMAGEDENOISE'; C.max_bounces = 6; C.caustics_reflective = C.caustics_refractive = False; C.sample_clamp_indirect = 4
S.view_settings.view_transform = 'Standard'; S.render.film_transparent = True; S.render.image_settings.color_mode = 'RGBA'; S.render.image_settings.color_depth = '16'
W = bpy.data.worlds.new('w'); S.world = W; W.use_nodes = True; W.node_tree.nodes['Background'].inputs[0].default_value = (.55, .62, .75, 1); W.node_tree.nodes['Background'].inputs[1].default_value = .10

def mat(name, col, rough=.4, spec=.5, coat=0, metal=0, bump=0, bscale=60, wear=0, trans=0, tex=None, emit=0):
    m = bpy.data.materials.new(name); m.use_nodes = True; N = m.node_tree.nodes; L = m.node_tree.links; b = N['Principled BSDF']
    b.inputs['Base Color'].default_value = (*col, 1); b.inputs['Roughness'].default_value = rough; b.inputs['Specular IOR Level'].default_value = spec
    b.inputs['Coat Weight'].default_value = coat; b.inputs['Coat Roughness'].default_value = .08; b.inputs['Metallic'].default_value = metal; b.inputs['Transmission Weight'].default_value = trans
    tc = N.new('ShaderNodeTexCoord')
    if tex:
        i = N.new('ShaderNodeTexImage'); i.image = bpy.data.images.load(tex); L.new(tc.outputs['UV'], i.inputs[0]); L.new(i.outputs[0], b.inputs['Base Color'])
    if emit: b.inputs['Emission Color'].default_value = (*col, 1); b.inputs['Emission Strength'].default_value = emit
    if bump:
        n = N.new('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = bscale; n.inputs['Detail'].default_value = 4; L.new(tc.outputs['Object'], n.inputs['Vector'])
        u = N.new('ShaderNodeBump'); u.inputs['Strength'].default_value = bump; u.inputs['Distance'].default_value = .02; L.new(n.outputs[0], u.inputs['Height']); L.new(u.outputs[0], b.inputs['Normal'])
        if coat: L.new(u.outputs[0], b.inputs['Coat Normal'])
    if wear:                                                            # finger marks (soft) and fine scratches (stretched) change the gloss
        a = N.new('ShaderNodeTexNoise'); a.inputs['Scale'].default_value = .55; a.inputs['Detail'].default_value = 6; L.new(tc.outputs['Object'], a.inputs['Vector'])
        mp = N.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value = (.6, 22, 22); mp.inputs['Rotation'].default_value = (.3, .5, .55); L.new(tc.outputs['Object'], mp.inputs[0])
        s = N.new('ShaderNodeTexNoise'); s.inputs['Scale'].default_value = 1.6; s.inputs['Detail'].default_value = 3; L.new(mp.outputs[0], s.inputs['Vector'])
        r = N.new('ShaderNodeMapRange'); r.inputs[1].default_value = .62; r.inputs[2].default_value = .74; r.inputs[3].default_value = 0; r.inputs[4].default_value = wear; L.new(s.outputs[0], r.inputs[0])
        r2 = N.new('ShaderNodeMapRange'); r2.inputs[1].default_value = .4; r2.inputs[2].default_value = .7; r2.inputs[3].default_value = rough - .06; r2.inputs[4].default_value = rough + wear * .7; L.new(a.outputs[0], r2.inputs[0])
        ad = N.new('ShaderNodeMath'); L.new(r.outputs[0], ad.inputs[0]); L.new(r2.outputs[0], ad.inputs[1]); L.new(ad.outputs[0], b.inputs['Roughness'])
    return m

v = (0.86,) * 3 if PAPER == 'white' else (0, 0, 0)
BLACK = mat('black', (.012, .012, .014), .36, .5, bump=.12, bscale=130, wear=.32)
BLACK2 = mat('black2', (.02, .02, .022), .55, .4, bump=.3, bscale=90)
COVER = mat('cover', v, .45, .45, coat=.55, bump=.05, bscale=.7, wear=.22)
SPINE = mat('spine', v, .45, .45, coat=.5, bump=.05, bscale=.8, wear=.22)
LABEL = mat('label', v, .82, .25, bump=.10, bscale=30)
TAPE = mat('tape', (.028, .017, .012), .22, .6, bump=.02, bscale=8)
HUB = mat('hub', (.78, .77, .72), .5, .4)
GLASS = bpy.data.materials.new('glass'); GLASS.use_nodes = True; _n = GLASS.node_tree.nodes; _l = GLASS.node_tree.links; _n.clear()   # thin clear window: light reaches the reels
_o = _n.new('ShaderNodeOutputMaterial'); _m = _n.new('ShaderNodeMixShader'); _t = _n.new('ShaderNodeBsdfTransparent'); _g = _n.new('ShaderNodeBsdfGlossy'); _w = _n.new('ShaderNodeLayerWeight')
_t.inputs[0].default_value = (.86, .88, .90, 1); _g.inputs['Roughness'].default_value = .07; _g.inputs[0].default_value = (.75, .8, .85, 1); _w.inputs[0].default_value = .16
_l.new(_w.outputs[0], _m.inputs[0]); _l.new(_t.outputs[0], _m.inputs[1]); _l.new(_g.outputs[0], _m.inputs[2]); _l.new(_m.outputs[0], _o.inputs[0])
STEEL = mat('steel', (.6, .6, .6), .3, .5, metal=1)

def add(o, m=None, parent=None):
    if m: o.data.materials.clear(); o.data.materials.append(m)
    if parent: o.parent = parent
    return o
def box(sx, sy, sz, loc, m, bev=.05, seg=3, parent=None):
    bpy.ops.mesh.primitive_cube_add(size=1, location=loc); o = bpy.context.object; o.scale = (sx, sy, sz); bpy.ops.object.transform_apply(location=False, scale=True)
    if bev: b = o.modifiers.new('b', 'BEVEL'); b.width = bev; b.segments = seg; b.limit_method = 'ANGLE'
    for f in o.data.polygons: f.use_smooth = True
    try: o.modifiers.new('wn', 'WEIGHTED_NORMAL')
    except Exception: pass
    return add(o, m, parent)
def cyl(r, d, loc, m, parent=None, rot=(math.pi / 2, 0, 0), n=96):
    bpy.ops.mesh.primitive_cylinder_add(radius=r, depth=d, location=loc, rotation=rot, vertices=n); o = bpy.context.object
    b = o.modifiers.new('b', 'BEVEL'); b.width = min(.03, r * .15); b.limit_method = 'ANGLE'; b.segments = 2
    for f in o.data.polygons: f.use_smooth = True
    return add(o, m, parent)
def cut(o, c):
    b = o.modifiers.new('c', 'BOOLEAN'); b.object = c; b.operation = 'DIFFERENCE'; b.solver = 'EXACT'; c.hide_render = True; c.display_type = 'WIRE'
    o.modifiers.move(len(o.modifiers) - 1, 0)
def quad(w, h, loc, m, parent=None):                                   # faces -Y, UV upright
    me = bpy.data.meshes.new('q'); me.from_pydata([(-w/2, 0, -h/2), (w/2, 0, -h/2), (w/2, 0, h/2), (-w/2, 0, h/2)], [], [(0, 1, 2, 3)])
    uv = me.uv_layers.new(); 
    for i, q in enumerate(((0, 0), (1, 0), (1, 1), (0, 1))): uv.data[i].uv = q
    o = bpy.data.objects.new('q', me); S.collection.objects.link(o); o.location = loc; me.materials.append(m)
    if parent: o.parent = parent
    return o
def empty(loc=(0, 0, 0), rot=(0, 0, 0)):
    e = bpy.data.objects.new('e', None); S.collection.objects.link(e); e.location = loc; e.rotation_euler = rot; return e

def cassette(root, full=.72, label=LABEL, reels=True):
    """Face towards -Y, 18.7 wide (X), 10.3 high (Z), centre at the root."""
    b = box(18.7, 2.5, 10.3, (0, 0, 0), BLACK, .14, 4, root)
    LW, LH = 7.7, 4.7; WX = 6.35; ww, wh = 4.1, 5.6; wz = .35
    for x in (-WX, WX):
        c = box(ww, 1.9, wh, (x, -.9, wz), None, .45, 5, root); cut(b, c)
        g = box(ww + .02, .08, wh + .02, (x, -1.17, wz), GLASS, 0, 1, root)
        for a, bb, cc, dd in ((ww + .5, .22, 0, wh/2 + .14), (ww + .5, .22, 0, -wh/2 - .14)): box(a, .07, bb, (x + cc, -1.27, wz + dd), BLACK, .03, 2, root)
    c = box(LW, .2, LH, (0, -1.25, wz), None, .1, 3, root); cut(b, c)
    lab = quad(LW - .3, LH - .3, (0, -1.158, wz), label, root)
    for s, x in ((-1, -4.6), (1, 4.6)):                                 # reels: brown tape pack, white hub with teeth
        r = 1.5 + 2.75 * (full if s < 0 else 1 - full)
        cyl(r, 1.25, (x, .05, wz), TAPE, root, n=160); cyl(1.32, 1.5, (x, .0, wz), HUB, root); 
        cyl(.86, 1.62, (x, -.02, wz), BLACK2, root)
        for k in range(6):
            t = k * math.pi / 3 + .3 * s; o = box(.2, 1.6, .34, (x + .76 * math.cos(t), -.03, wz + .76 * math.sin(t)), HUB, .04, 2, root); o.rotation_euler = (0, -t + math.pi/2, 0)
    for i in range(16):                                                 # grip ribs at both ends
        for x in (-9.02, 9.02): box(.36, .06, .13, (x, -1.26, -3.3 + i * .44), BLACK, .02, 1, root)
    box(17.6, .05, .06, (0, -1.27, -3.55), BLACK2, 0, 1, root); box(17.6, .05, .06, (0, -1.27, 4.75), BLACK2, 0, 1, root)   # flap line, top step
    for i in range(3): box(3.0 - i * .9, .05, .10, (0, -1.275, -4.05 - i * .22), BLACK, .02, 1, root)
    for x, z in ((-8.6, 4.6), (8.6, 4.6), (-8.6, -4.6), (8.6, -4.6), (0, -4.75)): cyl(.2, .06, (x, -1.25, z), BLACK2, root, n=24)
    box(18.2, 1.7, .05, (0, 0, 5.16), BLACK2, .02, 1, root)
    return lab
def case(root, cover=COVER, spine=SPINE, w=12.4, h=20.3, d=3.0):
    """Hard rental case with the printed insert behind clear film. Front towards -Y, spine towards -X, standing on z=0."""
    box(w, d, h, (0, 0, h / 2), BLACK, .22, 5, root)
    f = quad(w - .36, h - .36, (0, -d/2 - .012, h / 2), cover, root)
    s = quad(d - .5, h - .36, (-w/2 - .012, 0, h / 2), spine, root); s.rotation_euler = (0, 0, -math.pi / 2)
    return f, s
def light(kind, loc, tgt, size, power, col, sy=None):
    d = bpy.data.lights.new('l', 'AREA'); d.energy = power; d.color = col; d.size = size; d.shape = 'RECTANGLE'; d.size_y = sy or size
    o = bpy.data.objects.new('l', d); S.collection.objects.link(o); o.location = loc; o.rotation_euler = (Vector(tgt) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler(); return o
WARM, COOL = (1, .80, .58), (.70, .84, 1)
cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam')); S.collection.objects.link(cam); S.camera = cam; cam.data.clip_end = 5000
def look(loc, tgt): cam.location = loc; cam.rotation_euler = (Vector(tgt) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
def res(w, h): S.render.resolution_x = WID; S.render.resolution_y = round(WID * h / w)
def corners(o):
    bpy.context.view_layer.update(); out = []
    for i in (3, 2, 1, 0): p = world_to_camera_view(S, cam, o.matrix_world @ o.data.vertices[i].co); out += [round(p.x, 5), round(1 - p.y, 5)]
    return out                                                          # TL TR BR BL as parts of the picture
def ortho(w, h, pitch, tgt):
    cam.data.type = 'ORTHO'; cam.data.ortho_scale = max(w, h) if w >= h else h; d = 300
    look((tgt[0], tgt[1] - d * math.cos(pitch), tgt[2] + d * math.sin(pitch)), tgt); res(w, h)
info = {}

if SHOT == 'hero':
    a = empty((-6.0, 0, 0), (0, 0, math.radians(24))); f, s = case(a)
    e = empty((10.4, -2.6, 5.18), (math.radians(-12), 0, math.radians(-13))); lab = cassette(e)
    bpy.context.view_layer.update()
    low = min((o.matrix_world @ Vector(c)).z for o in e.children for c in o.bound_box if not o.hide_render); e.location.z -= low
    bpy.ops.mesh.primitive_plane_add(size=400); g = bpy.context.object; g.is_shadow_catcher = True
    cam.data.lens = 85; look((3, -78, 21), (3.0, 0, 9.1)); cam.data.sensor_width = 36; res(820, 520)
    cam.data.lens = 36 * 79 / 41.0
    light('k', (-26, -34, 46), (0, 0, 9), 22, 15500, WARM); light('f', (40, -46, 22), (4, 0, 8), 34, 5200, COOL); light('r', (22, 34, 34), (2, 0, 9), 26, 12500, WARM, 10)
    light('strip', (-30, -60, 40), (-6, 0, 12), 30, 4200, (1, .93, .85), 5)
    info = {'cover': corners(f), 'spine': corners(s), 'label': corners(lab)}
elif SHOT.startswith('case'):                                           # one tape on the shelf, from the front; case0..3 = different wear
    n = int(SHOT[4:]); a = empty((0, 0, 0)); f, s = case(a)
    for m in (COVER, BLACK):
        for nd in m.node_tree.nodes:
            if nd.type == 'MAPPING': nd.inputs['Rotation'].default_value = (.3 + n, .5 * n, .55 + 1.3 * n); nd.inputs['Location'].default_value = (n * 7, n * 3, n * 5)
    ortho(12.4, 20.3, 0, (0, 0, 10.15)); info = {'cover': corners(f)}
    light('k', (-10 + 5 * n, -26, 40), (0, 0, 12), 16, 7600, WARM); light('f', (22, -40, 12), (0, 0, 9), 26, 2300, COOL); light('s', (-14 + 7 * n, -30, 24), (1, 0, 13), 4, 2300, (1, .95, .9), 22)
elif SHOT.startswith('stack') or SHOT.startswith('empty'):
    n = int(SHOT[5:]); R = random.Random(n * 7 + 3)
    if SHOT[0] == 's':
        x = -10.55; k = 0; order = [('s', 4), ('c', 1)] if n % 2 == 0 else [('c', 1), ('s', 4)]
        for kind, cnt in order:
            for i in range(cnt):
                if kind == 's':
                    lm = mat(f'l{k}', (.9, .86, .76), .8, .2, tex=f'{T}/spine{n * 4 + i}.png', bump=.1, bscale=30); w = 2.5
                    e = empty((x + w / 2, 0, 0)); hh = 18.7 if (n + i) % 3 else 19.6
                    if hh > 19: box(2.6, 11, 19.6, (0, 0, 9.8), mat(f'sl{k}', R.choice([(.20, .02, .02), (.02, .05, .16), (.02, .10, .08), (.26, .13, .02)]), .5, .4, coat=.2, wear=.25, bump=.06, bscale=30), .06, 2, e)
                    else:
                        box(2.46, 10.3, 18.7, (0, 0, 9.35), BLACK, .13, 3, e)
                        for z in (1.0, 1.3, 1.6, 17.1, 17.4, 17.7): box(2.0, .06, .12, (0, -5.16, z), BLACK2, .02, 1, e)
                    quad(1.9, 14.2, (0, (-5.51 if hh > 19 else -5.165), 9.5), lm, e); e.rotation_euler = (0, math.radians(R.uniform(-.5, .5)), 0); x += w + .1; k += 1
                else:
                    e = empty((x + 5.2, .2, 9.35), (0, math.radians(90), 0)); cassette(e, .3 + .2 * n, mat('lb', (.9, .86, .76), .8, .2, tex=f'{T}/face{n}.png', bump=.1, bscale=30)); x += 10.55
        ortho(21.1, 20.3, 0, (0, 0, 10.15))
    else:
        a = empty(); box(12.4, 3, 20.3, (0, 0, 10.15), BLACK, .3, 5, a)
        box(11.2, .12, 18.9, (0, -1.5, 10.15), BLACK, .25, 4, a); box(10.4, .1, 17.9, (0, -1.56, 10.15), BLACK2, .2, 3, a)
        for i in range(9): box(10.0, .08, .10, (0, -1.6, 2.0 + i * .28), BLACK, .02, 1, a)
        if n: e = quad(7.6, 5.0, (.1, -1.66, 11.5), mat('slip', (.9, .86, .76), .85, .2, tex=f'{T}/slip{n}.png', bump=.1, bscale=20), a); e.rotation_euler = (0, math.radians([0, 5, -4][n]), 0)
        ortho(12.4, 20.3, 0, (0, 0, 10.15))
    light('k', (-8, -30, 42), (0, 0, 12), 18, 9000, WARM); light('f', (26, -40, 12), (0, 0, 9), 26, 3000, COOL); light('s', (6, -36, 26), (1, 0, 12), 5, 2600, (1, .95, .9), 24)
elif SHOT == 'tape':                                                    # the whole cassette, lying in front of the viewer (rewind picture)
    e = empty(); lab = cassette(e); ortho(20, 11.6, 0, (0, 0, 0)); info = {'label': corners(lab)}
    light('k', (-14, -30, 30), (0, 0, 0), 20, 9000, WARM); light('f', (26, -36, -4), (0, 0, 0), 26, 3400, COOL); light('s', (3, -40, 18), (0, 0, 0), 30, 3000, (1, .95, .9), 4)
elif SHOT == 'edge':                                                    # a case seen from its spine
    a = empty((0, 0, 0), (0, 0, math.radians(90))); f, sp = case(a, d=3.9); ortho(3.9, 20.3, 0, (0, 0, 10.15)); info = {'spine': corners(sp)}
    light('k', (-8, -30, 42), (0, 0, 12), 18, 7600, WARM); light('f', (26, -40, 12), (0, 0, 9), 26, 2300, COOL); light('s', (4, -34, 24), (0, 0, 12), 3, 2300, (1, .95, .9), 22)
elif SHOT == 'hub':                                                     # one reel hub, for the turning reels
    a = empty(); cyl(1.32, 1.5, (0, 0, 0), HUB, a); cyl(.86, 1.62, (0, -.02, 0), BLACK2, a)
    for k in range(6): t = k * math.pi / 3; o = box(.2, 1.6, .34, (.76 * math.cos(t), -.03, .76 * math.sin(t)), HUB, .04, 2, a); o.rotation_euler = (0, -t + math.pi/2, 0)
    ortho(2.7, 2.7, 0, (0, 0, 0)); light('k', (-6, -30, 24), (0, 0, 0), 20, 6500, WARM); light('f', (20, -36, 0), (0, 0, 0), 26, 3000, COOL)
elif SHOT == 'room':                                                    # counter and shelves; 7.2 px of the 1920 layout = 1 cm
    P = 7.2; th = math.radians(8); wood = mat('wood', (.2, .1, .05), .42, .4, coat=.12); N = wood.node_tree.nodes; L = wood.node_tree.links; b = N['Principled BSDF']
    tc = N.new('ShaderNodeTexCoord'); mp = N.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value = (.045, 1.3, 1.3); L.new(tc.outputs['Object'], mp.inputs[0])
    n1 = N.new('ShaderNodeTexNoise'); n1.inputs['Scale'].default_value = 1.1; n1.inputs['Detail'].default_value = 9; n1.inputs['Distortion'].default_value = .6; L.new(mp.outputs[0], n1.inputs['Vector'])
    m2 = N.new('ShaderNodeMapping'); m2.inputs['Scale'].default_value = (.5, 16, 16); L.new(tc.outputs['Object'], m2.inputs[0]); n2 = N.new('ShaderNodeTexNoise'); n2.inputs['Scale'].default_value = 1.4; n2.inputs['Detail'].default_value = 5; L.new(m2.outputs[0], n2.inputs['Vector'])
    ra = N.new('ShaderNodeValToRGB'); el = ra.color_ramp.elements; el[0].position = .3; el[0].color = (.10, .042, .018, 1); el[1].position = .7; el[1].color = (.44, .225, .10, 1); L.new(n1.outputs[0], ra.inputs[0])
    mi = N.new('ShaderNodeMix'); mi.data_type = 'RGBA'; mi.blend_type = 'MULTIPLY'; mi.inputs[0].default_value = .55; L.new(ra.outputs[0], mi.inputs[6]); L.new(n2.outputs[0], mi.inputs[7]); L.new(mi.outputs[2], b.inputs['Base Color'])
    bu = N.new('ShaderNodeBump'); bu.inputs['Strength'].default_value = .25; bu.inputs['Distance'].default_value = .05; L.new(n2.outputs[0], bu.inputs['Height']); L.new(bu.outputs[0], b.inputs['Normal'])
    back = mat('back', (.060, .034, .021), .6, .25, bump=.2, bscale=6)
    zz = lambda y: (820 - y) / P / math.cos(th)                          # height of a front edge that lands on layout line y
    WX = 300; D = 17
    box(WX, 52, zz(612) - zz(650), (0, 26, (zz(612) + zz(650)) / 2), wood, .22, 4)
    for y in (813, 995): box(WX, D, 20 / P, (0, D / 2, zz(y) - 10 / P), wood, .16, 3)
    box(WX, .6, 80, (0, D + .3, zz(820)), back, 0)
    for y0, pw in ((650, 1), (833, 1), (1015, 1)):                      # warm light strips under the boards
        for i in range(7): l = light('w', (-126 + 42 * i, 11.5, zz(y0) - .5), (-126 + 42 * i, 16.5, zz(y0) - 9), 30, 2600 * pw, (1, .70, .40), 1.2)
    light('top', (-60, -90, 110), (-20, 0, 0), 90, 125000, WARM); light('fr', (90, -160, 30), (0, 0, -10), 120, 26000, (1, .88, .74))
    ortho(1920 / P, 520 / P, th, (0, 0, 0))
S.render.filepath = OUT; bpy.ops.render.render(write_still=True)
if info: json.dump(info, open(OUT.rsplit('.', 1)[0] + '.json', 'w'))
