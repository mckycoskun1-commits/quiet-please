import math
import re
import subprocess
import sys
from pathlib import Path

import numpy as np
import soundfile as sf
from PIL import Image, ImageDraw, ImageFilter

repo = Path(__file__).resolve().parents[2]
raw_dir = Path(sys.argv[1]).resolve()
raw = raw_dir / "raw.mp4"
music = repo / "promo" / "music" / "Club Love - Everet Almond.mp3"
beats_file = repo / "promo" / "music" / "scan" / "Club Love - Everet Almond - beats.txt"
sfx_dir = repo / "promo" / "sfx" / "files"
icon_file = repo / "art" / "quietplease-icon.png"
out = raw_dir
preview = "--preview" in sys.argv
VERTICAL = "--vertical" in sys.argv
TAG = "2.4-9x16" if VERTICAL else "2.4"

SR = 48000
W, H = 1920, 1080
VW, VH = 1080, 1920
FPS = 60
FIRST_SONG_BAR = 52
ACCENT = "&H7DE35B&"
WHITE = "&HFFFFFF&"

beats = np.loadtxt(beats_file)
song_bars = beats[::4]
BAR = float(np.mean(np.diff(beats))) * 4
BEAT = BAR / 4
TOTAL_BARS = 15 if VERTICAL else 19
song_map = {i: FIRST_SONG_BAR + i for i in range(TOTAL_BARS)}
song_map[3] = 66
if VERTICAL:
    song_map.update({13: 69, 14: 70})
TOTAL = TOTAL_BARS * BAR
NFRAMES = int(round(TOTAL * FPS))

marks = {}
for line in (raw_dir / "marks.txt").read_text().splitlines():
    p = line.split()
    marks.setdefault(p[0], int(p[1]))


def bt(bar, beat=0.0):
    return bar * BAR + beat * BEAT


def fr(t):
    return int(round(t * FPS))


def find_cue():
    log = subprocess.run(["ffmpeg", "-hide_banner", "-t", "8", "-i", str(raw), "-vf",
                          "scale=64:36,signalstats,metadata=print:key=lavfi.signalstats.YAVG", "-an", "-f", "null", "-"],
                         capture_output=True, text=True).stderr
    t = 0.0
    for line in log.splitlines():
        m = re.search(r"pts_time:([0-9.]+)", line)
        if m:
            t = float(m.group(1))
            continue
        m = re.search(r"YAVG=([0-9.]+)", line)
        if m and float(m.group(1)) > 225:
            return t
    raise SystemExit("cue flash not found")


CUE = find_cue()


def src_t(ms):
    return CUE + (ms - marks["cue1"]) / 1000


class Seg:
    def __init__(self, ms, speed, n):
        self.n = n
        self.left = n
        self.last = None
        self.p = subprocess.Popen(["ffmpeg", "-v", "error", "-ss", f"{src_t(ms):.3f}", "-i", str(raw), "-an", "-vf",
                                   f"setpts=(PTS-STARTPTS)/{speed},fps={FPS}", "-frames:v", str(n),
                                   "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], stdout=subprocess.PIPE)

    def next(self):
        if self.left > 0:
            self.left -= 1
            buf = self.p.stdout.read(W * H * 3)
            if len(buf) == W * H * 3:
                self.last = Image.frombuffer("RGB", (W, H), buf, "raw", "RGB", 0, 1).copy()
        if self.left == 0 and self.p.poll() is None:
            self.p.stdout.close()
            self.p.wait()
        return self.last


def still(ms):
    return Seg(ms, 1, 1).next()


def ease(u):
    u = min(1.0, max(0.0, u))
    return 1 - (1 - u) ** 3


def smooth(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def cam(img, cx, cy, z):
    w, h = W / z, H / z
    if w >= W:
        return img.copy()
    x0 = min(max(cx - w / 2, 0), W - w)
    y0 = min(max(cy - h / 2, 0), H - h)
    return img.resize((W, H), Image.BICUBIC, box=(x0, y0, x0 + w, y0 + h))


def cam_box(cx, cy, z):
    w, h = W / z, H / z
    x0 = min(max(cx - w / 2, 0), W - w)
    y0 = min(max(cy - h / 2, 0), H - h)
    return x0, y0, z


def to_screen(px, py, cx, cy, z):
    x0, y0, z = cam_box(cx, cy, z)
    return (px - x0) * z, (py - y0) * z


def rgb_split(img, dx):
    a = np.asarray(img).copy()
    a[:, :, 0] = np.roll(a[:, :, 0], dx, axis=1)
    a[:, :, 2] = np.roll(a[:, :, 2], -dx, axis=1)
    return Image.fromarray(a)


def hblur(img, spread, copies=6):
    a = np.asarray(img).astype(np.uint16)
    acc = np.zeros_like(a)
    for k in range(copies):
        acc += np.roll(a, int((k - (copies - 1) / 2) * spread / copies), axis=1)
    return Image.fromarray((acc // copies).astype(np.uint8))


def velocity(img, u):
    k = 1 - min(1.0, max(0.0, u))
    if k <= 0:
        return img
    return rgb_split(hblur(img, 60 * k), int(16 * k))


def darken(img, f):
    return Image.eval(img, lambda v: int(v * f))


def card(img, size, border=3):
    c = img.resize(size, Image.LANCZOS)
    framed = Image.new("RGB", (size[0] + 2 * border, size[1] + 2 * border), (255, 255, 255))
    framed.paste(c, (border, border))
    return framed


def shadowed(framed, blur=16, off=(16, 22), alpha=150):
    pad = blur * 3
    w, h = framed.size
    canvas = Image.new("RGBA", (w + 2 * pad + abs(off[0]), h + 2 * pad + abs(off[1])), (0, 0, 0, 0))
    sh = Image.new("RGBA", (w, h), (0, 0, 0, alpha))
    canvas.paste(sh, (pad + off[0], pad + off[1]))
    canvas = canvas.filter(ImageFilter.GaussianBlur(blur))
    canvas.paste(framed.convert("RGBA"), (pad, pad))
    return canvas, (pad + w / 2, pad + h / 2)


def place(bg, rgba, anchor, center, angle=0.0, scale=1.0):
    im = rgba
    ax, ay = anchor
    if scale != 1.0:
        im = im.resize((max(1, int(im.width * scale)), max(1, int(im.height * scale))), Image.BICUBIC)
        ax, ay = ax * scale, ay * scale
    if angle:
        cxr, cyr = im.width / 2, im.height / 2
        im = im.rotate(angle, resample=Image.BICUBIC, expand=True)
        r = math.radians(angle)
        dx, dy = ax - cxr, ay - cyr
        rx = dx * math.cos(r) + dy * math.sin(r)
        ry = -dx * math.sin(r) + dy * math.cos(r)
        ax, ay = im.width / 2 + rx, im.height / 2 + ry
    bg.alpha_composite(im, (int(round(center[0] - ax)), int(round(center[1] - ay))))


def persp_coeffs(out_pts, in_pts):
    m = []
    for (x, y), (X, Y) in zip(out_pts, in_pts):
        m.append([x, y, 1, 0, 0, 0, -X * x, -X * y])
        m.append([0, 0, 0, x, y, 1, -Y * x, -Y * y])
    b = np.array(in_pts, dtype=float).reshape(8)
    return np.linalg.solve(np.array(m, dtype=float), b)


def tilt(img, bg, ax, ay, s):
    f = 2200.0
    pts = []
    ca, sa = math.cos(math.radians(ax)), math.sin(math.radians(ax))
    cb, sb = math.cos(math.radians(ay)), math.sin(math.radians(ay))
    for x, y in ((-W / 2, -H / 2), (W / 2, -H / 2), (W / 2, H / 2), (-W / 2, H / 2)):
        x, y = x * s, y * s
        y1, z1 = y * ca, y * sa
        x2, z2 = x * cb + z1 * sb, -x * sb + z1 * cb
        pts.append((W / 2 + f * x2 / (f + z2), H / 2 + f * y1 / (f + z2)))
    c = persp_coeffs(pts, [(0, 0), (W, 0), (W, H), (0, H)])
    warped = img.convert("RGBA").transform((W, H), Image.PERSPECTIVE, tuple(c), Image.BICUBIC, fillcolor=(0, 0, 0, 0))
    base = bg.convert("RGBA")
    base.alpha_composite(warped)
    return base.convert("RGB")


def circle_mask(cx, cy, r, inside=255):
    m = Image.new("L", (W, H), 255 - inside)
    ImageDraw.Draw(m).ellipse((cx - r, cy - r, cx + r, cy + r), fill=inside)
    return m


LAND = None
LAND_BLUR = None
prev_last = None


def scene_hook(n):
    global LAND, LAND_BLUR
    LAND = still(marks["land"] + 2000)
    LAND_BLUR = darken(LAND.filter(ImageFilter.GaussianBlur(18)), 0.8)
    themes = ["theme_amber", "theme_ocean", "theme_rose", "theme_forest"]
    cards = [shadowed(card(still(marks[k] + 900).crop((500, 0, 1440, 1080)), (752, 864))) for k in themes]
    fly = 0.2
    land_at = [fly, bt(0, 1), bt(0, 2), bt(0, 3)]
    path = [((960, 1650, -14), (945, 525, -4)), ((2950, 600, 16), (985, 548, 3)),
            ((-1050, 480, -18), (940, 532, -2)), ((990, -620, 10), (960, 540, 0.5))]
    for i in range(n):
        t = i / FPS
        frame = cam(LAND_BLUR, 960, 540, 1 + 0.04 * t / BAR).convert("RGBA")
        for k, (im, anchor) in enumerate(cards):
            a = land_at[k] - fly
            if t < a:
                continue
            u = ease((t - a) / fly)
            (x0, y0, r0), (x1, y1, r1) = path[k]
            place(frame, im, anchor, (x0 + (x1 - x0) * u, y0 + (y1 - y0) * u), r0 + (r1 - r0) * u, 1.18 + (1 - 1.18) * u)
        yield frame.convert("RGB")


LANDV = None


def vcover(img):
    return img.resize((VW, VH), Image.BICUBIC, box=(W / 2 - 304, 0, W / 2 + 304, H))


def scene_hook_v(n):
    global LAND, LAND_BLUR, LANDV
    LAND = still(marks["land"] + 2000)
    LAND_BLUR = darken(LAND.filter(ImageFilter.GaussianBlur(18)), 0.8)
    LANDV = vcover(LAND_BLUR)
    themes = ["theme_amber", "theme_ocean", "theme_rose", "theme_forest"]
    cards = [shadowed(card(still(marks[k] + 900).crop((500, 0, 1440, 1080)), (752, 864))) for k in themes]
    fly = 0.2
    land_at = [fly, bt(0, 1), bt(0, 2), bt(0, 3)]
    path = [((540, 2600, -14), (528, 950, -4)), ((1950, 900, 16), (556, 975, 3)),
            ((-900, 850, -18), (520, 958, -2)), ((560, -760, 10), (540, 965, 0.5))]
    for i in range(n):
        t = i / FPS
        z = 1 + 0.04 * t / BAR
        w, h = VW / z, VH / z
        frame = LANDV.resize((VW, VH), Image.BICUBIC, box=((VW - w) / 2, (VH - h) / 2, (VW + w) / 2, (VH + h) / 2)).convert("RGBA")
        for k, (im, anchor) in enumerate(cards):
            a = land_at[k] - fly
            if t < a:
                continue
            u = ease((t - a) / fly)
            (x0, y0, r0), (x1, y1, r1) = path[k]
            place(frame, im, anchor, (x0 + (x1 - x0) * u, y0 + (y1 - y0) * u), r0 + (r1 - r0) * u, 1.12 * (1.18 + (1 - 1.18) * u))
        yield frame.convert("RGB")


def scene_title(n):
    s = Seg(marks["popup"] - 1143, 1, n)
    for i in range(n):
        z = 1 + 0.06 * i / n
        w = W / z
        yield cam(s.next(), W - w / 2, 540, z)


def scene_seek(n2, n3, n4):
    fwd_end = marks["seekFwd"] - 96
    back_start = marks["seekBack"] - 696
    back_end = marks["seekBack"] - 96
    cx, cy, z = 986, 300, 1.8
    cut = fr(0.6)
    a = Seg(fwd_end - int(BAR * 1000), 1, n2 + n3 - cut)
    b = Seg(back_start, 1, cut)
    c = Seg(back_end, 1, n4)
    total = n2 + n3 + n4
    for i in range(total):
        t = i / FPS
        if i < n2 + n3 - cut:
            img = a.next()
        elif i < n2 + n3:
            img = b.next()
        else:
            img = c.next()
        u = ease(t / 0.24)
        zz = z * (1.45 + (1 - 1.45) * u)
        frame = cam(img, cx, cy, zz)
        if t < 0.24:
            frame = frame.filter(ImageFilter.GaussianBlur(14 * (1 - u)))
        for at in (n2 / FPS, (n2 + n3 - cut) / FPS, (n2 + n3) / FPS):
            if at <= t < at + 0.14:
                frame = velocity(frame, (t - at) / 0.14)
        yield frame


def scene_themes(na, nb):
    a = Seg(26500, 1, na)
    b = Seg(marks["custom"], 1, nb)
    cx, cy, z = 930, 245, 2.2
    for i in range(na + nb):
        t = i / FPS
        if i < na:
            frame = cam(a.next(), cx, cy, z)
            ta = na / FPS - t
            if ta < 0.15:
                u = 1 - ta / 0.15
                frame = cam(frame, 960, 540, 1 + 1.8 * u)
                frame = Image.blend(frame, Image.new("RGB", (W, H), (255, 255, 255)), 0.6 * u)
        else:
            tb = (i - na) / FPS
            u = ease(tb / 0.22)
            frame = cam(b.next(), cx, cy, z * (0.55 + 0.45 * u))
            if tb < 0.22:
                frame = frame.filter(ImageFilter.GaussianBlur(12 * (1 - u)))
        if t < 0.22:
            u = ease(t / 0.22)
            canvas = Image.new("RGB", (W, H))
            if prev_last is not None:
                canvas.paste(prev_last, (int(-W * u), 0))
            canvas.paste(frame, (int(W * (1 - u)), 0))
            frame = hblur(canvas, 220 * (1 - u)) if u < 0.95 else canvas
        yield frame


def scene_popup(na, nb):
    a = Seg(35000, 1.47, na)
    b = Seg(marks["test"] - 100, 1, nb)
    bg = LAND_BLUR
    settle = 1.1 * BAR
    for i in range(na + nb):
        t = i / FPS
        img = a.next() if i < na else b.next()
        u = smooth(t / BAR)
        cx, cy = 960 + (1320 - 960) * u, 540 + (560 - 540) * u
        z = 1 + 0.55 * u
        if i >= na:
            tb = (i - na) / FPS
            z *= 1.2 - 0.2 * ease(tb / 0.3)
        frame = cam(img, cx, cy, z)
        if t < settle:
            e = ease(t / settle)
            frame = tilt(frame, bg, 9 * (1 - e), -14 * (1 - e), 0.9 + 0.1 * e)
        yield frame


ICON_SRC = None


def scene_pictures(n):
    s = Seg(48600, 1.25, n)
    cx, cy, z = 900, 380, 1.5
    ix, iy = to_screen(ICON_SRC[0], ICON_SRC[1], cx, cy, z)
    reveal = 0.42
    spot0 = (marks["iconDone"] - 48600) / 1250 + 0.25
    spot1 = spot0 + 2 * BEAT
    for i in range(n):
        t = i / FPS
        frame = cam(s.next(), cx, cy, z)
        if t < reveal and prev_last is not None:
            r = 30 + 1500 * smooth((t + 1 / FPS) / reveal)
            base = prev_last.copy()
            base.paste(frame, (0, 0), circle_mask(ix, iy, r))
            frame = base
        if spot0 <= t < spot1:
            k = min(1.0, (t - spot0) / 0.12, (spot1 - t) / 0.2)
            dark = darken(frame, 1 - 0.65 * k)
            dark.paste(frame, (0, 0), circle_mask(ix, iy, 110).filter(ImageFilter.GaussianBlur(6)))
            frame = dark
        yield frame


def scene_hud(n):
    s = Seg(57300, 1.4, n)
    for i in range(n):
        z = 1 + 0.12 * i / n
        yield cam(s.next(), W / z / 2, H / z / 2, z)


def scene_playlists(n14, n15):
    crop = (390, 60, 1110, 380)
    cw = 570
    ch = int(cw * (crop[3] - crop[1]) / (crop[2] - crop[0]))
    names = [("Calm", 64000, 330), ("Building", 65000, 960), ("Combat", 66100, 1590)]
    cols = []
    for name, ms, x in names:
        im, anchor = shadowed(card(still(ms).crop(crop), (cw, ch)))
        cols.append((im, anchor, x))
    s = Seg(67100, 1, n15)
    bg = LAND_BLUR
    for i in range(n14 + n15):
        t = i / FPS
        frame = bg.copy().convert("RGBA")
        if i < n14:
            for k, (im, anchor, x) in enumerate(cols):
                a = k * BEAT
                if t < a:
                    continue
                u = ease((t - a) / 0.23)
                place(frame, im, anchor, (x, -400 + (540 + 400) * u))
            yield frame.convert("RGB")
            continue
        tb = (i - n14) / FPS
        u = ease(tb / 0.26)
        img = s.next()
        for k, (im, anchor, x) in enumerate(cols):
            if k == 1 or tb > 0.25:
                continue
            faded = im.copy()
            faded.putalpha(Image.eval(im.getchannel("A"), lambda v, f=1 - tb / 0.25: int(v * f)))
            place(frame, faded, anchor, (x, 540))
        bx0 = crop[0] * (1 - u)
        by0 = crop[1] * (1 - u)
        bx1 = crop[2] + (W - crop[2]) * u
        by1 = crop[3] + (H - crop[3]) * u
        ox0 = (960 - cw / 2) * (1 - u)
        oy0 = (540 - ch / 2) * (1 - u)
        ow = cw + (W - cw) * u
        oh = ch + (H - ch) * u
        part = img.resize((int(ow), int(oh)), Image.BICUBIC, box=(bx0, by0, bx1, by1))
        frame.paste(part.convert("RGBA"), (int(ox0), int(oy0)))
        yield frame.convert("RGB")


def scene_alttab(n):
    s = Seg(70800, 1, n)
    cx, cy, z = 960, 270, 2.0
    g = 2 * BEAT
    for i in range(n):
        t = i / FPS
        frame = cam(s.next(), cx, cy, z)
        for a, d in ((g, 0.05), (g + 0.1, 0.05), (g + 0.2, 0.04)):
            if a <= t < a + d:
                frame = rgb_split(frame, 22)
                y = 300 + int(a * 97) % 300
                band = Image.new("RGB", (W, 40), (255, 255, 255))
                frame.paste(Image.blend(frame.crop((0, y, W, y + 40)), band, 0.3), (0, y))
        if t >= g + 0.25:
            k = min(1.0, (t - g - 0.25) / 0.12)
            gray = frame.convert("L").convert("RGB")
            frame = darken(Image.blend(frame, gray, 0.7 * k), 1 - 0.55 * k)
        yield frame


def scene_end(n, with_icon=True):
    s = Seg(marks["end"] + 400, 1, n)
    icon = Image.open(icon_file).convert("RGBA").resize((220, 220), Image.NEAREST)
    for i in range(n):
        t = i / FPS
        z = 1 + 0.05 * i / n
        frame = cam(s.next(), 960, 540, z)
        frame = darken(frame.filter(ImageFilter.GaussianBlur(4 + 6 * min(1, t / 0.4))), 0.5).convert("RGBA")
        if with_icon and t >= 0.05:
            a = min(1.0, (t - 0.05) / 0.25)
            ic = icon.copy()
            ic.putalpha(Image.eval(icon.getchannel("A"), lambda v: int(v * a)))
            frame.alpha_composite(ic, (850, 200))
        yield frame.convert("RGB")


def frames():
    global prev_last, ICON_SRC
    ICON_SRC = (marks_rect["iconRect"][0] + marks_rect["iconRect"][2] / 2, marks_rect["iconRect"][1] + marks_rect["iconRect"][3] / 2)
    n = lambda b0, b1: fr(bt(b1)) - fr(bt(b0))
    head = [
        ("title", scene_title(n(1, 2))),
        ("seek", scene_seek(n(2, 3), n(3, 4), n(4, 5))),
        ("themes", scene_themes(fr(bt(6, 2)) - fr(bt(5)), fr(bt(8)) - fr(bt(6, 2)))),
        ("popup", scene_popup(n(8, 10), n(10, 11))),
        ("pictures", scene_pictures(n(11, 13))),
    ]
    if VERTICAL:
        plan = [("hook", scene_hook_v(n(0, 1)))] + head + [("end", scene_end(n(13, 15), False))]
    else:
        plan = [("hook", scene_hook(n(0, 1)))] + head + [
            ("hud", scene_hud(n(13, 14))),
            ("playlists", scene_playlists(n(14, 15), n(15, 16))),
            ("alttab", scene_alttab(n(16, 17))),
            ("end", scene_end(n(17, 19))),
        ]
    for key, gen in plan:
        last = None
        for i, f in enumerate(gen):
            last = f
            yield key, i, f
        prev_last = last


VLAYOUT = {"title": (1000, 608), "seek": (860, 1360), "themes": (850, 1400), "popup": (1100, 1560),
           "pictures": (1060, 1380), "end": (960, 608)}
VBG = {}
VICON = None


def fg_height(key):
    return round(H * VW / VLAYOUT[key][1])


def vbg(fh):
    if fh not in VBG:
        base = LANDV.convert("RGBA")
        top = (VH - fh) // 2
        sh = Image.new("RGBA", (VW, VH), (0, 0, 0, 0))
        ImageDraw.Draw(sh).rectangle((-60, top - 4, VW + 60, top + fh + 16), fill=(0, 0, 0, 170))
        base.alpha_composite(sh.filter(ImageFilter.GaussianBlur(22)))
        VBG[fh] = base.convert("RGB")
    return VBG[fh]


def to_vertical(key, i, f):
    global VICON
    if key == "hook":
        return f
    cx, cw = VLAYOUT[key]
    x0 = min(max(cx - cw / 2, 0), W - cw)
    fh = fg_height(key)
    if fh >= VH - 4:
        frame = f.resize((VW, VH), Image.BICUBIC, box=(x0, 0, x0 + cw, H))
    else:
        frame = vbg(fh).copy()
        frame.paste(f.resize((VW, fh), Image.BICUBIC, box=(x0, 0, x0 + cw, H)), (0, (VH - fh) // 2))
    if key == "end":
        if VICON is None:
            VICON = Image.open(icon_file).convert("RGBA").resize((280, 280), Image.NEAREST)
        t = i / FPS
        if t >= 0.05:
            a = min(1.0, (t - 0.05) / 0.25)
            ic = VICON.copy()
            ic.putalpha(Image.eval(VICON.getchannel("A"), lambda v: int(v * a)))
            frame = frame.convert("RGBA")
            frame.alpha_composite(ic, ((VW - 280) // 2, 560))
            frame = frame.convert("RGB")
    return frame


marks_rect = {}
for line in (raw_dir / "marks.txt").read_text().splitlines():
    p = line.split()
    if len(p) == 6:
        marks_rect[p[0]] = [int(v) for v in p[2:]]


def ass_time(x):
    cs = int(round(x * 100))
    return f"{cs // 360000}:{cs // 6000 % 60:02d}:{cs // 100 % 60:02d}.{cs % 100:02d}"


def accent(text):
    parts = []
    rest = text
    while "{" in rest:
        a, b = rest.split("{", 1)
        word, rest = b.split("}", 1)
        parts.append(a + "{\\c" + ACCENT + "}" + word + "{\\c" + WHITE + "}")
    parts.append(rest)
    return "".join(parts)


captions = [
    (0, 1, [(0, "Make it {yours}.")]),
    (2, 3, [(0, "Jump {anywhere} in the song")]),
    (5, 3, [(0, "Pick a {theme}"), (6, "Or mix your {own colors}")]),
    (8, 3, [(0, "Style the {song popup}"), (8, "{Test} it in one click")]),
    (11, 2, [(0, "Any item as a {song picture}")]),
    (13, 1, [(0, "Now playing, {always on screen}")]),
    (14, 2, [(0, "{Playlists} for every mood")]),
    (16, 1, [(0, "{Alt+Tab}? Music steps back.")]),
]
SHAKES = [(bt(2), 5)]
CAP_KEY = {0: "hook", 2: "seek", 5: "themes", 8: "popup", 11: "pictures"}


def cap_pos(bar):
    if not VERTICAL:
        return 960, 985
    key = CAP_KEY[bar]
    if key == "hook":
        return 540, 390
    return 540, (VH - fg_height(key)) // 2 - 34


def build_ass():
    ev = []
    PW, PH = (VW, VH) if VERTICAL else (W, H)

    def add(t0, t1, style, text, layer=0):
        ev.append(f"Dialogue: {layer},{ass_time(t0)},{ass_time(t1)},{style},,0,0,0,,{text}")

    for bar, bars, caps in captions:
        if VERTICAL and bar not in CAP_KEY:
            continue
        t0, t1 = bt(bar), bt(bar + bars)
        cx, cy = cap_pos(bar)
        for beat_off, text in caps:
            c0 = t0 + beat_off * BEAT
            later = [t0 + b * BEAT for b, _ in caps if b > beat_off]
            c1 = min(later) - 0.03 if later else t1 - 0.05
            add(c0, c1, "Cap", f"{{\\an2\\move({cx},{cy + 25},{cx},{cy},0,160)\\fad(110,110)\\fscx94\\fscy94\\t(0,160,\\fscx100\\fscy100)}}{accent(text)}", 14)
    if VERTICAL:
        words = [("Quiet ", 0, False), ("Please ", 1, False), ("2.4", 2, True)]
        line = ""
        for w, beat, acc in words:
            ms = int(beat * BEAT * 1000)
            col = f"\\c{ACCENT}" if acc else f"\\c{WHITE}"
            line += f"{{{col}\\alpha&HFF&\\blur10\\t({ms},{ms + 1},\\alpha&H00&)\\t({ms},{ms + 150},\\blur0)}}{w}"
        m2 = int(2 * BEAT * 1000)
        add(bt(1), bt(2) - 0.05, "Title", f"{{\\an5\\pos(540,700)\\fad(0,120)\\t({m2},{m2 + 60},\\fscx114\\fscy114)\\t({m2 + 60},{m2 + 260},\\fscx100\\fscy100)}}{line}", 14)
        for at, strength in ((bt(2), "&H40&"), (bt(10), "&H70&"), (bt(13), "&H60&")):
            add(at, at + 0.28, "Box", f"{{\\an7\\pos(0,0)\\p1\\1c&HFFFFFF&\\1a{strength}\\fad(0,240)}}m 0 0 l {PW} 0 {PW} {PH} 0 {PH}", 15)
        e0 = bt(13)
        add(e0 + 0.1, TOTAL, "EndTitle", "{\\an5\\pos(540,960)\\fad(200,500)}Quiet Please", 14)
        lines = ["Free on {CurseForge}", "Fabric, Forge, NeoForge", "Minecraft 1.18.2 to 26.4.1"]
        for k, text in enumerate(lines):
            add(e0 + 0.35 + 0.2 * k, TOTAL, "EndLine", f"{{\\an5\\pos(540,{1080 + k * 72})\\fad(160,500)}}{accent(text)}", 14)
        write_ass(ev, PW, PH, cap=80, title=104, end_title=112, end_line=54, margin=70)
        return
    words = [("Quiet ", 0, False), ("Please ", 1, False), ("2.4", 2, True)]
    line = ""
    for w, beat, acc in words:
        ms = int(beat * BEAT * 1000)
        col = f"\\c{ACCENT}" if acc else f"\\c{WHITE}"
        line += f"{{{col}\\alpha&HFF&\\blur10\\t({ms},{ms + 1},\\alpha&H00&)\\t({ms},{ms + 150},\\blur0)}}{w}"
    m2 = int(2 * BEAT * 1000)
    add(bt(1), bt(2) - 0.05, "Title", f"{{\\an5\\pos(820,540)\\fad(0,120)\\t({m2},{m2 + 60},\\fscx114\\fscy114)\\t({m2 + 60},{m2 + 260},\\fscx100\\fscy100)}}{line}", 14)
    add(bt(13), bt(14), "Big", "{\\an5\\move(1500,600,500,600)\\fad(150,150)}NOW PLAYING", 1)
    for at, strength in ((bt(2), "&H40&"), (bt(10), "&H70&"), (bt(17), "&H60&")):
        add(at, at + 0.28, "Box", f"{{\\an7\\pos(0,0)\\p1\\1c&HFFFFFF&\\1a{strength}\\fad(0,240)}}m 0 0 l {W} 0 {W} {H} 0 {H}", 15)
    e0 = bt(17)
    add(e0 + 0.1, TOTAL, "EndTitle", "{\\an5\\pos(960,560)\\fad(200,500)}Quiet Please", 14)
    lines = ["Free on {CurseForge}", "Fabric, Forge, NeoForge", "Minecraft 1.18.2 to 26.4.1"]
    for k, text in enumerate(lines):
        add(e0 + 0.35 + 0.2 * k, TOTAL, "EndLine", f"{{\\an5\\pos(960,{660 + k * 62})\\fad(160,500)}}{accent(text)}", 14)
    write_ass(ev, PW, PH, cap=68, title=120, end_title=96, end_line=46, margin=60)


def write_ass(ev, pw, ph, cap, title, end_title, end_line, margin):
    header = f"""[Script Info]
ScriptType: v4.00+
PlayResX: {pw}
PlayResY: {ph}
WrapStyle: 0
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Box,Segoe UI,20,&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1
Style: Cap,Segoe UI,{cap},&H00FFFFFF,&H00FFFFFF,&H00101010,&H90000000,-1,0,0,0,100,100,0,0,1,4,3,2,{margin},{margin},95,1
Style: Title,Segoe UI,{title},&H00FFFFFF,&H00FFFFFF,&H00101010,&H90000000,-1,0,0,0,100,100,0,0,1,5,4,5,60,60,0,1
Style: EndTitle,Segoe UI,{end_title},&H00FFFFFF,&H00FFFFFF,&H00101010,&H80000000,-1,0,0,0,100,100,0,0,1,4,3,5,40,40,0,1
Style: Big,Segoe UI Black,250,&HFF000000,&HFF000000,&H60FFFFFF,&HFF000000,-1,0,0,0,100,100,0,0,1,3,0,5,0,0,0,1
Style: EndLine,Segoe UI,{end_line},&H00E0E0E0,&H00FFFFFF,&H00101010,&H80000000,-1,0,0,0,100,100,0,0,1,3,2,5,40,40,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    (out / f"captions-{TAG}.ass").write_text(header + "\n".join(ev) + "\n", encoding="utf-8")


def decode(path):
    data = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ac", "2", "-ar", str(SR), "-f", "f32le", "-"],
                          capture_output=True, check=True).stdout
    return np.frombuffer(data, dtype=np.float32).reshape(-1, 2).copy()


def load_sfx(name):
    data, sr = sf.read(sfx_dir / name, dtype="float32", always_2d=True)
    if data.shape[1] == 1:
        data = np.repeat(data, 2, axis=1)
    if sr != SR:
        idx = np.arange(0, len(data), sr / SR)
        data = np.stack([np.interp(idx, np.arange(len(data)), data[:, c]) for c in range(2)], axis=1).astype(np.float32)
    return data / (np.abs(data).max() + 1e-9)


def build_audio():
    song = decode(music)
    n = int(TOTAL * SR) + SR
    mix = np.zeros((n, 2), dtype=np.float32)
    xf = int(0.012 * SR)
    for vb in range(TOTAL_BARS):
        a = int(song_bars[song_map[vb]] * SR)
        ln = int(BAR * SR)
        seg = song[a - xf:a + ln + xf].copy()
        ramp = np.linspace(0, 1, 2 * xf, dtype=np.float32)[:, None]
        seg[:2 * xf] *= ramp
        seg[-2 * xf:] *= ramp[::-1]
        o = int(bt(vb) * SR) - xf
        if o < 0:
            seg = seg[-o:]
            o = 0
        mix[o:o + len(seg)] += seg
    t = np.arange(n) / SR
    gain = np.ones(n, dtype=np.float32)
    if not VERTICAL:
        d0, d1 = bt(16, 2) + 0.25, bt(17)
        duck = 10 ** (-12 / 20)
        gain = np.where((t >= d0) & (t < d1), duck, gain)
        for edge, up in ((d0, False), (d1, True)):
            m = (t >= edge) & (t < edge + 0.12)
            k = (t[m] - edge) / 0.12
            gain[m] = (duck + (1 - duck) * k) if up else (1 - (1 - duck) * k)
    fade0 = bt(TOTAL_BARS - 1)
    m = t >= fade0
    gain[m] *= np.clip(1 - (t[m] - fade0) / (TOTAL - fade0), 0, 1) ** 1.5
    mix *= gain[:, None]

    def put(name, at, db, peak=0.0):
        s = load_sfx(name) * 10 ** (db / 20) * 0.5
        o = int((at - peak) * SR)
        if o < 0:
            s = s[-o:]
            o = 0
        e = min(n, o + len(s))
        mix[o:e] += s[:e - o]

    for k, land in enumerate([0.2, bt(0, 1), bt(0, 2), bt(0, 3)]):
        put("swoosh-fast.wav", land - 0.06, -12, 0.11)
        put("boom.wav", land, -20)
        put("pop-bubble.wav", land, -16, 0.04)
    put("whoosh-cinematic.wav", bt(1), -12, 1.07)
    put("riser.wav", bt(2) - 2.53, -14)
    put("boom.wav", bt(2), -6)
    put("record-swipe.wav", bt(3), -8, 0.01)
    put("record-swipe.wav", bt(4), -8, 0.01)
    for b in ((5, 8, 11, 13) if VERTICAL else (5, 8, 11, 13, 14, 16)):
        put("swoosh-fast.wav", bt(b), -13, 0.11)
    put("sweep-small.wav", bt(6, 2), -14, 0.33)
    put("pop-whoosh.wav", bt(10), -9, 0.02)
    put("zoom-impact.wav", bt(10), -16, 0.51)
    put("pop-bubble.wav", bt(11) + (marks["iconDone"] - 48600) / 1250 + 0.25, -11, 0.04)
    for k in range(2):
        put("pop-whoosh.wav", bt(1, k), -14, 0.02)
    put("boom.wav", bt(1, 2), -12)
    put("zoom-impact.wav", bt(8), -18, 0.51)
    if VERTICAL:
        put("boom.wav", bt(13), -7)
    else:
        for k in range(3):
            put("pop-bubble.wav", bt(14, k) + 0.2, -12, 0.04)
        put("whoosh-cinematic.wav", bt(15), -16, 1.07)
        put("vinyl-stop.wav", bt(16, 2), -8)
        put("boom.wav", bt(17), -7)
    mix = mix[:int(TOTAL * SR)]
    sf.write(out / f"mix-{TAG}.wav", mix, SR, subtype="FLOAT")


def shake_expr(axis):
    terms = []
    for at, amp in SHAKES:
        a = amp if axis == 0 else amp * 0.6
        ph = 0 if axis == 0 else 1.3
        terms.append(f"{a}*exp(-(t-{at:.3f})*16)*sin((t-{at:.3f})*95+{ph})*between(t\\,{at:.3f}\\,{at + 0.4:.3f})")
    return "+".join(terms)


def render():
    name = "promo-2.4-9x16.mp4" if VERTICAL else "promo-2.4-16x9.mp4"
    ow, oh = (VW, VH) if VERTICAL else (W, H)
    graph = (f"[0:v]subtitles=filename=captions-{TAG}.ass:fontsdir='C\\:/Windows/Fonts',"
             f"scale={ow + ow // 60}:{oh + oh // 60},crop={ow}:{oh}:x='{ow // 120}+{shake_expr(0)}':y='{oh // 120}+{shake_expr(1)}',format=yuv420p[v]")
    enc = subprocess.Popen(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                            "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{ow}x{oh}", "-r", str(FPS), "-i", "-",
                            "-i", f"mix-{TAG}.wav", "-filter_complex", graph, "-map", "[v]", "-map", "1:a",
                            "-af", "loudnorm=I=-14:TP=-1.5", "-c:v", "h264_nvenc", "-preset", "p6", "-cq", "19",
                            "-c:a", "aac", "-b:a", "192k", "-t", f"{TOTAL:.3f}", "-movflags", "+faststart", name],
                           stdin=subprocess.PIPE, cwd=out)
    count = 0
    for key, i, f in frames():
        if count >= NFRAMES:
            break
        if VERTICAL:
            f = to_vertical(key, i, f)
        enc.stdin.write(f.tobytes())
        count += 1
        if count % 300 == 0:
            print(f"{count}/{NFRAMES}", flush=True)
    last = f
    while count < NFRAMES:
        enc.stdin.write(last.tobytes())
        count += 1
    enc.stdin.close()
    enc.wait()
    return out / name


build_audio()
build_ass()
print("cue", CUE, "bar", round(BAR, 4), "frames", NFRAMES)
print(render())
