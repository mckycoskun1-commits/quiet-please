import json
import subprocess
import sys
from pathlib import Path

import numpy as np

SR = 22050
HOP = 512
FPS = SR / HOP


def decode(path):
    raw = subprocess.run(
        ["ffmpeg", "-v", "error", "-i", str(path), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
        capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32)


def onset_envelope(y):
    n = 2048
    win = np.hanning(n).astype(np.float32)
    frames = 1 + (len(y) - n) // HOP
    idx = np.arange(n)[None, :] + HOP * np.arange(frames)[:, None]
    spec = np.abs(np.fft.rfft(y[idx] * win, axis=1))
    logspec = np.log1p(1000 * spec)
    flux = np.maximum(0, np.diff(logspec, axis=0)).sum(axis=1)
    flux = np.concatenate([[0], flux])
    flux -= np.convolve(flux, np.ones(16) / 16, mode="same")
    flux = np.maximum(flux, 0)
    return flux / (flux.max() + 1e-9), spec


def tempo(env):
    env = env - env.mean()
    ac = np.correlate(env, env, mode="full")[len(env) - 1:]
    ac /= ac[0] + 1e-9
    best = None
    for bpm10 in range(800, 1700):
        bpm = bpm10 / 10
        lag = 60 * FPS / bpm
        score = 0
        for k, w in ((1, 1.0), (2, 0.5), (4, 0.5), (8, 0.25)):
            l = lag * k
            i = int(l)
            if i + 1 >= len(ac):
                continue
            f = l - i
            score += w * (ac[i] * (1 - f) + ac[i + 1] * f)
        if best is None or score > best[1]:
            best = (bpm, score)
    return best


def beat_grid(env, bpm):
    period = 60 * FPS / bpm
    phases = np.linspace(0, period, 64, endpoint=False)
    sums = []
    for p in phases:
        pos = np.arange(p, len(env) - 1, period).astype(int)
        sums.append(env[pos].mean())
    sums = np.array(sums)
    p = phases[int(sums.argmax())]
    strength = sums.max() / (env.mean() + 1e-9)
    beats = np.arange(p, len(env) - 1, period) / FPS
    return beats, strength


def main():
    folder = Path(sys.argv[1])
    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    length = float(sys.argv[3]) if len(sys.argv) > 3 else 42.0
    report = []
    for f in sorted(folder.glob("*.mp3")):
        y = decode(f)
        dur = len(y) / SR
        env, spec = onset_envelope(y)
        bpm, tscore = tempo(env)
        if bpm < 95:
            bpm *= 2
        beats, strength = beat_grid(env, bpm)
        sec = int(dur)
        rms = np.array([np.sqrt(np.mean(y[i * SR:(i + 1) * SR] ** 2) + 1e-12) for i in range(sec)])
        db = 20 * np.log10(rms)
        bar = 4 * 60 / bpm
        bars = beats[::4]
        best = None
        for b0 in bars:
            if b0 + length > dur - 1:
                break
            a, b = int(b0), int(b0 + length)
            seg = db[a:b]
            score = seg.mean() - 0.5 * seg.std() + (db[a:a + 3].mean() - db.mean()) * 0.3
            if best is None or score > best[1]:
                best = (b0, score)
        start = float(best[0])
        jumps = []
        for i in range(4, len(bars) - 4):
            before = db[int(bars[i - 4]):int(bars[i])].mean()
            after = db[int(bars[i]):int(min(bars[i + 4], dur))].mean()
            jumps.append((after - before, float(bars[i])))
        jumps.sort(reverse=True)
        drops = sorted(t for _, t in jumps[:3])
        quiet_intro = next((i for i, v in enumerate(db) if v > db.max() - 8), 0)
        name = f.stem
        clip = out / f"{name} - {length:.0f}s.m4a"
        subprocess.run(
            ["ffmpeg", "-v", "error", "-y", "-ss", f"{start:.3f}", "-t", f"{length:.3f}", "-i", str(f),
             "-af", f"afade=t=in:d=0.3,afade=t=out:st={length - 1.5:.3f}:d=1.5,loudnorm=I=-16:TP=-1.5",
             "-c:a", "aac", "-b:a", "192k", str(clip)], check=True)
        report.append({
            "track": name,
            "duration": round(dur, 1),
            "bpm": round(bpm, 1),
            "beat_strength": round(float(strength), 2),
            "bar_seconds": round(bar, 3),
            "first_beat": round(float(beats[0]), 3),
            "loud_from": quiet_intro,
            "clip_start": round(start, 2),
            "energy_jumps": [round(t, 2) for t in drops],
            "mean_db": round(float(db.mean()), 1),
            "dynamic_range_db": round(float(np.percentile(db, 95) - np.percentile(db, 10)), 1),
        })
        np.savetxt(out / f"{name} - beats.txt", beats, fmt="%.3f")
    (out / "scan.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    for r in report:
        print(r)


main()
