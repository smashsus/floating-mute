#!/usr/bin/env python3
"""Generate launcher and notification PNG icons for Floating Mute."""
import math
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

BG = (0x1F, 0x29, 0x37, 255)
WHITE = (255, 255, 255, 255)
SS = 8  # supersampling factor


def speaker_polygon(u):
    """u = pixel size of one 24-unit icon grid cell."""
    pts = [(3, 9), (7, 9), (12, 4), (12, 20), (7, 15), (3, 15)]
    return [(x * u, y * u) for x, y in pts]


def draw_speaker(d, u, waves=True, slash=False, color=WHITE):
    d.polygon(speaker_polygon(u), fill=color)
    if waves:
        w = max(2, int(round(1.6 * u)))
        for r in (4.2, 8.2):
            cx, cy = 12.2 * u, 12.0 * u
            rr = r * u
            box = [cx - rr, cy - rr, cx + rr, cy + rr]
            d.arc(box, start=-48, end=48, fill=color, width=w)
    if slash:
        w = max(2, int(round(1.8 * u)))
        d.line([(4.5 * u, 4.5 * u), (19.5 * u, 19.5 * u)], fill=color, width=w)


def rounded_mask(size, radius):
    m = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(m)
    md.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return m


def launcher_icon(size):
    big = size * SS
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, big - 1, big - 1], radius=int(big * 0.22), fill=BG)
    u = big / 24.0
    # Center the speaker+waves visually (they span roughly x 3..21, y 4..20).
    inner = big * 0.58
    u = inner / 24.0
    ox = (big - 24 * u) / 2.0 + 0.6 * u
    oy = (big - 24 * u) / 2.0 + 0.2 * u
    tmp = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    td = ImageDraw.Draw(tmp)
    draw_speaker(td, u, waves=True, slash=False)
    img.alpha_composite(tmp, (int(round(ox)), int(round(oy))))
    return img.resize((size, size), Image.LANCZOS)


def stat_icon(size):
    big = size * SS
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    u = big / 24.0
    draw_speaker(d, u, waves=False, slash=True)
    return img.resize((size, size), Image.LANCZOS)


LAUNCHER = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
STAT = {"mdpi": 24, "hdpi": 36, "xhdpi": 48, "xxhdpi": 72, "xxxhdpi": 96}

for density, px in LAUNCHER.items():
    out_dir = os.path.join(RES, "mipmap-" + density)
    os.makedirs(out_dir, exist_ok=True)
    launcher_icon(px).save(os.path.join(out_dir, "ic_launcher.png"))

for density, px in STAT.items():
    out_dir = os.path.join(RES, "drawable-" + density)
    os.makedirs(out_dir, exist_ok=True)
    stat_icon(px).save(os.path.join(out_dir, "ic_stat_mute.png"))

print("icons written")
