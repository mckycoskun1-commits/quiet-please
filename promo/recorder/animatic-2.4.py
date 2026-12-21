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
        put("pop-bubble.wav", bt(0, k), -10, 0.04)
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
    put("boom.wav", bt(17), -7)
    mix = mix[:int(TOTAL * SR)]
    sf.write(out / "mix.wav", mix, SR, subtype="FLOAT")


def rect(x, y, w, h):
    return f"m 0 0 l {w} 0 {w} {h} 0 {h}"


def build_ass():
    ev = []

    def add(t0, t1, style, text, layer=0):
        ev.append(f"Dialogue: {layer},{ass_time(t0)},{ass_time(t1)},{style},,0,0,0,,{text}")

    px, py, pw, ph = 360, 150, 1200, 640
    themes = [("Amber", "&H3A86D8&"), ("Ocean", "&HC88A3A&"), ("Rose", "&H8A6AE0&"), ("Forest", "&H50AF4C&")]
    for sc in scenes:
        t0, t1 = bt(sc["bar"]), bt(sc["bar"] + sc["bars"])
        key = sc["key"]
        if key == "hook":
            for k, (name, col) in enumerate(themes):
                a, b = bt(0, k), bt(0, k + 1)
                add(a, b, "Box", f"{{\\an7\\pos({px},{py})\\p1\\1c{col}\\1a&H30&}}{rect(px, py, pw, ph)}")
                add(a, b, "Ph", f"{{\\an5\\pos(960,470)}}[Panel - tema: {name}]", 1)
        elif key in ("title", "hud", "end"):
            add(t0, t1, "Box", f"{{\\an7\\pos(0,0)\\p1\\1c&HE8D2B0&\\1a&H70&}}{rect(0, 0, W, H)}")
            if key != "end":
                add(t0, t1, "Ph", f"{{\\an5\\pos(960,420)}}[Karlı dağ manzarası, gün doğumu]", 1)
        else:
            add(t0, t1, "Box", f"{{\\an7\\pos({px},{py})\\p1\\1c&H30302A&\\3c&H7DE35B&\\bord3}}{rect(px, py, pw, ph)}")
            add(t0, t1, "Ph", f"{{\\an5\\pos(960,420)}}[{sc['note']}]", 1)
        add(t0, t1, "Note", f"{{\\an7\\pos(40,30)}}TASLAK  |  {key.upper()}  |  {sc['note']}", 3)
        for beat_off, text in sc["caps"]:
            c0 = t0 + beat_off * BEAT
            later = [t0 + b * BEAT for b, _ in sc["caps"] if b > beat_off]
            c1 = min(later) - 0.03 if later else t1 - 0.05
            if key == "title":
                add(c0, c1, "Title", f"{{\\an5\\pos(960,560)\\fad(80,120)\\fscx85\\fscy85\\t(0,180,\\fscx100\\fscy100)}}{accent(text)}", 4)
            else:
                add(c0, c1, "Cap", f"{{\\an2\\move(960,1010,960,985,0,160)\\fad(110,110)\\fscx94\\fscy94\\t(0,160,\\fscx100\\fscy100)}}{accent(text)}", 4)
    for at, strength in ((bt(2), "&H40&"), (bt(10), "&H70&"), (bt(17), "&H60&")):
        add(at, at + 0.28, "Box", f"{{\\an7\\pos(0,0)\\p1\\1c&HFFFFFF&\\1a{strength}\\fad(0,240)}}{rect(0, 0, W, H)}", 5)
    e0 = bt(17)
    add(e0 + 0.1, TOTAL, "EndTitle", "{\\an5\\pos(960,560)\\fad(200,500)}Quiet Please", 4)
    lines = ["Free on {CurseForge}", "Fabric, Forge, NeoForge", "Minecraft 1.18.2 to 26.4.1"]
    for k, text in enumerate(lines):
        add(e0 + 0.35 + 0.2 * k, TOTAL, "EndLine", f"{{\\an5\\pos(960,{660 + k * 62})\\fad(160,500)}}{accent(text)}", 4)
    for vb in range(TOTAL_BARS):
        for k in range(4):
            dots = "".join(("{\\c" + ACCENT + "}o{\\c&H808080&}" if j == k else "o") for j in range(4))
            add(bt(vb, k), bt(vb, k + 1), "Beat", f"{{\\an9\\pos(1880,30)}}ölçü {vb + 1}/{TOTAL_BARS}   {dots}", 3)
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
Style: EndLine,Segoe UI,46,&H00E0E0E0,&H00FFFFFF,&H00101010,&H80000000,-1,0,0,0,100,100,0,0,1,3,2,5,40,40,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    (out / "animatic.ass").write_text(header + "\n".join(ev) + "\n", encoding="utf-8")


def render():
    e0 = bt(17)
    graph = (f"color=c=0x161b22:s={W}x{H}:r=30:d={TOTAL:.3f}[bg];"
             f"[0:v]scale=220:220:flags=neighbor,format=rgba,fade=t=in:st={e0 + 0.05:.3f}:d=0.25:alpha=1[ic];"
             f"[bg][ic]overlay=(W-w)/2:200:enable='gte(t,{e0:.3f})':shortest=1[v0];"
             f"[v0]subtitles=filename=animatic.ass:fontsdir='C\\:/Windows/Fonts'[v]")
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
