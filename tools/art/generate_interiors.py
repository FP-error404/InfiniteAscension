#!/usr/bin/env python3
"""Draws the six original interior backgrounds (dark violet fantasy pixel art).

Usage: python3 tools/art/generate_interiors.py   (run from the repository root, needs Pillow)

Every interior is 800x450 with the same camera contract as the base world: the safe area
is (80, 45, 640, 360), so landscape phones show roughly y=45..405. The game panel covers
the right side, so the important furniture stays between x=90 and x=510.
Output is deterministic.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

OUT = Path("app/src/main/assets/game/interiors")
W, H = 800, 450
WALL = 150  # floor starts here
SILL = 392  # top of the front wall; furniture stays above it

INK = "#14111f"
STONE = ["#282537", "#3b3952", "#4a4668", "#605d78", "#85819c", "#9a96b0"]
VIOLET = ["#2a1c48", "#3f2a68", "#4e3282", "#644396", "#8a63c4", "#b48cff", "#e6d8ff"]
GOLD = ["#5c4620", "#83672f", "#c4a052", "#ecd488", "#ffe3a0"]
WOOD = ["#2c1d1d", "#422c29", "#53382e", "#6e4a3d", "#94684f", "#b98b66"]
FIRE = ["#7a2a24", "#c2451f", "#f2682f", "#ffb75a", "#ffe3a0"]
TEAL = ["#173235", "#1f4246", "#2f5455", "#356660", "#4f9fb0", "#9fdce0"]
BLUE = ["#181a3d", "#1f2347", "#2f3566", "#4a5394", "#6f74d6"]
METAL = ["#3f4157", "#585b74", "#8c91a2", "#b9bfd6", "#eef1fc"]
RED = ["#5a2234", "#7c2c42", "#a94452", "#d0607a"]
SAND = ["#8a6d45", "#b8965c", "#cbb07c", "#e3cf9f"]


def rgb(color, alpha=255):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (alpha,)


class Scene:
    def __init__(self, seed):
        self.image = Image.new("RGBA", (W, H), rgb(INK))
        self.d = ImageDraw.Draw(self.image)
        self.rng = random.Random(seed)
        self.lights = []

    # ---- primitives -----------------------------------------------------------
    def rect(self, x, y, w, h, fill, outline=None):
        if w <= 0 or h <= 0:
            return
        self.d.rectangle((x, y, x + w - 1, y + h - 1), fill=rgb(fill),
                         outline=rgb(outline) if outline else None)

    def box(self, x, y, w, h, fill, light=None, dark=None):
        """Outlined block with a one pixel highlight (top-left) and shade (bottom-right)."""
        self.rect(x, y, w, h, fill, INK)
        if light:
            self.rect(x + 1, y + 1, w - 2, 1, light)
            self.rect(x + 1, y + 1, 1, h - 2, light)
        if dark:
            self.rect(x + 1, y + h - 2, w - 2, 1, dark)
            self.rect(x + w - 2, y + 1, 1, h - 2, dark)

    def block(self, x, y, w, top, front, ramp):
        """A 3/4 view solid: a lit top face above a darker front face. ramp = dark, mid, light."""
        dark, mid, light = ramp
        self.box(x, y, w, top, mid, light=light)
        self.box(x, y + top - 1, w, front + 1, dark, light=mid)

    def ellipse(self, cx, cy, rx, ry, fill=None, outline=None, width=1):
        self.d.ellipse((cx - rx, cy - ry, cx + rx, cy + ry),
                       fill=rgb(fill) if fill else None,
                       outline=rgb(outline) if outline else None, width=width)

    def poly(self, points, fill, outline=INK):
        self.d.polygon(points, fill=rgb(fill), outline=rgb(outline) if outline else None)

    def line(self, points, color, width=1):
        self.d.line(points, fill=rgb(color), width=width)

    def veil(self, draw, color, alpha):
        layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        draw(ImageDraw.Draw(layer), rgb(color, alpha))
        self.image.alpha_composite(layer)
        self.d = ImageDraw.Draw(self.image)

    def shadow(self, cx, cy, rx, ry, alpha=95):
        self.veil(lambda d, c: d.ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=c),
                  "#07050d", alpha)

    def light(self, cx, cy, radius, color, strength=0.55, squash=0.8):
        """Queued glow, applied after the night tint like the world's glow layer."""
        self.lights.append((cx, cy, radius, color, strength, squash))

    # ---- architecture ----------------------------------------------------------
    def brick_wall(self, tones, mortar, x=0, y=0, w=W, h=WALL, bw=30, bh=14):
        self.rect(x, y, w, h, mortar)
        for row, top in enumerate(range(y, y + h, bh)):
            offset = -(bw // 2) if row % 2 else 0
            for left in range(x + offset, x + w, bw):
                x0, x1 = max(left, x), min(left + bw - 2, x + w - 1)
                y1 = min(top + bh - 2, y + h - 1)
                if x1 - x0 < 2 or y1 - top < 2:
                    continue
                tone = self.rng.choice(tones)
                self.rect(x0, top, x1 - x0 + 1, y1 - top + 1, tone)
                self.rect(x0, top, x1 - x0 + 1, 1, tones[-1])
                if self.rng.random() < 0.18:
                    px = self.rng.randrange(x0, x1)
                    self.rect(px, top + self.rng.randrange(2, max(3, y1 - top)), 3, 1, mortar)

    def plank_floor(self, tones, seam, ph=14):
        self.rect(0, WALL, W, H - WALL, seam)
        for row, top in enumerate(range(WALL, H, ph)):
            x = -self.rng.randrange(60)
            while x < W:
                length = self.rng.randrange(46, 96)
                tone = tones[(row + self.rng.randrange(len(tones))) % len(tones)]
                self.rect(max(x, 0), top, min(x + length, W) - max(x, 0) - 1, ph - 1, tone)
                for _ in range(3):
                    gx = x + self.rng.randrange(4, length - 10)
                    gy = top + self.rng.randrange(2, ph - 3)
                    if 0 <= gx < W - 12:
                        self.rect(gx, gy, self.rng.randrange(5, 12), 1, seam if _ == 0 else tones[0])
                for nx in (x + 3, x + length - 5):
                    if 0 <= nx < W - 2:
                        self.rect(nx, top + 3, 2, 2, seam)
                x += length

    def tile_floor(self, tones, seam, tw=32, th=24, stagger=True):
        self.rect(0, WALL, W, H - WALL, seam)
        for row, top in enumerate(range(WALL, H, th)):
            offset = -(tw // 2) if stagger and row % 2 else 0
            for left in range(offset, W, tw):
                tone = self.rng.choice(tones)
                x0 = max(left, 0)
                self.rect(x0, top, min(left + tw - 1, W) - x0, th - 1, tone)
                self.rect(x0, top, min(left + tw - 1, W) - x0, 1, tones[-1])
                for _ in range(self.rng.randrange(0, 4)):
                    px = self.rng.randrange(x0, max(x0 + 1, min(left + tw - 3, W - 2)))
                    py = self.rng.randrange(top + 2, top + th - 3)
                    self.rect(px, py, 2, 1, seam)

    def frame_room(self, trim, pillar):
        """Shared shell: wall base moulding, floor shadow, side pillars, front wall and door."""
        dark, mid, light = trim
        self.rect(0, WALL - 9, W, 9, mid)
        self.rect(0, WALL - 9, W, 1, light)
        self.rect(0, WALL - 1, W, 1, INK)
        self.rect(0, WALL - 3, W, 2, dark)
        for i, alpha in enumerate((110, 75, 45, 22)):
            self.veil(lambda d, c, i=i: d.rectangle((0, WALL + i * 4, W, WALL + i * 4 + 3), fill=c),
                      "#07050d", alpha)
        for x in (0, W - 62):
            self.brick_wall(pillar[:3], INK, x=x, y=0, w=62, h=H, bw=26, bh=16)
            edge = x + 62 if x == 0 else x - 4
            self.rect(edge, 0, 4, H, pillar[0])
            self.rect(edge + (3 if x == 0 else 0), 0, 1, H, INK)
        for x in (62, W - 80):
            self.veil(lambda d, c, x=x: d.rectangle((x + 4, WALL, x + 14, H), fill=c), "#07050d", 70)
        # front wall with the doorway the player came through
        self.brick_wall(pillar[:3], INK, x=0, y=SILL, w=262, h=H - SILL)
        self.brick_wall(pillar[:3], INK, x=338, y=SILL, w=W - 338, h=H - SILL)
        self.rect(0, SILL - 1, 262, 3, mid)
        self.rect(338, SILL - 1, W - 338, 3, mid)
        for x in (254, 338):
            self.box(x, SILL - 14, 9, 40, mid, light=light, dark=dark)
            self.box(x - 1, SILL - 18, 11, 6, light, dark=dark)
        self.box(272, SILL, 56, 14, WOOD[2], light=WOOD[4], dark=WOOD[1])
        for x in range(276, 324, 6):
            self.rect(x, SILL + 3, 3, 8, WOOD[3])
        self.light(300, SILL + 16, 44, GOLD[2], 0.35, 0.6)

    def column(self, x, ramp):
        dark, mid, light = ramp
        self.shadow(x + 11, WALL + 14, 18, 7)
        self.box(x, 20, 22, WALL - 8, mid, light=light, dark=dark)
        self.rect(x + 7, 22, 2, WALL - 14, dark)
        self.rect(x + 14, 22, 2, WALL - 14, dark)
        self.box(x - 4, 14, 30, 10, light, dark=dark)
        self.box(x - 4, WALL - 2, 30, 14, mid, light=light, dark=dark)

    # ---- shared furniture ------------------------------------------------------
    def banner(self, x, y, w, h, ramp):
        dark, mid, light = ramp
        self.rect(x - 4, y - 4, w + 8, 4, GOLD[2], INK)
        self.poly([(x, y), (x + w - 1, y), (x + w - 1, y + h), (x + w // 2, y + h - 8), (x, y + h)], mid)
        self.rect(x + 1, y + 1, 3, h - 6, light)
        self.rect(x + w - 4, y + 1, 3, h - 6, dark)
        cx = x + w // 2
        self.poly([(cx, y + 9), (cx + 6, y + 17), (cx, y + 25), (cx - 6, y + 17)], GOLD[3])
        for k in range(2):
            top = y + 30 + k * 9
            self.line([(x + 5, top + 6), (cx, top), (x + w - 6, top + 6)], GOLD[2], 2)

    def window(self, x, y, w, h):
        r = w // 2
        self.d.pieslice((x - 4, y - 4, x + w + 3, y + w + 3), 180, 360, fill=rgb(STONE[4]), outline=rgb(INK))
        self.box(x - 4, y + r - 1, w + 8, h - r + 4, STONE[4], light=STONE[5])
        self.d.pieslice((x, y, x + w - 1, y + w - 1), 180, 360, fill=rgb(BLUE[1]))
        self.rect(x, y + r, w, h - r, BLUE[1])
        self.rect(x, y + h - h // 3, w, h // 3, BLUE[2])
        for _ in range(12):
            px, py = x + self.rng.randrange(3, w - 3), y + self.rng.randrange(8, h - 6)
            self.rect(px, py, 1, 1, VIOLET[6])
        self.ellipse(x + w * 2 // 3, y + r - 4, 6, 6, fill=VIOLET[6])
        self.ellipse(x + w * 2 // 3 - 3, y + r - 6, 5, 5, fill=BLUE[1])
        self.rect(x + r - 1, y + 1, 2, h - 1, STONE[1])
        self.rect(x, y + h * 3 // 5, w, 2, STONE[1])
        self.box(x - 8, y + h, w + 16, 6, STONE[4], light=STONE[5], dark=STONE[2])
        self.light(x + r, y + h // 2, w, VIOLET[4], 0.3)

    def torch(self, x, y, flame=FIRE):
        self.box(x - 2, y + 6, 5, 14, WOOD[2], light=WOOD[4])
        self.box(x - 4, y + 4, 9, 5, METAL[1], light=METAL[3])
        self.poly([(x, y - 10), (x + 5, y - 1), (x + 3, y + 4), (x - 3, y + 4), (x - 5, y - 1)], flame[2])
        self.poly([(x, y - 5), (x + 3, y), (x, y + 3), (x - 3, y)], flame[4], outline=None)
        self.light(x, y, 40, flame[2], 0.55)

    def candle(self, x, y, height=9, glow=True):
        self.rect(x - 2, y - height, 4, height, SAND[3], INK)
        self.rect(x - 1, y - height - 4, 2, 4, FIRE[3])
        self.rect(x - 1, y - height - 2, 1, 2, FIRE[4])
        if glow:
            self.light(x, y - height - 2, 18, FIRE[3], 0.45)

    def lantern(self, x, y):
        self.line([(x, 0), (x, y - 9)], INK, 2)
        self.box(x - 7, y - 9, 15, 4, GOLD[2], light=GOLD[3])
        self.box(x - 6, y - 6, 13, 14, FIRE[3], light=FIRE[4], dark=FIRE[2])
        self.rect(x, y - 5, 1, 12, GOLD[1])
        self.box(x - 7, y + 7, 15, 4, GOLD[2], dark=GOLD[0])
        self.light(x, y, 52, FIRE[3], 0.4)

    def plant(self, x, y):
        self.shadow(x, y, 13, 4)
        self.poly([(x - 9, y - 14), (x + 9, y - 14), (x + 6, y), (x - 6, y)], WOOD[3])
        self.box(x - 10, y - 17, 21, 5, WOOD[4], light=WOOD[5])
        for dx, dy, r in ((-7, -23, 7), (6, -24, 8), (-1, -31, 8), (0, -21, 7)):
            self.ellipse(x + dx, y + dy, r, r, fill=TEAL[2], outline=INK)
            self.rect(x + dx - 3, y + dy - 4, 3, 2, TEAL[3])
        self.rect(x + 3, y - 29, 2, 2, VIOLET[5])
        self.rect(x - 8, y - 24, 2, 2, VIOLET[6])

    def barrel(self, x, y, liquid=None):
        self.shadow(x, y, 17, 5)
        self.poly([(x - 12, y - 30), (x + 12, y - 30), (x + 15, y - 15), (x + 12, y),
                   (x - 12, y), (x - 15, y - 15)], WOOD[3])
        for dx in (-7, 0, 7):
            self.rect(x + dx, y - 28, 1, 27, WOOD[1])
        for dy in (-25, -7):
            self.rect(x - 13, y + dy, 27, 3, METAL[1])
            self.rect(x - 13, y + dy, 27, 1, METAL[2])
        self.ellipse(x, y - 30, 12, 4, fill=liquid or WOOD[4], outline=INK)
        if liquid:
            self.rect(x - 6, y - 31, 5, 1, TEAL[5])

    def shelf(self, x, y, w, h, items):
        """Wall shelves filled with books or bottles."""
        self.box(x, y, w, h, WOOD[1], light=WOOD[3], dark=WOOD[0])
        rows = max(1, (h - 8) // 22)
        for row in range(rows):
            base = y + 24 + row * 22
            cursor = x + 5
            while cursor < x + w - 10:
                if items == "books":
                    bw, bh = self.rng.randrange(4, 8), self.rng.randrange(13, 19)
                    color = self.rng.choice([VIOLET[3], RED[2], TEAL[3], BLUE[3], GOLD[1], VIOLET[4]])
                    self.rect(cursor, base - bh, bw, bh, color, INK)
                    self.rect(cursor + 1, base - bh + 3, bw - 2, 1, GOLD[3])
                    cursor += bw - 1 + (4 if self.rng.random() < 0.12 else 0)
                else:
                    color = self.rng.choice([VIOLET[5], TEAL[4], RED[3], GOLD[3], BLUE[4]])
                    self.flask(cursor + 5, base, color, self.rng.randrange(3))
                    cursor += self.rng.randrange(12, 17)
            self.box(x + 2, base, w - 4, 4, WOOD[4], light=WOOD[5])

    def flask(self, x, y, liquid, shape):
        if shape == 0:  # round bottom
            self.ellipse(x, y - 6, 5, 5, fill=METAL[3], outline=INK)
            self.d.chord((x - 4, y - 10, x + 4, y - 2), 0, 180, fill=rgb(liquid))
            self.box(x - 2, y - 15, 5, 6, METAL[3])
        elif shape == 1:  # cone
            self.poly([(x - 2, y - 14), (x + 2, y - 14), (x + 6, y - 1), (x - 6, y - 1)], METAL[3])
            self.poly([(x - 3, y - 6), (x + 3, y - 6), (x + 4, y - 2), (x - 4, y - 2)], liquid, outline=None)
        else:  # tall jar
            self.box(x - 4, y - 13, 9, 13, METAL[3])
            self.rect(x - 3, y - 8, 7, 7, liquid)
        self.rect(x - 2, y - (17 if shape == 0 else 16), 5, 3, WOOD[4], INK)
        self.rect(x - 2, y - 8, 1, 3, METAL[4])

    def table(self, x, y, w, depth, leg=16, ramp=(WOOD[2], WOOD[3], WOOD[5])):
        self.shadow(x + w // 2, y + depth + leg - 1, w // 2 + 6, 8)
        for lx in (x + 3, x + w - 9):
            self.box(lx, y + depth, 7, leg, WOOD[1], light=WOOD[2])
        self.block(x, y, w, depth, 6, ramp)

    def round_table(self, x, y):
        self.shadow(x, y + 16, 30, 9)
        self.box(x - 4, y, 9, 16, WOOD[1], light=WOOD[3])
        self.ellipse(x, y + 1, 28, 13, fill=WOOD[1], outline=INK)
        self.ellipse(x, y - 3, 28, 13, fill=WOOD[3], outline=INK)
        self.ellipse(x, y - 4, 22, 9, outline=WOOD[4])
        for dx, color in ((-12, GOLD[2]), (9, METAL[2])):
            self.box(x + dx, y - 14, 8, 10, color, light=GOLD[3] if color == GOLD[2] else METAL[4])
            self.box(x + dx + 7, y - 12, 4, 6, color)
        self.candle(x - 1, y - 2, 8)

    def stool(self, x, y):
        self.shadow(x, y + 9, 10, 4)
        self.box(x - 6, y - 1, 3, 10, WOOD[1])
        self.box(x + 4, y - 1, 3, 10, WOOD[1])
        self.ellipse(x, y - 1, 9, 5, fill=WOOD[4], outline=INK)

    def rug(self, x, y, w, h, ramp):
        dark, mid, light = ramp
        self.box(x, y, w, h, mid, light=light, dark=dark)
        self.rect(x + 5, y + 5, w - 10, h - 10, dark)
        self.rect(x + 7, y + 7, w - 14, h - 14, mid)
        self.d.rectangle((x + 3, y + 3, x + w - 4, y + h - 4), outline=rgb(GOLD[2]))
        cx, cy = x + w // 2, y + h // 2
        for py in range(y + 22, y + h - 18, 30):
            for px in range(x + 22, x + w - 18, 30):
                self.poly([(px, py - 5), (px + 5, py), (px, py + 5), (px - 5, py)], dark, outline=None)
                self.rect(px - 1, py - 1, 2, 2, GOLD[2])
        self.ellipse(cx, cy, min(w, h) // 6, min(w, h) // 8, outline=light, width=2)
        for px in range(x + 4, x + w - 3, 6):
            self.rect(px, y - 3, 2, 3, GOLD[2])
            self.rect(px, y + h, 2, 3, GOLD[2])

    def crystal(self, x, y, h, glow=True, ramp=(VIOLET[3], VIOLET[4], VIOLET[5])):
        w = max(5, h // 3)
        dark, mid, light = ramp
        self.poly([(x, y - h), (x + w, y - h * 2 // 3), (x + w * 2 // 3, y), (x - w * 2 // 3, y),
                   (x - w, y - h * 2 // 3)], mid)
        self.poly([(x, y - h + 1), (x - w + 1, y - h * 2 // 3), (x - w * 2 // 3 + 1, y - 1), (x, y - 1)],
                  light, outline=None)
        self.poly([(x, y - h // 2), (x + w - 1, y - h * 2 // 3), (x + w * 2 // 3 - 1, y - 1), (x, y - 1)],
                  dark, outline=None)
        self.line([(x - 1, y - h + 4), (x - 1, y - h // 2)], VIOLET[6])
        if glow:
            self.light(x, y - h // 2, h + 8, mid, 0.5)

    def weapon(self, x, y, kind):
        """Hanging or racked weapons, hilt at the bottom."""
        if kind == "sword":
            self.box(x - 2, y - 44, 5, 34, METAL[3], light=METAL[4])
            self.poly([(x - 2, y - 44), (x, y - 49), (x + 2, y - 44)], METAL[3])
            self.box(x - 6, y - 11, 13, 4, GOLD[2], light=GOLD[3])
            self.box(x - 2, y - 8, 5, 9, WOOD[2])
        elif kind == "spear":
            self.box(x - 1, y - 48, 4, 49, WOOD[4], light=WOOD[5])
            self.poly([(x, y - 62), (x + 6, y - 52), (x + 1, y - 46), (x - 4, y - 52)], METAL[3])
            self.rect(x - 2, y - 46, 6, 3, VIOLET[4], INK)
        else:  # axe
            self.box(x - 1, y - 46, 4, 47, WOOD[3], light=WOOD[5])
            self.poly([(x + 2, y - 46), (x + 12, y - 52), (x + 14, y - 38), (x + 2, y - 34)], METAL[2])
            self.line([(x + 12, y - 50), (x + 13, y - 39)], METAL[4])

    def shield(self, x, y):
        self.poly([(x - 14, y - 16), (x + 14, y - 16), (x + 12, y + 4), (x, y + 18), (x - 12, y + 4)], VIOLET[3])
        self.line([(x - 12, y - 14), (x - 10, y + 3), (x, y + 15)], VIOLET[5])
        self.poly([(x, y - 10), (x + 7, y), (x, y + 9), (x - 7, y)], GOLD[2])
        self.rect(x - 14, y - 18, 29, 3, GOLD[2], INK)

    def fireplace(self, x, y, w, h):
        self.box(x, y, w, h, STONE[3], light=STONE[5], dark=STONE[1])
        for row in range(y + 8, y + h - 4, 11):
            self.rect(x + 2, row, w - 4, 1, STONE[1])
        self.box(x - 6, y - 8, w + 12, 10, WOOD[3], light=WOOD[5], dark=WOOD[1])
        ix, iw, ih = x + 12, w - 24, h - 20
        self.d.pieslice((ix, y + h - ih - 1, ix + iw, y + h - ih + iw // 2 + 12), 180, 360, fill=rgb(INK))
        self.rect(ix, y + h - ih + iw // 4 + 4, iw + 1, ih - iw // 4 - 4, INK)
        base = y + h - 6
        for _ in range(16):
            fx = self.rng.randrange(ix + 5, ix + iw - 5)
            fh = self.rng.randrange(10, max(12, ih - 14))
            self.poly([(fx - 6, base), (fx, base - fh), (fx + 6, base)], self.rng.choice(FIRE[1:4]), outline=None)
        for _ in range(7):
            fx = self.rng.randrange(ix + 9, ix + iw - 9)
            self.poly([(fx - 4, base), (fx, base - self.rng.randrange(8, 18)), (fx + 4, base)], FIRE[4], outline=None)
        self.box(ix + 3, base, iw - 6, 6, WOOD[1], light=WOOD[3])
        self.light(x + w // 2, y + h - 14, w, FIRE[2], 0.65)
        self.light(x + w // 2, y + h + 14, w, FIRE[3], 0.3, 0.45)

    # ---- finishing ---------------------------------------------------------------
    def finish(self, path, tint="#e4defa"):
        base = ImageChops.multiply(self.image.convert("RGB"), Image.new("RGB", (W, H), rgb(tint)[:3]))
        for cx, cy, radius, color, strength, squash in self.lights:
            layer = Image.new("RGB", (W, H))
            draw = ImageDraw.Draw(layer)
            # Banded falloff keeps the glow looking like pixel art instead of a blur.
            for step, level in ((1.0, 0.16), (0.74, 0.30), (0.5, 0.46), (0.28, 0.66)):
                r = radius * step
                shade = tuple(int(c * strength * level) for c in rgb(color)[:3])
                draw.ellipse((cx - r, cy - r * squash, cx + r, cy + r * squash), fill=shade)
            base = ImageChops.screen(base, layer)
        vignette = Image.new("L", (W, H), 0)
        draw = ImageDraw.Draw(vignette)
        for i in range(8):
            inset = i * 16
            draw.ellipse((-150 + inset * 1.6, -120 + inset, W + 150 - inset * 1.6, H + 120 - inset),
                         fill=int(255 * (0.56 + 0.44 * i / 7)))
        outside = Image.new("RGB", (W, H), rgb("#07050d")[:3])
        dimmed = Image.blend(base, outside, 0.6)
        mask = vignette.point(lambda v: v if v else 110)
        result = Image.composite(base, dimmed, mask).convert("RGBA")
        # A limited palette keeps files small and the pixel style crisp.
        result = result.convert("RGB").quantize(colors=200, method=Image.Quantize.MEDIANCUT,
                                                 dither=Image.Dither.NONE)
        path.parent.mkdir(parents=True, exist_ok=True)
        result.save(path, optimize=True)


# ======================================================================= rooms
def lobby():
    s = Scene(11)
    s.brick_wall([STONE[2], "#47436a", "#4f4a70"], STONE[0])
    s.plank_floor([WOOD[2], "#5b3d33", "#4e342c"], WOOD[0])
    s.frame_room((GOLD[0], WOOD[3], GOLD[2]), [STONE[1], STONE[2], STONE[3]])
    s.box(0, 0, W, 16, WOOD[2], light=WOOD[4], dark=WOOD[0])
    for x in (88, 500, 690):
        s.column(x, (STONE[2], STONE[3], STONE[4]))
    s.window(271, 54, 58, 76)
    for x in (222, 348):
        s.banner(x, 54, 30, 72, (VIOLET[1], VIOLET[3], VIOLET[4]))
    s.weapon(136, 100, "sword")
    s.weapon(184, 100, "sword")
    s.fireplace(120, 90, 80, 58)
    s.shield(160, 62)
    # notice board: pinned parchments with simple marks, no lettering
    s.box(394, 56, 96, 74, WOOD[3], light=WOOD[5], dark=WOOD[1])
    s.rect(399, 61, 86, 64, WOOD[2])
    for px, py, mark in ((404, 66, "sword"), (432, 70, "gem"), (460, 65, "skull"), (416, 96, "gem"), (452, 98, "sword")):
        s.box(px, py, 22, 25, SAND[3], light="#f2e4bd", dark=SAND[1])
        s.rect(px + 10, py - 2, 3, 3, RED[2], INK)
        if mark == "sword":
            s.line([(px + 6, py + 19), (px + 16, py + 6)], METAL[1], 2)
            s.line([(px + 6, py + 13), (px + 12, py + 19)], WOOD[2], 2)
        elif mark == "gem":
            s.poly([(px + 11, py + 6), (px + 17, py + 12), (px + 11, py + 20), (px + 5, py + 12)], VIOLET[4])
        else:
            s.ellipse(px + 11, py + 11, 5, 5, fill=METAL[3], outline=INK)
            s.rect(px + 8, py + 16, 7, 4, METAL[3], INK)
            s.rect(px + 8, py + 10, 2, 2, INK)
            s.rect(px + 12, py + 10, 2, 2, INK)
    s.shelf(560, 54, 110, 78, "bottles")
    s.torch(104, 84)
    s.torch(508, 112)
    # carpet from the door to the reception desk
    s.rug(266, 214, 68, 174, (VIOLET[1], VIOLET[2], VIOLET[4]))
    # reception desk
    s.shadow(300, 214, 92, 11)
    s.block(222, 160, 156, 18, 34, (WOOD[2], WOOD[3], WOOD[5]))
    s.rect(224, 178, 152, 3, GOLD[2])
    for x in (232, 278, 324):
        s.box(x, 186, 42, 20, WOOD[3], light=WOOD[4], dark=WOOD[1])
        s.poly([(x + 21, 189), (x + 27, 196), (x + 21, 203), (x + 15, 196)], GOLD[2])
    s.box(246, 152, 28, 14, VIOLET[3], light=VIOLET[5])  # guild ledger
    s.rect(248, 154, 11, 9, SAND[3])
    s.rect(261, 154, 11, 9, SAND[2])
    s.candle(350, 166, 12)
    s.ellipse(322, 163, 6, 4, fill=GOLD[3], outline=INK)  # bell
    s.rect(321, 155, 3, 5, GOLD[2], INK)
    for tx, ty in ((142, 300), (456, 316)):
        s.round_table(tx, ty)
        s.stool(tx - 40, ty + 8)
        s.stool(tx + 40, ty + 8)
        s.stool(tx, ty + 34)
    s.plant(96, 196)
    s.plant(518, 196)
    s.plant(232, 388)
    s.plant(368, 388)
    s.barrel(96, 372)
    s.barrel(124, 384)
    for x, y in ((214, 66), (386, 66)):
        s.lantern(x, y)
    for x, y in ((600, 230), (650, 330)):
        s.round_table(x, y)
        s.stool(x - 40, y + 8)
        s.stool(x + 40, y + 8)
    s.plant(710, 196)
    s.light(300, 260, 190, GOLD[2], 0.2, 0.6)
    s.finish(OUT / "lobby.png")


def training():
    s = Scene(23)
    s.brick_wall(["#4a3f4e", "#54485a", "#443a4a"], "#2a2130")
    s.tile_floor(["#5d4f5c", "#66566276"[:7], "#574a57"], "#3c303d", tw=28, th=22)
    s.frame_room((WOOD[1], WOOD[3], WOOD[5]), ["#3a2f3d", "#473846", "#574654"])
    s.box(0, 0, W, 18, WOOD[3], light=WOOD[4], dark=WOOD[1])
    for x in (96, 236, 384, 512, 700):
        s.box(x, 0, 14, WALL - 6, WOOD[3], light=WOOD[5], dark=WOOD[1])
        s.line([(x, 46), (x - 22, 18)], WOOD[2], 6)
        s.line([(x + 13, 46), (x + 35, 18)], WOOD[2], 6)
    # archery targets
    for tx in (150, 196):
        s.box(tx - 3, 112, 6, 30, WOOD[2])
        for r, color in ((22, SAND[2]), (18, RED[2]), (13, SAND[3]), (8, RED[2]), (3, GOLD[3])):
            s.ellipse(tx, 96, r, r, fill=color, outline=INK if r == 22 else None)
        s.line([(tx + 4, 92), (tx + 17, 78)], WOOD[5], 2)
        s.rect(tx + 16, 74, 5, 5, VIOLET[5], INK)
    # weapon rack
    s.box(262, 76, 100, 8, WOOD[4], light=WOOD[5])
    s.box(262, 128, 100, 8, WOOD[4], light=WOOD[5])
    for i, kind in enumerate(("sword", "spear", "axe", "sword", "spear", "sword")):
        s.weapon(272 + i * 16, 138, kind)
    s.shield(430, 74)
    s.shield(476, 74)
    s.box(406, 100, 96, 7, WOOD[4], light=WOOD[5])
    for x in (414, 434, 454, 474):
        s.weapon(x, 140, "spear")
    s.torch(112, 72)
    s.torch(236, 72)
    s.torch(392, 72)
    # sparring ring
    s.shadow(300, 290, 130, 74, 45)
    s.box(186, 222, 228, 132, SAND[1], light=SAND[2], dark=SAND[0])
    for _ in range(420):
        px, py = s.rng.randrange(190, 410), s.rng.randrange(226, 350)
        s.rect(px, py, 2, 1, s.rng.choice([SAND[0], SAND[2]]))
    s.ellipse(300, 288, 62, 38, outline=SAND[3], width=3)
    s.line([(300, 250), (300, 326)], SAND[3], 2)
    for x, y in ((186, 222), (408, 222), (186, 348), (408, 348)):
        s.box(x - 2, y - 24, 10, 30, WOOD[3], light=WOOD[5], dark=WOOD[1])
        s.box(x - 3, y - 29, 12, 7, GOLD[2], light=GOLD[3])
    for y in (206, 214):
        s.line([(192, y), (408, y)], RED[2], 2)
    # training dummies
    for x, y in ((112, 236), (112, 318), (472, 232)):
        s.shadow(x, y + 2, 20, 6)
        s.box(x - 3, y - 18, 7, 20, WOOD[2], light=WOOD[4])
        s.box(x - 18, y - 36, 37, 7, WOOD[4], light=WOOD[5])
        s.box(x - 10, y - 42, 21, 27, SAND[1], light=SAND[2], dark=SAND[0])
        s.ellipse(x, y - 50, 9, 9, fill=SAND[2], outline=INK)
        s.rect(x - 4, y - 52, 2, 2, INK)
        s.rect(x + 3, y - 52, 2, 2, INK)
        s.ellipse(x, y - 30, 7, 7, fill=RED[2], outline=INK)
        s.ellipse(x, y - 30, 2, 2, fill=GOLD[3])
        s.box(x - 12, y - 1, 25, 6, WOOD[3], light=WOOD[5])
    # punching bag on a frame
    s.shadow(476, 344, 26, 8)
    s.box(498, 252, 7, 92, WOOD[2], light=WOOD[4])
    s.box(470, 252, 35, 7, WOOD[3], light=WOOD[5])
    s.line([(477, 259), (477, 278)], METAL[2], 2)
    s.box(467, 276, 21, 46, RED[1], light=RED[2], dark=RED[0])
    for dy in (288, 308):
        s.rect(468, dy, 19, 2, GOLD[2])
    # bench, weights, water barrel
    s.table(100, 372, 88, 12, leg=10)
    for x in (384, 412, 440):
        s.shadow(x, 384, 13, 4)
        s.ellipse(x - 8, 376, 6, 8, fill=METAL[1], outline=INK)
        s.ellipse(x + 8, 376, 6, 8, fill=METAL[1], outline=INK)
        s.box(x - 6, 374, 13, 4, METAL[2], light=METAL[3])
    s.barrel(216, 386, liquid=TEAL[4])
    s.barrel(500, 196)
    for x in (600, 660):
        s.shield(x, 76)
        s.weapon(x, 138, "axe")
    s.barrel(600, 232)
    s.barrel(636, 244)
    s.light(300, 280, 170, GOLD[2], 0.2, 0.6)
    s.finish(OUT / "training.png")


def synthesis():
    s = Scene(37)
    s.brick_wall([VIOLET[1], "#443069", "#3a2760"], VIOLET[0])
    s.tile_floor(["#302b49", "#363054", "#2c2844"], "#1f1b33", tw=34, th=26, stagger=False)
    s.frame_room((GOLD[0], VIOLET[2], GOLD[2]), [STONE[0], STONE[1], STONE[2]])
    s.box(0, 0, W, 14, STONE[2], light=STONE[4], dark=STONE[0])
    s.shelf(92, 52, 112, 92, "books")
    s.shelf(398, 52, 112, 92, "books")
    s.window(270, 54, 60, 72)
    s.shelf(216, 66, 44, 72, "bottles")
    s.shelf(340, 66, 46, 72, "bottles")
    # hanging dried herbs
    for x in (222, 238, 354, 372):
        s.line([(x, 14), (x, 50)], WOOD[4])
        for dx, dy in ((-4, 54), (3, 56), (0, 60), (-2, 65)):
            s.poly([(x + dx, dy - 8), (x + dx + 4, dy), (x + dx - 4, dy)], TEAL[3])
    s.shelf(576, 52, 96, 92, "books")
    # inlaid floor circle
    for rx, ry, color in ((128, 78, VIOLET[2]), (120, 72, VIOLET[3]), (92, 54, VIOLET[2])):
        s.ellipse(300, 270, rx, ry, outline=color, width=2)
    for k in range(12):
        a = math.tau * k / 12
        s.line([(300 + 92 * math.cos(a), 270 + 54 * math.sin(a)),
                (300 + 120 * math.cos(a), 270 + 72 * math.sin(a))], VIOLET[3], 2)
    # synthesis table: round stone altar with a floating catalyst
    s.shadow(300, 300, 72, 18)
    s.ellipse(300, 286, 62, 26, fill=STONE[1], outline=INK)
    s.rect(238, 262, 125, 24, STONE[2])
    s.line([(238, 262), (238, 286)], INK)
    s.line([(362, 262), (362, 286)], INK)
    for x in (254, 280, 320, 346):
        s.poly([(x, 270), (x + 5, 279), (x, 288), (x - 5, 279)], VIOLET[4])
    s.ellipse(300, 260, 62, 26, fill=STONE[3], outline=INK)
    s.ellipse(300, 260, 54, 21, outline=GOLD[2], width=2)
    s.ellipse(300, 260, 40, 15, outline=VIOLET[5], width=1)
    s.line([(264, 260), (300, 247), (336, 260), (300, 273), (264, 260)], VIOLET[5])
    s.line([(275, 252), (325, 252), (325, 268), (275, 268), (275, 252)], VIOLET[5])
    s.crystal(300, 244, 40)
    for x, y in ((262, 254), (338, 254), (300, 278)):
        s.ellipse(x, y, 5, 3, fill=VIOLET[6], outline=INK)
    s.light(300, 236, 92, VIOLET[5], 0.55)
    # alchemy bench with glassware and copper tubing
    s.table(92, 222, 110, 22, leg=22)
    for i, color in enumerate((TEAL[4], VIOLET[5], RED[3], GOLD[3], BLUE[4])):
        s.flask(108 + i * 20, 236, color, i % 3)
    s.line([(108, 218), (108, 204), (148, 204), (148, 220)], GOLD[2], 3)
    s.line([(148, 210), (188, 210), (188, 222)], GOLD[2], 3)
    s.table(96, 330, 92, 20, leg=18)
    s.box(108, 322, 30, 16, VIOLET[3], light=VIOLET[5])
    s.rect(110, 324, 12, 11, SAND[3])
    s.rect(124, 324, 12, 11, SAND[2])
    s.flask(154, 344, TEAL[4], 0)
    s.candle(176, 342, 12)
    # bubbling cauldron
    s.shadow(462, 340, 40, 12)
    for x in (436, 484):
        s.box(x, 326, 7, 16, STONE[1])
    s.ellipse(462, 312, 32, 27, fill="#241f33", outline=INK)
    s.ellipse(462, 291, 30, 10, fill=METAL[1], outline=INK)
    s.ellipse(462, 291, 24, 7, fill=VIOLET[5])
    for x, y, r in ((450, 278, 4), (470, 268, 5), (459, 254, 3), (478, 284, 2)):
        s.ellipse(x, y, r, r, outline=VIOLET[6])
    s.light(462, 288, 56, VIOLET[5], 0.55)
    for x, y in ((214, 196), (386, 196), (214, 372), (386, 372)):
        s.shadow(x, y + 2, 13, 4)
        s.box(x - 9, y - 10, 19, 12, STONE[3], light=STONE[5], dark=STONE[1])
        s.crystal(x, y - 8, 28)
    s.table(440, 184, 70, 14, leg=14)
    for x in (452, 470, 492):
        s.flask(x, 192, s.rng.choice([VIOLET[5], TEAL[4], RED[3]]), 2)
    for x, y in ((140, 382), (164, 388)):
        s.barrel(x, y, liquid=VIOLET[4])
    for x in (600, 668):
        s.crystal(x, 250, 46)
    s.table(590, 320, 100, 20)
    s.torch(76, 76, flame=["", "", VIOLET[4], "", VIOLET[6]])
    s.torch(530, 76, flame=["", "", VIOLET[4], "", VIOLET[6]])
    s.finish(OUT / "synthesis.png")


def blacksmith():
    s = Scene(41)
    s.brick_wall(["#403d52", "#47425a", "#383449"], "#1f1c2f")
    s.tile_floor(["#3d3846", "#453f4e", "#38333f"], "#231f2a", tw=30, th=22)
    s.frame_room((WOOD[0], WOOD[2], WOOD[4]), ["#282537", "#312e47", "#403d52"])
    s.box(0, 0, W, 16, WOOD[2], light=WOOD[3], dark=WOOD[0])
    for _ in range(26):
        x, y = s.rng.randrange(130, 340), s.rng.randrange(158, 260)
        s.veil(lambda d, c, x=x, y=y: d.ellipse((x, y, x + 18, y + 8), fill=c), "#0b0710", 80)
    # forge: chimney hood over a wide fire pit
    s.poly([(176, 16), (284, 16), (306, 66), (154, 66)], STONE[2])
    for y in (30, 46):
        s.line([(170 - (y - 30) // 2, y), (290 + (y - 30) // 2, y)], STONE[1], 2)
    s.box(150, 62, 162, 12, METAL[1], light=METAL[3], dark=METAL[0])
    s.fireplace(166, 96, 130, 72)
    s.rect(182, 74, 6, 20, STONE[1], INK)
    s.rect(272, 74, 6, 20, STONE[1], INK)
    s.light(230, 140, 170, FIRE[2], 0.4)
    # bellows
    s.shadow(132, 186, 30, 8)
    s.poly([(104, 156), (156, 166), (156, 180), (104, 188)], WOOD[3])
    for x in (116, 128, 140):
        s.line([(x, 160), (x, 184)], WOOD[1], 2)
    s.box(154, 169, 18, 6, METAL[1], light=METAL[3])
    s.box(96, 166, 10, 12, WOOD[4], light=WOOD[5])
    # tool wall
    s.box(336, 52, 150, 86, WOOD[2], light=WOOD[4], dark=WOOD[0])
    s.box(344, 62, 134, 5, METAL[1], light=METAL[3])
    for x, head in ((356, "hammer"), (380, "tongs"), (404, "hammer"), (428, "tongs")):
        if head == "hammer":
            s.box(x - 2, 68, 5, 42, WOOD[4], light=WOOD[5])
            s.box(x - 9, 98, 19, 12, METAL[2], light=METAL[4], dark=METAL[0])
        else:
            s.line([(x - 6, 66), (x + 3, 112)], METAL[2], 3)
            s.line([(x + 6, 66), (x - 3, 112)], METAL[2], 3)
            s.ellipse(x, 90, 2, 2, fill=METAL[4])
    s.weapon(452, 128, "sword")
    s.weapon(468, 128, "axe")
    s.torch(120, 70)
    s.torch(510, 70)
    # anvil on a stump
    s.shadow(302, 296, 44, 12)
    s.box(286, 270, 34, 26, WOOD[3], light=WOOD[5], dark=WOOD[1])
    s.ellipse(303, 270, 17, 5, fill=WOOD[4], outline=INK)
    s.box(292, 256, 22, 14, METAL[0], light=METAL[2])
    s.poly([(266, 240), (330, 240), (330, 252), (314, 258), (290, 258), (282, 250), (266, 246)], METAL[1])
    s.rect(269, 241, 60, 3, METAL[3])
    s.box(300, 232, 26, 8, FIRE[3], light=FIRE[4], dark=FIRE[2])  # hot ingot
    s.light(313, 236, 34, FIRE[3], 0.6)
    s.line([(276, 238), (254, 222)], WOOD[4], 4)
    s.box(244, 214, 18, 11, METAL[2], light=METAL[4])
    # quench barrel, coal, ingots, workbench
    s.barrel(378, 284, liquid=TEAL[4])
    s.shadow(122, 262, 34, 10)
    for _ in range(40):
        x, y = s.rng.randrange(96, 146), s.rng.randrange(238, 260)
        if abs(x - 121) < 28 - (258 - y):
            s.ellipse(x, y, 6, 5, fill=s.rng.choice(["#1d141c", "#282537", "#3b3952"]), outline=INK)
    s.table(92, 318, 108, 24, leg=18, ramp=(WOOD[1], WOOD[3], WOOD[4]))
    for row, count in enumerate((3, 2)):
        for i in range(count):
            x, y = 104 + i * 22 + row * 11, 326 - row * 7
            s.poly([(x + 3, y), (x + 17, y), (x + 20, y + 8), (x, y + 8)], METAL[2])
            s.rect(x + 4, y + 1, 12, 2, METAL[4])
    s.box(172, 320, 16, 14, METAL[1], light=METAL[3])
    # equipment area: four empty display stands, ready for a later equipment system
    s.box(394, 298, 122, 90, "#2a2636", light=STONE[3], dark=STONE[0])
    s.d.rectangle((398, 302, 511, 383), outline=rgb(GOLD[1]))
    for x, y in ((424, 334), (484, 334), (424, 374), (484, 374)):
        s.shadow(x, y + 1, 21, 6)
        s.block(x - 18, y - 16, 37, 8, 8, (STONE[1], STONE[3], STONE[5]))
        s.ellipse(x, y - 12, 9, 3, outline=GOLD[2])
    # armour mannequins and racks
    for x in (430, 488):
        s.shadow(x, 232, 20, 6)
        s.box(x - 2, 206, 5, 26, WOOD[2])
        s.box(x - 11, 228, 23, 5, WOOD[3], light=WOOD[5])
        s.poly([(x - 16, 180), (x + 16, 180), (x + 11, 212), (x - 11, 212)], METAL[1])
        s.line([(x - 12, 183), (x - 8, 209)], METAL[3], 2)
        s.line([(x, 182), (x, 210)], METAL[0])
        s.ellipse(x - 15, 183, 7, 7, fill=METAL[2], outline=INK)
        s.ellipse(x + 15, 183, 7, 7, fill=METAL[2], outline=INK)
        s.ellipse(x, 171, 8, 9, fill=METAL[2], outline=INK)
        s.rect(x - 5, 170, 11, 3, INK)
        s.rect(x - 1, 158, 3, 6, VIOLET[4], INK)
    s.barrel(96, 382)
    for x in (600, 640, 680):
        s.weapon(x, 136, "sword")
    s.barrel(600, 240)
    s.barrel(660, 340)
    s.table(586, 270, 100, 20)
    s.finish(OUT / "blacksmith.png")


def recreation():
    s = Scene(53)
    s.brick_wall(["#4a3a4e", "#554358", "#443547"], "#2b2030")
    s.plank_floor(["#6a4a3e", "#735043", "#614437"], "#3a2723")
    s.frame_room((WOOD[2], WOOD[4], WOOD[5]), ["#3a2f3d", "#473846", "#574654"])
    s.box(0, 0, W, 16, WOOD[3], light=WOOD[4], dark=WOOD[1])
    s.window(120, 56, 54, 72)
    s.window(426, 56, 54, 72)
    s.fireplace(252, 70, 96, 78)
    s.banner(206, 56, 26, 66, (TEAL[1], TEAL[2], TEAL[3]))
    s.banner(368, 56, 26, 66, (TEAL[1], TEAL[2], TEAL[3]))
    s.candle(268, 62, 10)
    s.candle(334, 62, 14)
    s.box(286, 46, 30, 16, GOLD[1], light=GOLD[3])
    s.shelf(578, 52, 92, 92, "books")
    for x in (96, 196, 404, 504):
        s.lantern(x, 62)
    # beds along the left wall
    for y, blanket in ((168, (VIOLET[2], VIOLET[3], VIOLET[4])), (244, (BLUE[1], BLUE[2], BLUE[3])),
                       (320, (TEAL[1], TEAL[2], TEAL[3]))):
        s.shadow(134, y + 58, 52, 9)
        s.box(84, y, 12, 60, WOOD[3], light=WOOD[5], dark=WOOD[1])
        s.box(94, y + 10, 88, 46, WOOD[2], light=WOOD[4])
        s.box(96, y + 8, 84, 40, SAND[3], light="#f4ead0", dark=SAND[2])
        s.box(100, y + 14, 22, 28, METAL[4], dark=METAL[3])
        s.box(126, y + 6, 56, 44, blanket[1], light=blanket[2], dark=blanket[0])
        s.rect(128, y + 8, 5, 40, blanket[2])
        s.rect(160, y + 7, 2, 42, GOLD[2])
        s.box(180, y + 6, 8, 52, WOOD[3], light=WOOD[5])
    # lounge: rug, couch, tea table
    s.rug(212, 196, 176, 108, (RED[0], RED[1], RED[2]))
    s.shadow(300, 214, 74, 10)
    s.box(232, 164, 136, 30, VIOLET[2], light=VIOLET[4], dark=VIOLET[1])
    s.box(232, 188, 136, 22, VIOLET[3], light=VIOLET[5], dark=VIOLET[1])
    for x in (277, 322):
        s.rect(x, 190, 1, 18, VIOLET[1])
    for x in (222, 366):
        s.box(x, 176, 14, 36, VIOLET[2], light=VIOLET[4], dark=VIOLET[1])
    s.box(244, 178, 24, 18, GOLD[2], light=GOLD[3], dark=GOLD[1])
    s.box(332, 178, 24, 18, TEAL[3], light=TEAL[4], dark=TEAL[1])
    s.table(258, 244, 84, 24, leg=10)
    s.ellipse(286, 250, 10, 8, fill=METAL[3], outline=INK)
    s.line([(295, 248), (304, 243)], METAL[2], 3)
    s.rect(283, 240, 6, 3, METAL[4], INK)
    for x in (312, 326):
        s.box(x, 250, 8, 8, TEAL[4], light=TEAL[5])
    s.stool(232, 262)
    s.stool(368, 262)
    # hot spring bath
    s.shadow(448, 356, 80, 18)
    s.ellipse(448, 322, 74, 50, fill=STONE[2], outline=INK)
    s.ellipse(448, 318, 74, 50, fill=STONE[4], outline=INK)
    s.ellipse(448, 320, 62, 40, fill=TEAL[4], outline=INK)
    s.ellipse(448, 322, 46, 28, outline=TEAL[5])
    s.ellipse(436, 312, 18, 9, outline=TEAL[5])
    for k in range(14):
        a = math.tau * k / 14
        x, y = 448 + 68 * math.cos(a), 318 + 45 * math.sin(a)
        s.ellipse(x, y, 7, 5, fill=STONE[3 + k % 2], outline=INK)
        s.rect(int(x) - 3, int(y) - 3, 3, 1, STONE[5])
    for x, y in ((428, 326), (474, 310), (458, 340)):
        s.ellipse(x, y, 3, 2, fill=VIOLET[5])
    for x in (420, 446, 476):
        for k in range(4):
            y = 300 - k * 12
            s.veil(lambda d, c, x=x, y=y, k=k: d.ellipse((x - 6 + (k % 2) * 6, y - 5, x + 8 + (k % 2) * 6, y + 3), fill=c),
                   "#dff6f8", 60 - k * 12)
    s.light(448, 318, 86, TEAL[4], 0.4, 0.65)
    s.box(498, 372, 26, 14, SAND[3], light="#f4ead0", dark=SAND[1])
    s.rect(498, 377, 26, 3, TEAL[3])
    s.plant(96, 176)
    s.plant(204, 182)
    s.plant(404, 182)
    s.plant(516, 196)
    s.plant(228, 390)
    s.plant(372, 390)
    s.plant(520, 388)
    s.table(584, 220, 92, 22)
    s.round_table(640, 330)
    s.plant(710, 196)
    s.light(300, 270, 180, FIRE[3], 0.18, 0.6)
    s.finish(OUT / "recreation.png", tint="#ece2f6")


def summoning():
    s = Scene(67)
    s.brick_wall(["#221a3a", "#291f47", "#1d1633"], "#100c20", bw=36, bh=18)
    s.tile_floor(["#1c1830", "#201c37", "#191529"], "#0f0c1c", tw=40, th=30)
    s.frame_room((GOLD[0], VIOLET[1], GOLD[1]), ["#171327", "#221d38", "#2e2b47"])
    for _ in range(260):
        x, y = s.rng.randrange(66, W - 66), s.rng.randrange(156, 420)
        s.rect(x, y, 1, 1, s.rng.choice([VIOLET[5], VIOLET[6], BLUE[4]]))
    # portal arch
    s.d.pieslice((238, 48, 362, 172), 180, 360, fill=rgb(STONE[3]), outline=rgb(INK))
    s.box(238, 108, 124, 36, STONE[3], light=STONE[4])
    s.d.pieslice((249, 59, 351, 161), 180, 360, fill=rgb(VIOLET[1]))
    s.rect(249, 110, 103, 31, VIOLET[1])
    for k, color in enumerate((VIOLET[2], VIOLET[3], VIOLET[4], VIOLET[5])):
        r = 44 - k * 10
        for start in (k * 70, k * 70 + 180):
            s.d.arc((300 - r, 110 - r, 300 + r, 110 + r), start, start + 130, fill=rgb(color), width=4)
    s.ellipse(300, 110, 7, 7, fill=VIOLET[6])
    s.rect(246, 141, 109, 8, STONE[4], INK)
    for x, y in ((244, 108), (356, 108), (256, 70), (344, 70), (300, 53)):
        s.poly([(x, y - 5), (x + 4, y), (x, y + 5), (x - 4, y)], VIOLET[5])
    s.light(300, 108, 100, VIOLET[4], 0.55)
    for x in (112, 176, 424, 488):
        s.banner(x, 56, 24, 70, (VIOLET[0], VIOLET[2], VIOLET[3]))
    for x in (156, 444):
        s.crystal(x, 128, 30)
    # the great circle
    s.shadow(300, 280, 140, 88, 60)
    s.ellipse(300, 278, 134, 84, fill=STONE[1], outline=INK)
    s.ellipse(300, 272, 134, 84, fill="#2b2547", outline=INK)
    s.ellipse(300, 272, 124, 77, outline=GOLD[1], width=2)
    s.ellipse(300, 272, 114, 70, outline=VIOLET[4], width=2)
    s.ellipse(300, 272, 92, 56, outline=VIOLET[3], width=1)
    points = [(300 + 110 * math.cos(math.tau * k / 8 - math.pi / 2),
               272 + 67 * math.sin(math.tau * k / 8 - math.pi / 2)) for k in range(8)]
    for offset in (0, 1):  # two squares make an eight pointed star
        square = points[offset::2]
        s.line(square + [square[0]], VIOLET[5], 2)
    s.ellipse(300, 272, 46, 28, outline=VIOLET[5], width=2)
    s.ellipse(300, 272, 24, 14, fill=VIOLET[3], outline=VIOLET[6])
    for k in range(36):  # geometric tick marks between the rings, not lettering
        a = math.tau * k / 36
        x, y = 300 + 119 * math.cos(a), 272 + 73.5 * math.sin(a)
        s.rect(int(x) - 1, int(y) - 1, 2 + k % 2, 3 - k % 2, VIOLET[6] if k % 3 == 0 else VIOLET[4])
    s.light(300, 272, 150, VIOLET[4], 0.42, 0.62)
    s.light(300, 268, 52, VIOLET[5], 0.45, 0.6)
    for x, y in ((150, 222), (450, 222), (140, 344), (460, 344)):
        s.shadow(x, y + 2, 18, 6)
        s.block(x - 12, y - 14, 25, 8, 10, (STONE[1], STONE[3], STONE[4]))
        s.box(x - 7, y - 52, 15, 40, STONE[2], light=STONE[4], dark=STONE[0])
        s.rect(x - 3, y - 40, 7, 7, VIOLET[5], INK)
        s.box(x - 10, y - 57, 21, 7, GOLD[2], light=GOLD[3])
        s.crystal(x, y - 57, 24)
    for x, y in ((182, 196), (418, 196), (176, 372), (424, 372), (300, 184)):
        for dx, height in ((-7, 8), (0, 13), (7, 6)):
            s.candle(x + dx, y, height, glow=dx == 0)
    # empty plinth reserved for a future banner display
    s.shadow(490, 290, 30, 8)
    s.block(468, 266, 45, 10, 14, (STONE[1], STONE[3], STONE[5]))
    s.box(472, 196, 37, 62, "#1d1633", light=GOLD[2], dark=GOLD[1])
    s.poly([(490, 212), (500, 227), (490, 242), (480, 227)], VIOLET[2])
    for x in (88, 100):
        s.crystal(x, 388, 40)
    s.crystal(94, 214, 46)
    s.crystal(504, 390, 38)
    for x in (600, 670):
        s.banner(x, 56, 24, 70, (VIOLET[0], VIOLET[2], VIOLET[3]))
        s.crystal(x + 10, 260, 50)
    s.crystal(640, 370, 36)
    s.torch(96, 74, flame=["", "", VIOLET[4], "", VIOLET[6]])
    s.torch(510, 74, flame=["", "", VIOLET[4], "", VIOLET[6]])
    s.finish(OUT / "summoning.png", tint="#dcd6ff")


if __name__ == "__main__":
    for room in (lobby, training, synthesis, blacksmith, recreation, summoning):
        room()
        print("wrote", room.__name__)
