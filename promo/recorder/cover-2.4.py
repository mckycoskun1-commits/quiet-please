import re
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

raw_dir = Path(sys.argv[1]).resolve()
raw = raw_dir / "raw.mp4"
CUE = 2.7167
marks = {}
for line in (raw_dir / "marks.txt").read_text().splitlines():
    p = line.split()
    marks.setdefault(p[0], int(p[1]))


def still(ms):
    t = CUE + (ms - marks["cue1"]) / 1000
    buf = subprocess.run(["ffmpeg", "-v", "error", "-ss", f"{t:.3f}", "-i", str(raw), "-frames:v", "1",
                          "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], capture_output=True, check=True).stdout
    return Image.frombytes("RGB", (1920, 1080), buf)


def font(size):
    return ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", size)


def panel(key, width, angle):
    im = still(marks[key] + 900).crop((500, 0, 1440, 1080))
    im = im.resize((width, int(width * 1080 / 940)), Image.LANCZOS)
    c = Image.new("RGBA", (im.width + 8, im.height + 8), (255, 255, 255, 255))
    c.paste(im, (4, 4))
    big = Image.new("RGBA", (c.width + 120, c.height + 120), (0, 0, 0, 0))
    big.paste(c, (60, 60))
    return big.rotate(angle, Image.BICUBIC, expand=True)


def drop(base, im, cx, cy):
    a = im.getchannel("A")
    sh = Image.new("RGBA", im.size, (0, 0, 0, 0))
    sh.putalpha(a.filter(ImageFilter.GaussianBlur(18)).point(lambda v: int(v * 0.6)))
    x, y = int(cx - im.width / 2), int(cy - im.height / 2)
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    layer.paste(sh, (x + 12, y + 18))
    layer2 = Image.new("RGBA", base.size, (0, 0, 0, 0))
    layer2.paste(im, (x, y))
    base.alpha_composite(layer)
    base.alpha_composite(layer2)


def text(d, xy, s, size, fill, anchor):
    d.text(xy, s, font=font(size), fill=fill, anchor=anchor, stroke_width=max(4, size // 18), stroke_fill=(16, 16, 16))


GREEN = (91, 227, 125)
WHITE = (255, 255, 255)
land = ImageEnhance.Brightness(still(marks["land"] + 2000)).enhance(0.9)

wide = land.copy().convert("RGBA")
for key, cx, cy, ang in (("theme_ocean", 1660, 560, -9), ("theme_rose", 1480, 550, -3), ("theme_amber", 1290, 560, 4)):
    drop(wide, panel(key, 700, ang), cx, cy)
d = ImageDraw.Draw(wide)
text(d, (70, 400), "Quiet", 190, WHITE, "lm")
text(d, (70, 590), "Please", 190, WHITE, "lm")
text(d, (70, 780), "2.4", 190, GREEN, "lm")
wide.convert("RGB").resize((1280, 720), Image.LANCZOS).save(raw_dir / "cover-2.4-16x9.jpg", quality=92)

tall = land.crop((696, 0, 1304, 1080)).resize((1080, 1920), Image.LANCZOS).convert("RGBA")
for key, cx, cy, ang in (("theme_ocean", 580, 1040, -7), ("theme_rose", 505, 1050, 5), ("theme_amber", 540, 1060, -1)):
    drop(tall, panel(key, 780, ang), cx, cy)
d = ImageDraw.Draw(tall)
text(d, (540, 310), "Quiet Please", 140, WHITE, "mm")
text(d, (540, 455), "2.4", 140, GREEN, "mm")
tall.convert("RGB").save(raw_dir / "cover-2.4-9x16.jpg", quality=92)
