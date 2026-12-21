import subprocess
import sys
from pathlib import Path

import numpy as np
import soundfile as sf

repo = Path(__file__).resolve().parents[2]
music = repo / "promo" / "music" / "Club Love - Everet Almond.mp3"
beats_file = repo / "promo" / "music" / "scan" / "Club Love - Everet Almond - beats.txt"
sfx_dir = repo / "promo" / "sfx" / "files"
icon = repo / "art" / "quietplease-icon.png"
out = repo / "promo" / "videos" / "animatic-2.4"
out.mkdir(parents=True, exist_ok=True)

SR = 48000
W, H = 1920, 1080
FIRST_SONG_BAR = 52
ACCENT = "&H7DE35B&"
WHITE = "&HFFFFFF&"

beats = np.loadtxt(beats_file)
song_bars = beats[::4]
BAR = float(np.mean(np.diff(beats))) * 4
BEAT = BAR / 4

scenes = [
    dict(key="hook", bar=0, bars=1, note="Panel açık, tema her vuruşta değişir: Amber, Ocean, Rose, Forest",
         caps=[(0, "Make it {yours}.")]),
    dict(key="title", bar=1, bars=1, note="Karlı dağ, gün doğumu. Sağda modun kendi popup'ı belirir (Club Love)",
         caps=[(0, "Quiet Please {2.4}")]),
    dict(key="seek", bar=2, bars=3, note="Seek bar'a 2.5x zoom. 2. ölçü: ileri sürüklenir, müzik atlar. 3. ölçü: geri",
         caps=[(0, "Jump {anywhere} in the song")]),
    dict(key="themes", bar=5, bars=3, note="Theme listesi, fare gezdikçe önizleme değişir. Sonra Custom ve renk çarkı",
         caps=[(0, "Pick a {theme}"), (6, "Or mix your {own colors}")]),
    dict(key="popup", bar=8, bars=3, note="Popup düzenleyici: kart taşınır, köşeden büyür, şarkı adı renklenir. 3. ölçü: Test",
         caps=[(0, "Style the {song popup}"), (8, "{Test} it in one click")]),
    dict(key="pictures", bar=11, bars=2, note="Şarkı ikonuna tıklanır, eşya ızgarasında arama, seçilen eşya ikonda ve popup'ta",
         caps=[(0, "Any item as a {song picture}")]),
    dict(key="hud", bar=13, bars=1, note="Oyunda küçük 'Club Love - Quiet Please' yazısı, renk butonuyla rengi değişir",
         caps=[(0, "Now playing, {always on screen}")]),
    dict(key="playlists", bar=14, bars=2, note="Playlist ekranı: Calm, Building, Combat arasında oklarla geçiş, Play",
         caps=[(0, "{Playlists} for every mood")]),
    dict(key="alttab", bar=16, bars=1, note="Alt+Tab: Lower music seçilir. 3. vuruşta oyundan çıkılır, müzik kısılır",
         caps=[(0, "{Alt+Tab}? Music steps back.")]),
    dict(key="end", bar=17, bars=2, note="Kapanış kartı", caps=[]),
]
TOTAL_BARS = 19
song_map = {i: FIRST_SONG_BAR + i for i in range(TOTAL_BARS)}
song_map[3] = 66
TOTAL = TOTAL_BARS * BAR


def bt(bar, beat=0.0):
    return bar * BAR + beat * BEAT


STACK_FLY = 0.2
STACK_LAND = [STACK_FLY, bt(0, 1), bt(0, 2), bt(0, 3)]
STACK_PATH = [
    ((960, 1550, -14), (945, 525, -4)),
    ((2950, 600, 16), (980, 548, 3)),
    ((-1050, 480, -18), (950, 532, -2)),
    ((990, -520, 10), (960, 540, 0.5)),
]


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


def decode(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ac", "2", "-ar", str(SR), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, 2).copy()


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
    d0, d1 = bt(16, 2), bt(17)
    duck = 10 ** (-12 / 20)
    gain = np.where((t >= d0) & (t < d1), duck, gain)
    for edge, up in ((d0, False), (d1, True)):
        m = (t >= edge) & (t < edge + 0.12)
        k = (t[m] - edge) / 0.12
        gain[m] = (duck + (1 - duck) * k) if up else (1 - (1 - duck) * k)
    fade0 = bt(18)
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

    for k in range(4):
        put("swoosh-fast.wav", STACK_LAND[k] - 0.06, -12, 0.11)
        put("boom.wav", STACK_LAND[k], -20)
        put("pop-bubble.wav", STACK_LAND[k], -16, 0.04)
    put("whoosh-cinematic.wav", bt(1), -12, 1.07)
    put("riser.wav", bt(2) - 2.53, -14)
    put("boom.wav", bt(2), -6)
    put("record-swipe.wav", bt(3), -8, 0.01)
    put("record-swipe.wav", bt(4), -8, 0.01)
    for b in (5, 8, 11, 13, 14, 16):
        put("swoosh-fast.wav", bt(b), -13, 0.11)
    put("sweep-small.wav", bt(6, 2), -14, 0.33)
    put("pop-whoosh.wav", bt(10), -9, 0.02)
    put("zoom-impact.wav", bt(10), -16, 0.51)
    put("pop-bubble.wav", bt(12), -11, 0.04)
    for k in range(2):
        put("pop-whoosh.wav", bt(1, k), -14, 0.02)
    put("boom.wav", bt(1, 2), -12)
    for k in range(3):
        put("pop-bubble.wav", bt(14, k) + 0.2, -12, 0.04)
    put("whoosh-cinematic.wav", bt(15), -16, 1.07)
    put("vinyl-stop.wav", bt(16, 2), -8)
    put("zoom-impact.wav", bt(8), -18, 0.51)
    put("boom.wav", bt(17), -7)
    mix = mix[:int(TOTAL * SR)]
    sf.write(out / "mix.wav", mix, SR, subtype="FLOAT")


def rect(x, y, w, h):
    return f"m 0 0 l {w} 0 {w} {h} 0 {h}"


PW, PH = 1200, 640
P0 = "\\pos(960,470)"
SHAKES = []
GREEN = "&H7DE35B&"


def circle(cx, cy, r):
    k = 0.5523 * r
    return (f"m {cx + r:.0f} {cy:.0f} b {cx + r:.0f} {cy + k:.0f} {cx + k:.0f} {cy + r:.0f} {cx:.0f} {cy + r:.0f} "
            f"b {cx - k:.0f} {cy + r:.0f} {cx - r:.0f} {cy + k:.0f} {cx - r:.0f} {cy:.0f} "
            f"b {cx - r:.0f} {cy - k:.0f} {cx - k:.0f} {cy - r:.0f} {cx:.0f} {cy - r:.0f} "
            f"b {cx + k:.0f} {cy - r:.0f} {cx + r:.0f} {cy - k:.0f} {cx + r:.0f} {cy:.0f}")


def panel(add, a, b, label, pos=P0, layer=0, fill="&H30302A&", extra="", w=PW, h=PH, border=GREEN):
    add(a, b, "Box", f"{{\\an5{pos}{extra}\\p1\\1c{fill}\\3c{border}\\bord3}}{rect(0, 0, w, h)}", layer)
    add(a, b, "Ph", f"{{\\an5{pos}{extra}}}[{label}]", layer + 1)


def land(add, a, b, extra="", label=True):
    add(a, b, "Box", f"{{\\an5\\pos(960,540){extra}\\p1\\1c&HE8D2B0&\\1a&H70&}}{rect(0, 0, W, H)}")
    if label:
        add(a, b, "Ph", "{\\an5\\pos(960,400)}[Karlı dağ manzarası, gün doğumu]", 1)


def rgb_split(add, a, b, layer=6, dx=16):
    for col, off in (("&H0000FF&", -dx), ("&HFFFF00&", dx)):
        x = 960 + off
        add(a, b, "Box", f"{{\\an5\\pos({x},470)\\p1\\1c{col}\\1a&H90&\\3c{col}\\3a&H60&\\bord3}}{rect(0, 0, PW, PH)}", layer)


def velocity(add, a, b, label, direction, layer=0):
    ms = 220
    sx = 960 + 760 * direction
    panel(add, a, b, label, pos=f"\\move({sx},470,960,470,0,{ms})", layer=layer + 2,
          extra=f"\\blur18\\t(0,{ms},\\blur0)")
    for g, alpha in ((1, "&HA0&"), (2, "&HC8&"), (3, "&HE0&")):
        gx = sx + 260 * g * direction
        add(a, a + ms / 1000, "Box", f"{{\\an5\\move({gx},470,{960 + 60 * g * direction},470,0,{ms})\\p1\\1c&H30302A&\\1a{alpha}\\3c{GREEN}\\3a{alpha}\\bord3\\blur10}}{rect(0, 0, PW, PH)}", layer + 1)
    rgb_split(add, a, a + 0.12)


def scene_fx(add, key, t0, t1):
    B = BAR * 1000
    if key == "title":
        land(add, t0, t1, f"\\t(0,{B:.0f},\\fscx108\\fscy108)", label=False)
        add(t0, t1, "Ph", "{\\an5\\pos(960,330)}[Karlı dağ, sağda modun popup'ı]", 1)
        SHAKES.append((bt(1, 2), 10))
    elif key == "seek":
        panel(add, t0, bt(3), "Now playing ve seek bar, 2.5x zoom", extra="\\fscx145\\fscy145\\blur14\\t(0,240,0.5,\\fscx100\\fscy100\\blur0)")
        velocity(add, bt(3), bt(4), "Seek bar ileri: müzik atlar", -1)
        velocity(add, bt(4), t1, "Seek bar geri", 1)
        pulse = "".join(f"\\t({int(i * BEAT * 1000)},{int(i * BEAT * 1000) + 80},\\3a&H20&)\\t({int(i * BEAT * 1000) + 80},{int(i * BEAT * 1000) + 420},\\3a&HC0&)" for i in range(12))
        add(bt(2) + 0.24, bt(3), "Box", f"{{\\an5\\pos(960,700)\\p1\\1c{GREEN}\\3c{GREEN}\\3a&HC0&\\bord10\\blur8{pulse}}}{rect(0, 0, 1000, 8)}", 5)
        add(bt(3) + 0.22, t1, "Box", f"{{\\an5\\pos(960,700)\\p1\\1c{GREEN}\\3c{GREEN}\\3a&HC0&\\bord10\\blur8{pulse}}}{rect(0, 0, 1000, 8)}", 5)
        SHAKES.append((bt(2), 14))
    elif key == "themes":
        z = bt(6, 2)
        panel(add, t0, z - 0.15, "Theme listesi, fare gezdikçe önizleme değişir",
              pos="\\move(2950,470,960,470,0,200)", extra="\\blur20\\t(0,200,\\blur0)")
        panel(add, z - 0.15, z, "Theme listesi", extra="\\t(0,150,0.5,\\fscx280\\fscy280\\alpha&HFF&)\\blur6")
        panel(add, z, t1, "Custom: renk çarkıyla kendi renklerin", fill="&H4A2A6A&",
              extra="\\fscx55\\fscy55\\blur12\\t(0,220,0.5,\\fscx100\\fscy100\\blur0)")
    elif key == "popup":
        panel(add, t0, bt(10), "Popup düzenleyici: kart taşınır, büyür, renklenir",
              extra=f"\\org(960,470)\\frx9\\fry-14\\fscx90\\fscy90\\t(0,{B * 1.1:.0f},0.45,\\frx0\\fry0\\fscx100\\fscy100)")
        panel(add, bt(10), t1, "Test: popup bir kez oynar", extra="\\fscx120\\fscy120\\t(0,300,0.5,\\fscx100\\fscy100)")
        SHAKES.append((bt(10), 10))
    elif key == "pictures":
        cx, cy = 600, 300
        reveal = 0.42
        panel(add, t0, t0 + reveal, "Test: popup bir kez oynar")
        steps = int(reveal * 30)
        for i in range(steps):
            a = t0 + i / 30
            u = (i + 1) / steps
            r = 30 + 1300 * u * u * (3 - 2 * u)
            add(a, a + 1 / 30 + 0.005, "Box", f"{{\\an5{P0}\\clip({circle(cx, cy, r)})\\p1\\1c&H24403A&\\3c{GREEN}\\bord3}}{rect(0, 0, PW, PH)}", 3)
        panel(add, t0 + reveal, t1, "Şarkı ikonuna tıklanır, eşya ızgarası, seçilen eşya", fill="&H24403A&")
        add(t0, t1, "Box", f"{{\\an5\\pos({cx},{cy})\\p1\\1c&H2A90C8&\\3c&HFFFFFF&\\bord2}}{rect(0, 0, 80, 80)}", 5)
        s0 = bt(12)
        add(s0, s0 + 2 * BEAT, "Box", f"{{\\an7\\pos(0,0)\\iclip({circle(cx, cy, 110)})\\p1\\1c&H000000&\\1a&H50&\\fad(120,200)}}{rect(0, 0, W, H)}", 6)
    elif key == "hud":
        land(add, t0, t1, f"\\t(0,{B:.0f},\\fscx110\\fscy110)", label=False)
        add(t0, t1, "Big", f"{{\\an5\\move(1500,520,500,520)\\fad(150,150)}}NOW PLAYING", 1)
        add(t0, t1, "Ph", "{\\an7\\move(70,110,40,110)\\fs40\\1c&HFFFFFF&}[HUD yazısı: Club Love - Quiet Please]", 3)
    elif key == "playlists":
        cols = [("Calm", 560, "&HB07A3A&"), ("Building", 960, "&H3A86D8&"), ("Combat", 1360, "&H4040C0&")]
        for k, (name, x, col) in enumerate(cols):
            a = t0 + k * BEAT
            end = bt(15) + (0.25 if name != "Building" else 0)
            ex = "" if name == "Building" else f"\\t({int((bt(15) - a) * 1000)},{int((bt(15) - a) * 1000) + 250},\\alpha&HFF&)"
            panel(add, a, end, name, pos=f"\\move({x},-420,{x},470,0,230)", fill=col, w=370, h=600, border="&HFFFFFF&",
                  extra=ex, layer=2 * k)
        panel(add, bt(15), t1, "Building: Play", fill="&H3A86D8&", border="&HFFFFFF&",
              extra="\\fscx31\\fscy94\\t(0,260,0.5,\\fscx100\\fscy100)", layer=6)
    elif key == "alttab":
        g = bt(16, 2)
        panel(add, t0, t1, "Alt+Tab ayarı: Lower music")
        for a, d in ((g, 0.05), (g + 0.1, 0.05), (g + 0.2, 0.04)):
            rgb_split(add, a, a + d, dx=22)
            add(a, a + d, "Box", f"{{\\an7\\pos(0,{300 + int(a * 97) % 300})\\p1\\1c&HFFFFFF&\\1a&HB0&}}{rect(0, 0, W, 40)}", 7)
        add(g + 0.25, t1, "Box", f"{{\\an7\\pos(0,0)\\p1\\1c&H000000&\\1a&H60&\\fad(120,0)}}{rect(0, 0, W, H)}", 8)
        add(g + 0.25, t1, "Ph", "{\\an5\\pos(960,470)\\fad(120,0)}[Oyun arka planda, müzik kısıldı]", 9)
    elif key == "end":
        land(add, t0, t1, label=False)
        SHAKES.append((bt(17), 12))


def build_ass():
    ev = []

    def add(t0, t1, style, text, layer=0):
        ev.append(f"Dialogue: {layer},{ass_time(t0)},{ass_time(t1)},{style},,0,0,0,,{text}")

    themes = [("Amber", "&H3A86D8&"), ("Ocean", "&HC88A3A&"), ("Rose", "&H8A6AE0&"), ("Forest", "&H50AF4C&")]
    for sc in scenes:
        t0, t1 = bt(sc["bar"]), bt(sc["bar"] + sc["bars"])
        key = sc["key"]
        if key == "hook":
            cw, ch = 1040, 585
            for k, (name, col) in enumerate(themes):
                land = STACK_LAND[k]
                SHAKES.append((land, 7))
                a, b = land - STACK_FLY, t1
                (x0, y0, r0), (x1, y1, r1) = STACK_PATH[k]
                ms = int(STACK_FLY * 1000)
                move = f"\\move({x0},{y0},{x1},{y1},0,{ms})\\frz{r0}\\fscx118\\fscy118\\t(0,{ms},0.6,\\frz{r1}\\fscx100\\fscy100)"
                lay = 2 * k
                add(a, b, "Box", f"{{\\an5{move.replace(f'{x0},{y0},{x1},{y1}', f'{x0 + 16},{y0 + 22},{x1 + 16},{y1 + 22}')}\\p1\\1c&H000000&\\1a&H70&\\blur14}}{rect(0, 0, cw, ch)}", lay)
                add(a, b, "Box", f"{{\\an5{move}\\p1\\1c{col}\\3c&HFFFFFF&\\bord2}}{rect(0, 0, cw, ch)}", lay + 1)
                add(a, b, "Ph", f"{{\\an5{move}\\1c&HFFFFFF&}}[Panel - tema: {name}]", lay + 1)
        else:
            scene_fx(add, key, t0, t1)
        add(t0, t1, "Note", f"{{\\an7\\pos(40,30)}}TASLAK  |  {key.upper()}  |  {sc['note']}", 13)
        for beat_off, text in sc["caps"]:
            c0 = t0 + beat_off * BEAT
            later = [t0 + b * BEAT for b, _ in sc["caps"] if b > beat_off]
            c1 = min(later) - 0.03 if later else t1 - 0.05
            if key == "title":
                words = [("Quiet ", 0, False), ("Please ", 1, False), ("2.4", 2, True)]
                line = ""
                for w, beat, acc in words:
                    ms = int(beat * BEAT * 1000)
                    col = f"\\c{ACCENT}" if acc else f"\\c{WHITE}"
                    line += f"{{{col}\\alpha&HFF&\\blur10\\t({ms},{ms + 1},\\alpha&H00&)\\t({ms},{ms + 150},\\blur0)}}{w}"
                m2 = int(2 * BEAT * 1000)
                add(c0, c1, "Title", f"{{\\an5\\pos(960,560)\\fad(0,120)\\t({m2},{m2 + 60},\\fscx114\\fscy114)\\t({m2 + 60},{m2 + 260},\\fscx100\\fscy100)}}{line}", 14)
            else:
                add(c0, c1, "Cap", f"{{\\an2\\move(960,1010,960,985,0,160)\\fad(110,110)\\fscx94\\fscy94\\t(0,160,\\fscx100\\fscy100)}}{accent(text)}", 14)
    for at, strength in ((bt(2), "&H40&"), (bt(10), "&H70&"), (bt(17), "&H60&")):
        add(at, at + 0.28, "Box", f"{{\\an7\\pos(0,0)\\p1\\1c&HFFFFFF&\\1a{strength}\\fad(0,240)}}{rect(0, 0, W, H)}", 15)
    e0 = bt(17)
    add(e0 + 0.1, TOTAL, "EndTitle", "{\\an5\\pos(960,560)\\fad(200,500)}Quiet Please", 14)
    lines = ["Free on {CurseForge}", "Fabric, Forge, NeoForge", "Minecraft 1.18.2 to 26.4.1"]
    for k, text in enumerate(lines):
        add(e0 + 0.35 + 0.2 * k, TOTAL, "EndLine", f"{{\\an5\\pos(960,{660 + k * 62})\\fad(160,500)}}{accent(text)}", 14)
    for vb in range(TOTAL_BARS):
        for k in range(4):
            dots = "".join(("{\\c" + ACCENT + "}o{\\c&H808080&}" if j == k else "o") for j in range(4))
            add(bt(vb, k), bt(vb, k + 1), "Beat", f"{{\\an9\\pos(1880,30)}}ölçü {vb + 1}/{TOTAL_BARS}   {dots}", 13)
    header = f"""[Script Info]
ScriptType: v4.00+
PlayResX: {W}
PlayResY: {H}
WrapStyle: 0
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Box,Segoe UI,20,&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1
Style: Ph,Segoe UI,30,&H00B0B0B0,&H00FFFFFF,&H00101010,&H00000000,0,0,0,0,100,100,0,0,1,1,0,5,0,0,0,1
Style: Note,Segoe UI,24,&H0060E0FF,&H00FFFFFF,&H00101010,&H00000000,-1,0,0,0,100,100,0,0,1,2,0,7,0,0,0,1
Style: Beat,Segoe UI,24,&H00808080,&H00FFFFFF,&H00101010,&H00000000,-1,0,0,0,100,100,0,0,1,2,0,9,0,0,0,1
Style: Cap,Segoe UI,68,&H00FFFFFF,&H00FFFFFF,&H00101010,&H90000000,-1,0,0,0,100,100,0,0,1,4,3,2,60,60,95,1
Style: Title,Segoe UI,120,&H00FFFFFF,&H00FFFFFF,&H00101010,&H90000000,-1,0,0,0,100,100,0,0,1,5,4,5,60,60,0,1
Style: EndTitle,Segoe UI,96,&H00FFFFFF,&H00FFFFFF,&H00101010,&H80000000,-1,0,0,0,100,100,0,0,1,4,3,5,40,40,0,1
Style: Big,Segoe UI Black,250,&HFF000000,&HFF000000,&H40FFFFFF,&HFF000000,-1,0,0,0,100,100,0,0,1,3,0,5,0,0,0,1
Style: EndLine,Segoe UI,46,&H00E0E0E0,&H00FFFFFF,&H00101010,&H80000000,-1,0,0,0,100,100,0,0,1,3,2,5,40,40,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    (out / "animatic.ass").write_text(header + "\n".join(ev) + "\n", encoding="utf-8")


def shake_expr(axis):
    terms = []
    for at, amp in SHAKES:
        a = amp if axis == 0 else amp * 0.6
        ph = 0 if axis == 0 else 1.3
        terms.append(f"{a}*exp(-(t-{at:.3f})*16)*sin((t-{at:.3f})*95+{ph})*between(t\\,{at:.3f}\\,{at + 0.4:.3f})")
    return "+".join(terms) if terms else "0"


def render():
    e0 = bt(17)
    graph = (f"color=c=0x161b22:s={W}x{H}:r=30:d={TOTAL:.3f}[bg];"
             f"[0:v]scale=220:220:flags=neighbor,format=rgba,fade=t=in:st={e0 + 0.05:.3f}:d=0.25:alpha=1[ic];"
             f"[bg][ic]overlay=(W-w)/2:200:enable='gte(t,{e0:.3f})':shortest=1[v0];"
             f"[v0]subtitles=filename=animatic.ass:fontsdir='C\\:/Windows/Fonts',"
             f"scale=1952:1098,crop=1920:1080:x='16+{shake_expr(0)}':y='9+{shake_expr(1)}'[v]")
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                    "-loop", "1", "-framerate", "30", "-t", f"{TOTAL:.3f}", "-i", str(icon),
                    "-i", "mix.wav", "-filter_complex", graph,
                    "-map", "[v]", "-map", "1:a", "-af", "loudnorm=I=-16:TP=-1.5",
                    "-c:v", "h264_nvenc", "-preset", "p6", "-cq", "24", "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-b:a", "192k", "-t", f"{TOTAL:.3f}", "-movflags", "+faststart",
                    "animatic-2.4-16x9.mp4"], cwd=out, check=True)


build_audio()
build_ass()
render()
print(f"bar {BAR:.4f} s, total {TOTAL:.2f} s", out / "animatic-2.4-16x9.mp4")
