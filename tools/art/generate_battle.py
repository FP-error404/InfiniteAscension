#!/usr/bin/env python3
"""Draws the expedition art: the Floor 01 arena, battle sheets, mission art and UI icons.

Usage: python3 tools/art/generate_battle.py   (run from the repository root, needs Pillow)

The arena is 416x225 world units with the safe area (64, 34, 288, 162). Fighters stand with
their feet on y=160. The hero sheet reuses the head, armour and legs of characters/hero_idle.png
so it is visibly the same person; every other pose is drawn here. Sheet layout (one row per
animation) is recorded in manifest.json. Output is deterministic.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

import generate_interiors as art

ROOT = Path("app/src/main/assets/game")
INK = art.INK
rgb = art.rgb
STONE, VIOLET, GOLD, WOOD, FIRE, METAL = art.STONE, art.VIOLET, art.GOLD, art.WOOD, art.FIRE, art.METAL
CLEAR = (0, 0, 0, 0)

# ============================================================== Floor 01 arena
BW, BH, HORIZON = 416, 225, 128


def crystal(scene, x, y, h, lean=0, ramp=VIOLET):
    """A faceted shard standing on (x, y)."""
    w = max(3, h // 3)
    tip = (x + lean, y - h)
    scene.poly([(x - w, y), (x - w + 1 + lean // 2, y - h * 2 // 3), tip,
                (x + w + lean // 2, y - h // 2), (x + w - 1, y)], ramp[3])
    scene.poly([(x - 1, y - 1), (x - 1 + lean // 2, y - h * 2 // 3), tip,
                (x + w - 2 + lean // 2, y - h // 2), (x + w - 3, y - 1)], ramp[4], outline=None)
    scene.line([(x - w + 2, y - 2), (x - w + 2 + lean // 2, y - h * 2 // 3)], ramp[5])


def cluster(scene, x, y, size):
    for dx, h, lean in ((-size, size, -3), (size - 2, size + 3, 3), (0, size * 2, 1)):
        crystal(scene, x + dx, y, h, lean)
    scene.light(x, y - size, size * 5, VIOLET[4], 0.55)


def crack(scene, x, y, length, rng):
    points = [(x, y)]
    for _ in range(length):
        x += rng.choice((3, 4, 5))
        y += rng.choice((-2, -1, 0, 1, 2))
        points.append((x, y))
    scene.line(points, STONE[0])
    scene.line([(px, py + 1) for px, py in points[1:-1]], "#4f4a70")


def pillar(scene, x):
    scene.shadow(x + 12, HORIZON + 8, 20, 6)
    scene.box(x, 6, 24, HORIZON, STONE[2], light=STONE[4], dark=STONE[1])
    for y in range(22, HORIZON, 22):
        scene.rect(x + 1, y, 22, 2, STONE[0])
        scene.rect(x + 1, y + 2, 22, 1, STONE[4])
    scene.box(x - 4, 0, 32, 9, STONE[3], light=STONE[5], dark=STONE[1])
    scene.box(x - 4, HORIZON - 4, 32, 13, STONE[3], light=STONE[5], dark=STONE[1])


def rubble(scene, x, y, rng, count=9):
    scene.shadow(x, y + 3, 20, 5)
    for _ in range(count):
        dx, dy = rng.randrange(-16, 14), rng.randrange(-5, 4)
        w, h = rng.randrange(4, 10), rng.randrange(3, 7)
        scene.box(x + dx, y + dy, w, h, rng.choice(STONE[1:4]), light=STONE[4])


def finish_arena(scene, path):
    """Night tint, banded glows and a soft edge falloff, in a small fixed palette."""
    base = ImageChops.multiply(scene.image.convert("RGB"), Image.new("RGB", (BW, BH), rgb("#dcd4f6")[:3]))
    for cx, cy, radius, color, strength, squash in scene.lights:
        layer = Image.new("RGB", (BW, BH))
        draw = ImageDraw.Draw(layer)
        for step, level in ((1.0, 0.14), (0.72, 0.28), (0.48, 0.44), (0.26, 0.62)):
            r = radius * step
            draw.ellipse((cx - r, cy - r * squash, cx + r, cy + r * squash),
                         fill=tuple(int(c * strength * level) for c in rgb(color)[:3]))
        base = ImageChops.screen(base, layer)
    dark = Image.new("RGB", (BW, BH), rgb("#07050d")[:3])
    for inset, amount in ((0, 0.55), (10, 0.38), (22, 0.22), (38, 0.1)):
        inner = Image.new("L", (BW, BH), int(255 * amount))
        ImageDraw.Draw(inner).rounded_rectangle((inset, inset, BW - inset, BH - inset), 60, fill=0)
        outer = Image.new("L", (BW, BH), 0)
        ImageDraw.Draw(outer).rounded_rectangle(
            (inset + 14, inset + 14, BW - inset - 14, BH - inset - 14), 60, fill=255)
        ring = ImageChops.subtract(Image.new("L", (BW, BH), int(255 * amount * 0.4)), outer)
        base = Image.composite(dark, base, ImageChops.darker(inner, ring))
    base = base.quantize(colors=128, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    path.parent.mkdir(parents=True, exist_ok=True)
    base.save(path, optimize=True)


def arena():
    art.W, art.H, art.WALL = BW, BH, HORIZON
    s = art.Scene(101)
    rng = random.Random(7)
    s.brick_wall([STONE[1], STONE[2], "#322f47"], STONE[0], w=BW, h=HORIZON, bw=26, bh=13)
    s.tile_floor([STONE[2], "#3f3c57", "#35324a"], STONE[0], tw=34, th=17)
    # The passage itself: a deep arch that swallows the light.
    s.d.pieslice((160, 14, 255, 110), 180, 360, fill=rgb(STONE[3]), outline=rgb(INK))
    s.box(160, 61, 96, 68, STONE[3], light=STONE[4])
    for angle in range(180, 361, 20):
        a = math.radians(angle)
        s.line([(208 + 38 * math.cos(a), 62 + 38 * math.sin(a)),
                (208 + 47 * math.cos(a), 62 + 47 * math.sin(a))], STONE[0])
    for y in range(76, 128, 14):
        s.rect(161, y, 9, 1, STONE[0])
        s.rect(246, y, 9, 1, STONE[0])
    s.d.pieslice((170, 24, 245, 99), 180, 360, fill=rgb("#171228"), outline=rgb(INK))
    s.rect(170, 61, 76, 67, "#171228")
    for i, (w, tone) in enumerate(((68, "#1d1731"), (52, "#141022"), (36, "#0d0a17"))):
        s.d.pieslice((208 - w // 2, 40 + i * 10, 208 + w // 2, 40 + i * 10 + w), 180, 360, fill=rgb(tone))
        s.rect(208 - w // 2, 40 + i * 10 + w // 2, w, 128 - (40 + i * 10 + w // 2), tone)
    for i in range(3):
        s.box(176 + i * 6, 120 - i * 7, 64 - i * 12, 8, STONE[1 if i else 2], light=STONE[3])
    s.light(208, 96, 36, VIOLET[3], 0.5)
    # Mouldings, pillars, torches.
    s.rect(0, HORIZON - 5, 160, 5, STONE[3])
    s.rect(256, HORIZON - 5, BW - 256, 5, STONE[3])
    s.rect(0, HORIZON - 5, 160, 1, STONE[5])
    s.rect(256, HORIZON - 5, BW - 256, 1, STONE[5])
    for i, alpha in enumerate((110, 70, 40)):
        s.veil(lambda d, c, i=i: d.rectangle((0, HORIZON + i * 4, BW, HORIZON + i * 4 + 3), fill=c),
               "#07050d", alpha)
    for x in (62, 134, 258, 330):
        pillar(s, x)
    for x in (112, 304):
        s.torch(x, 62)
    for x in (36, 380):
        s.torch(x, 50)
    # Broken masonry, roots of crystal, old bones.
    for _ in range(9):
        crack(s, rng.randrange(20, 370), rng.randrange(146, 215), rng.randrange(4, 10), rng)
    cluster(s, 34, 134, 13)
    cluster(s, 378, 137, 15)
    cluster(s, 250, 130, 6)
    cluster(s, 165, 131, 5)
    cluster(s, 396, 205, 9)
    rubble(s, 98, 134, rng)
    rubble(s, 312, 133, rng, 7)
    rubble(s, 24, 200, rng, 11)
    for x, y in ((74, 190), (342, 186)):
        s.ellipse(x, y, 4, 3, fill="#b9ad98", outline=INK)
        s.rect(x - 2, y - 1, 1, 1, INK)
        s.rect(x + 1, y - 1, 1, 1, INK)
        s.line([(x + 6, y + 3), (x + 16, y + 1)], "#b9ad98", 2)
    # A worn ring marks where the fight happens.
    for cx, rx in ((150, 30), (268, 42)):
        s.veil(lambda d, c, cx=cx, rx=rx: d.ellipse((cx - rx, 154, cx + rx, 172), outline=c),
               VIOLET[5], 60)
    finish_arena(s, ROOT / "battle/floor01.png")


# ================================================================ sprite tools
def layer(size):
    image = Image.new("RGBA", size, CLEAR)
    return image, ImageDraw.Draw(image)


def outlined(image, color=INK):
    """A one pixel rim around everything drawn on the layer."""
    alpha = image.getchannel("A")
    grown = alpha.copy()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        shifted = Image.new("L", image.size, 0)
        shifted.paste(alpha, (dx, dy))
        grown = ImageChops.lighter(grown, shifted)
    rim = Image.new("RGBA", image.size, rgb(color))
    rim.putalpha(grown.point(lambda v: 255 if v else 0))
    rim.alpha_composite(image)
    return rim


def paste(frame, image, x=0, y=0):
    temp = Image.new("RGBA", frame.size, CLEAR)
    temp.paste(image, (x, y))
    frame.alpha_composite(temp)


# ================================================================= hero sheet
HW, HH = 60, 48
OX, OY = 12, 16  # where the 24x32 idle frame sits: feet bottom on row 46


class HeroParts:
    def __init__(self):
        sheet = Image.open(ROOT / "characters/hero_idle.png").convert("RGBA")
        self.idle = [sheet.crop((i * 24, 0, i * 24 + 24, 32)) for i in range(4)]
        base = self.idle[0]
        self.head = self.region(base, {y: (5, 18 if y < 14 else 16) for y in range(4, 16)})
        self.torso = self.region(base, {y: (3, 15 if y == 22 else 17 if y == 16 else 16)
                                        for y in range(16, 25)})
        self.legs = self.region(base, {y: (4, 19) for y in range(25, 31)})
        colors = {base.getpixel(p) for p in ((8, 6), (8, 16), (8, 20), (6, 27))}
        assert len(colors) >= 3, "hero sheet changed: re-check the crop table"
        self.hair, self.skin = base.getpixel((8, 7)), base.getpixel((10, 10))
        self.shade = base.getpixel((7, 13))
        # Closed eyes: paint the eyes with skin, then a short dark lid.
        self.head_closed = self.head.copy()
        for x in (9, 14):
            for y in (11, 12):
                self.head_closed.putpixel((x, y), self.skin)
            self.head_closed.putpixel((x - 1, 12), rgb(INK))
            self.head_closed.putpixel((x, 12), rgb(INK))

    @staticmethod
    def region(source, rows):
        out = Image.new("RGBA", (24, 32), CLEAR)
        for y, (x0, x1) in rows.items():
            for x in range(x0, x1 + 1):
                out.putpixel((x, y), source.getpixel((x, y)))
        return out


def legs_layer(parts, pose):
    image, d = layer((HW, HH))
    if pose == "stand":
        paste(image, parts.legs, OX, OY)
        return image
    trousers, boot, boot_light = "#5a5873", "#6e4a3d", "#94684f"
    if pose == "lunge":
        for hip, knee, foot in (((19, 40), (14, 42), (10, 45)), ((28, 40), (35, 40), (36, 45))):
            d.line([hip, knee, foot], fill=rgb(trousers), width=3)
            d.rectangle((foot[0] - 2, 43, foot[0] + 3, 46), fill=rgb(boot))
            d.line([(foot[0] - 1, 43), (foot[0] + 2, 43)], fill=rgb(boot_light))
    else:  # kneeling
        for knee, foot in (((17, 44), (11, 45)), ((29, 43), (31, 45))):
            d.line([(23, 41), knee, foot], fill=rgb(trousers), width=4)
            d.rectangle((foot[0] - 2, 44, foot[0] + 3, 46), fill=rgb(boot))
    return outlined(image)


def sword_layer(hand, angle, arm_from=None, held=True):
    """Arm from the shoulder, the hand, and a blade at [angle] degrees clockwise from up."""
    image, d = layer((HW, HH))
    hx, hy = hand
    a = math.radians(angle)
    ux, uy = math.sin(a), -math.cos(a)
    if arm_from:
        d.line([arm_from, hand], fill=rgb("#4b4fa8"), width=3)
        d.line([arm_from, ((arm_from[0] + hx) // 2, (arm_from[1] + hy) // 2)], fill=rgb("#6f74d6"), width=2)
    tip = (hx + ux * 15, hy + uy * 15)
    d.line([(hx + ux * 3, hy + uy * 3), tip], fill=rgb(METAL[3]), width=3)
    d.line([(hx + ux * 3, hy + uy * 3), tip], fill=rgb(METAL[4]), width=1)
    d.line([(hx + ux * 2 - uy * 3, hy + uy * 2 + ux * 3), (hx + ux * 2 + uy * 3, hy + uy * 2 - ux * 3)],
           fill=rgb("#ecd488"), width=1)
    d.line([(hx - ux * 3, hy - uy * 3), (hx, hy)], fill=rgb("#6e4a3d"), width=2)
    if held:
        d.rectangle((hx - 1, hy - 1, hx + 1, hy + 1), fill=rgb("#f0c3a0"))
    return outlined(image)


def arc_layer(center, radius, start, end, alpha=255):
    """The pale trail a blade leaves: a thick crescent, bright at the leading edge."""
    image, d = layer((HW, HH))
    cx, cy = center
    box = (cx - radius, cy - radius, cx + radius, cy + radius)
    d.arc(box, start, end, fill=rgb(VIOLET[5], alpha * 2 // 3), width=4)
    d.arc(box, (start + end) / 2 - 10, end, fill=rgb(VIOLET[6], alpha), width=3)
    d.arc(box, end - 35, end, fill=rgb("#ffffff", alpha), width=2)
    return image


def hero_pose(parts, dx=0, dy=0, legs="stand", closed=False, hand=(19, 22), angle=0,
              head=(0, 0), arm=True):
    """One frame. Coordinates of [hand] are those of the original 24x32 sprite."""
    frame = Image.new("RGBA", (HW, HH), CLEAR)
    paste(frame, legs_layer(parts, legs), dx // 3 if legs == "stand" else 0, 0)
    paste(frame, parts.torso, OX + dx, OY + dy)
    paste(frame, parts.head_closed if closed else parts.head, OX + dx + head[0], OY + dy + head[1])
    if arm:
        grip = (OX + hand[0] + dx, OY + hand[1] + dy)
        paste(frame, sword_layer(grip, angle, (OX + 14 + dx, OY + 18 + dy)))
    return frame


def ground_sword(frame, x, y):
    paste(frame, sword_layer((x, y), 90, held=False))


def hero_frames(parts):
    idle = []
    for source in parts.idle:
        frame = Image.new("RGBA", (HW, HH), CLEAR)
        paste(frame, source, OX, OY)
        idle.append(frame)

    attack = [
        hero_pose(parts, dx=-2, hand=(8, 17), angle=-60),
        hero_pose(parts, dx=-1, dy=-1, hand=(19, 10), angle=-20),
    ]
    slash = hero_pose(parts, dx=5, dy=1, legs="lunge", hand=(23, 20), angle=82)
    paste(slash, arc_layer((OX + 22, OY + 19), 19, -110, 25))
    attack.append(slash)
    follow = hero_pose(parts, dx=5, dy=2, legs="lunge", hand=(22, 22), angle=108)
    paste(follow, arc_layer((OX + 21, OY + 20), 17, -45, 30, 170))
    attack.append(follow)
    attack.append(hero_pose(parts, dx=1, hand=(20, 22), angle=35))

    guard = [hero_pose(parts, dx=-1, dy=1, legs="lunge", hand=(20, 24), angle=-12)]
    braced = hero_pose(parts, dx=-2, dy=2, legs="lunge", hand=(20, 24), angle=-12)
    paste(braced, arc_layer((OX + 9, OY + 20), 17, -50, 38, 230))
    guard.append(braced)

    hurt = [
        hero_pose(parts, dx=-4, closed=True, head=(-1, 0), hand=(17, 23), angle=112),
        hero_pose(parts, dx=-2, closed=True, hand=(18, 23), angle=100),
    ]

    victory = [hero_pose(parts, hand=(20, 14), angle=8), hero_pose(parts, dy=-2, hand=(20, 11), angle=0)]
    shine = hero_pose(parts, dy=-1, hand=(20, 12), angle=0)
    d = ImageDraw.Draw(shine)
    for x, y, r in ((32, 4, 3), (44, 12, 2), (10, 14, 2)):
        d.line([(x - r, y), (x + r, y)], fill=rgb(GOLD[4]))
        d.line([(x, y - r), (x, y + r)], fill=rgb(GOLD[4]))
        d.point((x, y), fill=rgb("#ffffff"))
    victory.append(shine)

    death = [hero_pose(parts, dx=-3, closed=True, head=(-1, 1), hand=(18, 24), angle=110)]
    kneel = hero_pose(parts, dy=4, legs="kneel", closed=True, head=(1, 1), arm=False)
    paste(kneel, sword_layer((OX + 22, OY + 15), 180, (OX + 14, OY + 22)))
    death.append(kneel)
    slump = hero_pose(parts, dx=2, dy=7, legs="kneel", closed=True, head=(4, 3), arm=False)
    ground_sword(slump, 36, 43)
    death.append(slump)
    # Fallen: the standing figure without its sword, laid on its side.
    body = hero_pose(parts, closed=True, arm=False).crop((OX + 3, OY + 4, OX + 20, OY + 31))
    lying = body.transpose(Image.Transpose.ROTATE_270)
    for lift in (4, 0):
        frame = Image.new("RGBA", (HW, HH), CLEAR)
        paste(frame, lying, 9, HH - 1 - lying.height - lift)
        ground_sword(frame, 38, 43 - lift // 2)
        if not lift:  # it has landed: dust settles around the body
            d = ImageDraw.Draw(frame)
            for x, y, r in ((5, 45, 2), (8, 41, 1), (41, 40, 2), (46, 43, 1), (37, 37, 1)):
                d.ellipse((x - r, y - r, x + r, y + r), fill=rgb("#85819c"))
        death.append(frame)

    # Order here is the row order declared in manifest.json.
    return [idle, attack, guard, hurt, victory, death]


# ============================================================== monster sheet
MW, MH = 100, 80
SHIFT = (5, 8)  # room around the poses, which keep their own coordinates
HIDE = ["#2b2838", "#46415a", "#625c78", "#837c98"]
BONE = ["#7d7264", "#b9ad98", "#ddd3bd"]
EYE = {"open": ("#ff6fd8", "#ffd6f4"), "charge": ("#ffb75a", "#ffffff"),
       "closed": None, "dead": ("#3b2a5c", "#3b2a5c")}


class Shifted:
    """An ImageDraw that moves monster coordinates into the padded frame."""

    def __init__(self, image):
        self.d = ImageDraw.Draw(image)

    @staticmethod
    def move(xy):
        if isinstance(xy[0], (int, float)):  # a bounding box
            return [v + SHIFT[i % 2] for i, v in enumerate(xy)]
        return [(x + SHIFT[0], y + SHIFT[1]) for x, y in xy]

    def polygon(self, xy, **options):
        self.d.polygon(self.move(xy), **options)

    def line(self, xy, **options):
        self.d.line(self.move(xy), **options)

    def ellipse(self, xy, **options):
        self.d.ellipse(self.move(xy), **options)

    def rectangle(self, xy, **options):
        self.d.rectangle(self.move(xy), **options)

    def arc(self, xy, start, end, **options):
        self.d.arc(self.move(xy), start, end, **options)


def mlayer():
    image = Image.new("RGBA", (MW, MH), CLEAR)
    return image, Shifted(image)


def shard(d, base, tip, width, glow):
    bx, by = base
    tx, ty = tip
    nx, ny = -(ty - by), tx - bx
    n = math.hypot(nx, ny) or 1
    nx, ny = nx / n * width, ny / n * width
    body = VIOLET[4] if glow else VIOLET[3]
    d.polygon([(bx - nx, by - ny), (tx, ty), (bx + nx, by + ny)], fill=rgb(body))
    d.polygon([(bx, by), (tx, ty), (bx + nx, by + ny)], fill=rgb(VIOLET[5] if glow else VIOLET[4]))
    d.line([(bx - nx / 2, by - ny / 2), (tx, ty)], fill=rgb(VIOLET[6] if glow else VIOLET[5]))


def limb(shoulder, elbow, hand, thick, tone, claws=True, claw_dir=(-1, 0)):
    image, d = mlayer()
    d.line([shoulder, elbow], fill=rgb(tone[0]), width=thick + 1)
    d.line([elbow, hand], fill=rgb(tone[0]), width=thick)
    d.line([(shoulder[0], shoulder[1] - 2), (elbow[0], elbow[1] - 2)], fill=rgb(tone[1]), width=2)
    for x, y, r in ((*elbow, thick // 2 + 1), (*hand, thick // 2 + 1)):
        d.ellipse((x - r, y - r, x + r, y + r), fill=rgb(tone[1]))
    if claws:
        cx, cy = claw_dir
        for spread in (-3, 0, 3):
            sx, sy = hand[0] - cy * spread, hand[1] + cx * spread
            d.line([(sx, sy), (sx + cx * 7, sy + cy * 7)], fill=rgb(BONE[2]), width=2)
    return outlined(image)


def stalker(body=(52, 40), head=(27, 36), eye="open", jaw=0, glow=False,
            front=((43, 38), (33, 50), (26, 60)), back=((56, 36), (44, 46), (40, 57)),
            claw_dir=(-1, 0), shards=0, crack=False):
    frame = Image.new("RGBA", (MW, MH), CLEAR)
    bx, by = body
    paste(frame, limb(*back, 6, HIDE, claw_dir=claw_dir))
    hind, d = mlayer()
    d.line([(bx + 10, by + 6), (bx + 20, by + 12), (bx + 13, 62)], fill=rgb(HIDE[0]), width=8)
    d.ellipse((bx + 3, 59, bx + 18, 65), fill=rgb(HIDE[1]))
    paste(frame, outlined(hind))
    mass, d = mlayer()
    d.polygon([(bx - 17, by - 3), (bx - 8, by - 14), (bx + 8, by - 16), (bx + 20, by - 6),
               (bx + 21, by + 8), (bx + 8, by + 15), (bx - 9, by + 13), (bx - 18, by + 6)], fill=rgb(HIDE[1]))
    d.polygon([(bx - 14, by - 4), (bx - 7, by - 12), (bx + 7, by - 14), (bx + 16, by - 6), (bx - 2, by - 4)],
              fill=rgb(HIDE[2]))
    d.line([(bx - 8, by - 12), (bx + 7, by - 14)], fill=rgb(HIDE[3]), width=2)
    d.polygon([(bx - 8, by + 12), (bx + 8, by + 14), (bx + 19, by + 7), (bx + 4, by + 8)], fill=rgb(HIDE[0]))
    for x0, y0, x1, y1 in ((-6, -2, 2, 6), (2, 6, 12, 3), (9, -6, 14, 0)):
        d.line([(bx + x0, by + y0), (bx + x1, by + y1)], fill=rgb(HIDE[0]))
    # Ribs of old bone set in the stone.
    for k in range(3):
        d.arc((bx - 13 + k * 6, by - 1, bx - 1 + k * 6, by + 13), 300, 60, fill=rgb(BONE[1]), width=1)
    d.ellipse((bx - 6, by - 2, bx - 1, by + 3), fill=rgb(VIOLET[5] if glow else VIOLET[3]))
    if crack:
        d.line([(bx - 3, by - 13), (bx + 1, by - 5), (bx - 4, by), (bx + 3, by + 9)], fill=rgb(VIOLET[6]))
    paste(frame, outlined(mass))
    spikes, d = mlayer()
    grow = shards
    shard(d, (bx - 3, by - 11), (bx - 6, by - 27 - grow), 4, glow)
    shard(d, (bx + 7, by - 12), (bx + 13, by - 32 - grow), 5, glow)
    shard(d, (bx + 15, by - 6), (bx + 31, by - 18 - grow), 4, glow)
    shard(d, (bx + 3, by - 12), (bx + 3, by - 21 - grow), 3, glow)
    paste(frame, outlined(spikes))
    skull, d = mlayer()
    hx, hy = head
    d.line([(bx - 13, by - 2), (hx + 5, hy)], fill=rgb(HIDE[1]), width=9)
    d.polygon([(hx - 12, hy + 1), (hx - 8, hy - 7), (hx + 4, hy - 8), (hx + 10, hy - 2), (hx + 7, hy + 4),
               (hx - 9, hy + 5)], fill=rgb(BONE[1]))
    d.line([(hx - 7, hy - 6), (hx + 3, hy - 7)], fill=rgb(BONE[2]), width=2)
    d.polygon([(hx - 10, hy + 6 + jaw), (hx + 6, hy + 6 + jaw // 2), (hx + 4, hy + 9 + jaw),
               (hx - 7, hy + 9 + jaw)], fill=rgb(BONE[0]))
    for k in range(4):
        d.line([(hx - 8 + k * 3, hy + 5), (hx - 8 + k * 3, hy + 7)], fill=rgb(BONE[2]))
    d.polygon([(hx + 1, hy - 7), (hx + 6, hy - 15), (hx + 14, hy - 17), (hx + 9, hy - 11), (hx + 7, hy - 5)],
              fill=rgb(BONE[0]))
    d.rectangle((hx - 5, hy - 3, hx + 1, hy + 1), fill=rgb(INK))
    if EYE[eye]:
        outer, inner = EYE[eye]
        d.rectangle((hx - 4, hy - 2, hx, hy), fill=rgb(outer))
        d.rectangle((hx - 3, hy - 2, hx - 2, hy - 1), fill=rgb(inner))
    else:
        d.line([(hx - 4, hy - 1), (hx, hy - 1)], fill=rgb(BONE[0]))
    paste(frame, outlined(skull))
    paste(frame, limb(*front, 8, [HIDE[1], HIDE[3]], claw_dir=claw_dir))
    return frame


def claw_marks(frame, x, y):
    d = Shifted(frame)
    for k in range(3):
        d.line([(x + k * 6 + 10, y - 16), (x + k * 6, y + 2)], fill=rgb(VIOLET[5]), width=3)
        d.line([(x + k * 6 + 9, y - 14), (x + k * 6 + 2, y - 1)], fill=rgb("#ffffff"), width=1)


def fragment(frame, x, y, r, tone):
    image, d = mlayer()
    d.polygon([(x - r, y), (x - r // 2, y - r), (x + r, y - r // 2), (x + r - 1, y + 1)], fill=rgb(tone))
    paste(frame, outlined(image))


def fallen_crystal(frame, base, tip, glow):
    image, d = mlayer()
    shard(d, base, tip, 4, glow)
    paste(frame, outlined(image))


def heap(eye_lit):
    """What is left: a pile of stone, the skull on its side and crystals lying around."""
    frame = Image.new("RGBA", (MW, MH), CLEAR)
    fallen_crystal(frame, (58, 54), (78, 44), eye_lit)
    fallen_crystal(frame, (48, 53), (44, 36), eye_lit)
    for x, y, r, tone in ((60, 62, 11, HIDE[1]), (46, 63, 9, HIDE[2]), (70, 64, 7, HIDE[0]),
                          (53, 58, 8, HIDE[1]), (35, 65, 5, HIDE[2])):
        fragment(frame, x, y, r, tone)
    image, d = mlayer()
    d.polygon([(12, 62), (15, 54), (25, 53), (31, 58), (29, 64), (15, 65)], fill=rgb(BONE[1]))
    d.polygon([(24, 54), (27, 48), (34, 47), (29, 51), (29, 56)], fill=rgb(BONE[0]))
    d.rectangle((18, 57, 23, 60), fill=rgb(INK))
    if eye_lit:
        d.rectangle((19, 58, 21, 59), fill=rgb("#8a4a86"))
    paste(frame, outlined(image))
    fallen_crystal(frame, (68, 64), (84, 62), False)
    fallen_crystal(frame, (36, 64), (41, 57), False)
    return frame


def stalker_frames():
    idle = []
    for bob, glow in ((0, False), (1, False), (2, True), (1, True)):
        idle.append(stalker(body=(52, 40 + bob), head=(27, 36 + bob), glow=glow,
                            front=((43, 38 + bob), (33, 50 + bob // 2), (26, 60)),
                            back=((56, 36 + bob), (44, 46 + bob // 2), (40, 57))))
    charge = [
        stalker(body=(55, 34), head=(34, 20), eye="charge", jaw=4, glow=True, shards=3,
                front=((45, 30), (27, 34), (18, 20)), back=((60, 28), (52, 16), (38, 9)), claw_dir=(-1, -1)),
        stalker(body=(56, 33), head=(35, 18), eye="charge", jaw=5, glow=False, shards=5,
                front=((46, 29), (28, 31), (20, 16)), back=((61, 27), (53, 13), (40, 7)), claw_dir=(-1, -1)),
    ]
    windup = stalker(body=(56, 37), head=(34, 29), jaw=2, glow=True,
                     front=((47, 34), (48, 18), (36, 8)), claw_dir=(-1, -1))
    swing = stalker(body=(47, 40), head=(24, 36), eye="charge", jaw=5,
                    front=((38, 36), (21, 25), (10, 33)), back=((51, 36), (44, 49), (33, 59)), claw_dir=(-1, 1))
    impact = stalker(body=(45, 44), head=(24, 42), eye="charge", jaw=4,
                     front=((37, 42), (22, 49), (10, 60)), back=((49, 40), (43, 52), (32, 60)))
    claw_marks(impact, 2, 46)
    recover = stalker(body=(50, 41), head=(27, 38), jaw=1,
                      front=((41, 39), (29, 51), (21, 60)))
    hurt = [
        stalker(body=(59, 37), head=(40, 28), eye="closed", jaw=6, crack=True,
                front=((50, 36), (38, 40), (27, 44)), back=((63, 34), (56, 45), (46, 52))),
        stalker(body=(56, 39), head=(34, 33), eye="closed", jaw=3, crack=True),
    ]
    for x, y in ((24, 18), (31, 12), (18, 28)):
        Shifted(hurt[0]).rectangle((x, y, x + 1, y + 1), fill=rgb(VIOLET[6]))

    reel = stalker(body=(57, 36), head=(39, 22), eye="open", jaw=7, crack=True,
                   front=((48, 34), (34, 28), (27, 15)), back=((62, 32), (68, 46), (64, 57)), claw_dir=(-1, -1))
    fold = stalker(body=(53, 49), head=(25, 54), eye="closed", jaw=2, crack=True,
                   front=((44, 48), (33, 58), (20, 62)), back=((58, 46), (50, 58), (42, 62)))
    break_apart = heap(True)
    # The body has not finished falling: stones and crystals are still in the air.
    break_apart = break_apart.copy()
    for x, y, r, tone in ((44, 30, 6, HIDE[2]), (66, 36, 5, HIDE[1]), (30, 40, 4, HIDE[3])):
        fragment(break_apart, x, y, r, tone)
    fallen_crystal(break_apart, (56, 26), (68, 12), True)
    fallen_crystal(break_apart, (26, 28), (20, 16), True)
    death = [reel, fold, break_apart, heap(True), heap(False)]

    # Order here is the row order declared in manifest.json.
    return [idle, charge, [windup, swing, impact, recover], hurt, death]


def sheet(rows, width, height, path):
    image = Image.new("RGBA", (width * max(len(r) for r in rows), height * len(rows)), CLEAR)
    for y, row in enumerate(rows):
        for x, frame in enumerate(row):
            image.paste(frame, (x * width, y * height))
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)


# =============================================================== mission art
TW, TH = 96, 54


def canvas(top, bottom, horizon=38):
    image = Image.new("RGBA", (TW, TH), rgb(top))
    d = ImageDraw.Draw(image)
    d.rectangle((0, horizon, TW, TH), fill=rgb(bottom))
    return image, d


def bricks(d, rng, height, tones):
    for row, top in enumerate(range(0, height, 6)):
        for left in range(-6 if row % 2 else 0, TW, 12):
            d.rectangle((left, top, left + 10, top + 4), fill=rgb(rng.choice(tones)))


def glow(image, x, y, r, color, alpha=60):
    veil = Image.new("RGBA", image.size, CLEAR)
    d = ImageDraw.Draw(veil)
    for scale in (1.0, 0.65, 0.35):
        s = r * scale
        d.ellipse((x - s, y - s, x + s, y + s), fill=rgb(color, alpha // 2))
        image.alpha_composite(veil)
        veil = Image.new("RGBA", image.size, CLEAR)
        d = ImageDraw.Draw(veil)


def mini_crystal(d, x, y, h):
    d.polygon([(x - 3, y), (x - 2, y - h // 2), (x, y - h), (x + 3, y - h // 2), (x + 3, y)],
              fill=rgb(VIOLET[4]), outline=rgb(INK))
    d.line([(x - 1, y - 1), (x, y - h + 2)], fill=rgb(VIOLET[6]))


def mini_torch(image, x, y):
    d = ImageDraw.Draw(image)
    d.rectangle((x - 1, y, x + 1, y + 6), fill=rgb(WOOD[3]), outline=rgb(INK))
    d.polygon([(x, y - 6), (x + 3, y - 1), (x, y), (x - 3, y - 1)], fill=rgb(FIRE[2]))
    d.point([(x, y - 2), (x, y - 3)], fill=rgb(FIRE[4]))
    glow(image, x, y - 2, 13, FIRE[2], 46)


def framed(image):
    d = ImageDraw.Draw(image)
    d.rectangle((0, 0, TW - 1, TH - 1), outline=rgb(INK))
    d.rectangle((1, 1, TW - 2, TH - 2), outline=rgb(GOLD[1]))
    return image


def art_floor01():
    rng = random.Random(3)
    image, d = canvas(STONE[0], STONE[1])
    bricks(d, rng, 38, [STONE[1], STONE[2]])
    d.pieslice((28, 6, 67, 45), 180, 360, fill=rgb(STONE[4]), outline=rgb(INK))
    d.rectangle((28, 25, 67, 41), fill=rgb(STONE[4]), outline=rgb(INK))
    d.pieslice((33, 11, 62, 40), 180, 360, fill=rgb("#0d0a17"))
    d.rectangle((33, 25, 62, 41), fill=rgb("#0d0a17"))
    for i in range(3):
        d.rectangle((36 + i * 3, 38 - i * 3, 59 - i * 3, 40 - i * 3), fill=rgb(STONE[2 - min(i, 1)]))
    d.rectangle((44, 24, 45, 25), fill=rgb("#ff6fd8"))
    glow(image, 45, 25, 8, "#ff6fd8", 50)
    d = ImageDraw.Draw(image)
    for x, h in ((12, 14), (18, 9), (78, 11), (84, 17)):
        mini_crystal(d, x, 45, h)
    glow(image, 15, 39, 15, VIOLET[4], 40)
    glow(image, 81, 39, 15, VIOLET[4], 40)
    mini_torch(image, 23, 17)
    mini_torch(image, 73, 17)
    return framed(image)


def art_expedition(parts):
    rng = random.Random(5)
    image, d = canvas("#171228", STONE[1], 41)
    bricks(d, rng, 41, [STONE[1], "#322f47"])
    d.rectangle((46, 8, 82, 41), fill=rgb("#0d0a17"))
    d.pieslice((46, -10, 82, 26), 180, 360, fill=rgb("#0d0a17"))
    for x, h in ((52, 10), (76, 15), (70, 8)):
        mini_crystal(d, x, 42, h)
    glow(image, 74, 33, 18, VIOLET[4], 46)
    d = ImageDraw.Draw(image)
    d.ellipse((19, 45, 38, 50), fill=rgb("#07050d", 140))
    paste(image, parts.idle[0], 17, 18)
    mini_torch(image, 10, 24)
    return framed(image)


def art_training(locked):
    rng = random.Random(9)
    image, d = canvas(STONE[0], WOOD[1], 36)
    bricks(d, rng, 36, [STONE[1], STONE[2]])
    for x in range(0, TW, 14):
        d.line([(x, 37), (x - 6, TH)], fill=rgb(WOOD[0]))
    for x in (12, 72):
        d.polygon([(x, 4), (x + 11, 4), (x + 11, 24), (x + 5, 20), (x, 24)], fill=rgb(VIOLET[3]), outline=rgb(INK))
        d.polygon([(x + 5, 8), (x + 8, 11), (x + 5, 14), (x + 2, 11)], fill=rgb(GOLD[3]))
    # Straw dummy on its post, and a sword rack.
    d.ellipse((34, 44, 62, 51), fill=rgb("#07050d", 120))
    d.rectangle((46, 30, 50, 47), fill=rgb(WOOD[3]), outline=rgb(INK))
    d.rectangle((36, 23, 60, 26), fill=rgb(WOOD[4]), outline=rgb(INK))
    d.ellipse((40, 20, 56, 39), fill=rgb("#b8965c"), outline=rgb(INK))
    d.ellipse((42, 8, 54, 20), fill=rgb("#cbb07c"), outline=rgb(INK))
    d.line([(41, 28), (55, 28)], fill=rgb("#8a6d45"))
    d.ellipse((45, 27, 51, 33), outline=rgb(art.RED[2]))
    for x in (68, 75, 82):
        d.line([(x, 26), (x + 3, 44)], fill=rgb(METAL[3]), width=2)
        d.line([(x - 1, 39), (x + 6, 37)], fill=rgb(GOLD[2]))
    mini_torch(image, 28, 17)
    if locked:
        veil = Image.new("RGBA", (TW, TH), rgb("#07050d", 165))
        image.alpha_composite(veil)
        d = ImageDraw.Draw(image)
        for start, end in (((0, 4), (96, 50)), ((0, 50), (96, 4))):
            length = 16
            for i in range(length + 1):
                x = start[0] + (end[0] - start[0]) * i / length
                y = start[1] + (end[1] - start[1]) * i / length
                box = (x - 4, y - 2, x + 4, y + 2) if i % 2 else (x - 3, y - 3, x + 3, y + 3)
                d.ellipse(box, outline=rgb(METAL[2]))
        d.arc((40, 11, 56, 31), 180, 360, fill=rgb(METAL[3]), width=3)
        d.rectangle((39, 21, 40, 26), fill=rgb(METAL[3]))
        d.rectangle((55, 21, 56, 26), fill=rgb(METAL[3]))
        d.rectangle((35, 24, 61, 42), fill=rgb(GOLD[2]), outline=rgb(INK))
        d.rectangle((36, 25, 60, 27), fill=rgb(GOLD[3]))
        d.ellipse((45, 29, 51, 35), fill=rgb(INK))
        d.rectangle((47, 33, 49, 38), fill=rgb(INK))
    return framed(image)


# ===================================================================== icons
PALETTE = {
    "k": INK, "w": "#eef1fc", "m": METAL[3], "d": METAL[1], "r": "#d0607a", "R": "#a94452",
    "g": GOLD[3], "G": GOLD[2], "o": GOLD[1], "v": VIOLET[5], "V": VIOLET[3], "l": VIOLET[6],
    "b": "#9fdce0", "B": "#4f9fb0", "n": WOOD[4], "N": WOOD[2],
}

ICONS = {
    "hp": """
................
...kkk....kkk...
..krrrk..krrrk..
.krwwrrkkrrrrrk.
.krwrrrrrrrrrrk.
.krrrrrrrrrrrRk.
.krrrrrrrrrrrRk.
..krrrrrrrrrRk..
...krrrrrrrRk...
....krrrrrRk....
.....krrrRk.....
......krRk......
.......kk.......
................
................
................""",
    "exp": """
................
.......kk.......
......kllk......
......klvk......
.kkkkklvvvkkkkk.
.klllvvvvvvvvVk.
..kvvvvvvvvvVk..
...kvvvvvvvVk...
....kvvvvvVk....
....kvvvVvvk....
...kvvVkkVvVk...
...kvVk..kVVk...
..kVk......kVk..
..kk........kk..
................
................""",
    "gold": """
................
.....kkkkkk.....
...kkggggggkk...
..kggwwggggGGk..
..kgwggooggGGk..
.kggggoggogGGGk.
.kggggogggggGGk.
.kggggoggggGGok.
.kggggoggogGGok.
..kgGggooGGGok..
..kGGGGGGGGook..
...kkGGGGookk...
.....kkkkkk.....
................
................
................""",
    "attack": """
................
............kkk.
...........kwwk.
..........kwwmk.
.........kwwmk..
........kwwmk...
..kk...kwwmk....
..kgk.kwwmk.....
...kgkwwmk......
....kgwmk.......
....kgGk........
...knkkGGk......
..knk...kk......
.kgk............
.kk.............
................""",
    "defense": """
................
..kkkkkkkkkkkk..
..kmmmmmgmmmdk..
..kmwwmmgmmmdk..
..kmwmmmgmmmdk..
..kmmmmmgmmmdk..
..kgggggggggGk..
..kmmmmmgmmmdk..
...kmmmmgmmdk...
...kmmmmgmmdk...
....kmmmgmdk....
.....kmmgdk.....
......kkgk......
........k.......
................
................""",
    "speed": """
................
.......kkkk.....
.......knnk.....
..kk...knnk.....
.kbbkk.knnk.....
..kbbbkknnk.....
...kkbbbnnk.....
.kkk.kbbnnnk....
kbbbbbbnnnnnkk..
.kkkkknnnnnnnnk.
.....kNNNNNNNNk.
.....kkkkkkkkkk.
................
................
................
................""",
    "equipment": """
................
...kkk....kkk...
..kmmmk..kmmmk..
.kmwwmmkkmmmmdk.
.kmwmmmmmmmmmdk.
.kkkmmmggmmmkkk.
...kmmggggmmk...
...kmmmggmmdk...
...kmmmmmmmdk...
...kGGGggGGGk...
...kmmmmmmmdk...
...kddddddddk...
....kkkkkkkk....
................
................
................""",
    "victory": """
................
..kkkkkkkkkkkk..
.kgkggggggggkgk.
.kgkgwggggGGkgk.
.kGkgwggggGGkGk.
..kkgggggGGGkk..
....kgggGGGk....
.....kgGGGk.....
......kGGk......
......kGok......
......kGok......
....kkgGGokk....
....kGGGoook....
....kkkkkkkk....
................
................""",
    "defeat": """
................
.....kkkkkk.....
...kkwwwwwwkk...
..kwwwwwwwwmmk..
..kwwwwwwwwwmk..
.kwkkkwwwkkkwmk.
.kwkRRkwkRRkwmk.
.kwkkkwwwkkkwmk.
..kwwwwkwwwwmk..
..kkwwkkkwwmkk..
....kwwwwwmk....
....kwkwkwkk....
.....kkkkkk.....
................
................
................""",
    "lock": """
................
.....kkkkk......
....kmmmmmk.....
...kmk...kdk....
...kmk...kdk....
...kmk...kdk....
..kkkkkkkkkkk...
..kggggggggGk...
..kgGGGkGGGok...
..kgGGkkkGGok...
..kgGGGkGGGok...
..kgGGGkGGGok...
..kGooooooook...
..kkkkkkkkkkk...
................
................""",
    "material": """
................
.......kk.......
......klvk......
.....klvvVk.....
.....klvvVk.....
..kk.klvvVk.....
.klvkklvvVk.kk..
.klvVklvvVkklvk.
.klvVklvvVklvVk.
..kvVklvvVklvVk.
..kvVklvvVkvVk..
..kkkkkkkkkkkk..
.kNNNNNNNNNNNNk.
..kkkkkkkkkkkk..
................
................""",
    "blade": """
................
..............k.
............kklk
...........kllvk
..........kllvk.
.........kllvk..
........kllvk...
...kk..kllvk....
...kGkkllvk.....
....kGklvk......
.....kGGk.......
....knkGGk......
...knk..kGk.....
..kvk....kk.....
..kk............
................""",
    "charm": """
................
....kk....kk....
.....kok.kok....
......kokok.....
.......kgk......
......kgGgk.....
.....kkkkkkk....
....kblbbbBk....
....kblbbbBk....
.....kblbBk.....
.....kbbbBk.....
......kbBk......
.......kk.......
................
................
................""",
}


def icon(rows):
    lines = [line for line in rows.split("\n") if line]
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), [len(l) for l in lines]
    image = Image.new("RGBA", (16, 16), CLEAR)
    for y, line in enumerate(lines):
        for x, key in enumerate(line):
            if key != ".":
                image.putpixel((x, y), rgb(PALETTE[key]))
    return image


def icons():
    atlas = Image.new("RGBA", (16 * len(ICONS), 16), CLEAR)
    for i, rows in enumerate(ICONS.values()):
        atlas.paste(icon(rows), (i * 16, 0))
    (ROOT / "ui").mkdir(parents=True, exist_ok=True)
    atlas.save(ROOT / "ui/icons.png", optimize=True)


# ================================================================== manifest
MANIFEST = ROOT / "manifest.json"
MISSION_FRAMES = ("floor01", "expedition", "training_locked", "training_open")


def animations(*named):
    return {name: {"row": row, "durationsMs": list(ms)} for row, (name, ms) in enumerate(named)}


def asset(file, frames=None):
    with Image.open(ROOT / file) as image:
        entry = {"file": file, "size": list(image.size)}
    if frames:
        side = entry["size"][1]
        width = entry["size"][0] // len(frames)
        entry["frames"] = {name: {"x": i * width, "y": 0, "w": width, "h": side, "anchor": [0, 0]}
                           for i, name in enumerate(frames)}
    return entry


def manifest():
    """Declares every file written above; the game loads nothing that is not listed here."""
    data = json.loads(MANIFEST.read_text())
    data["assets"]["battle_floor01"] = asset("battle/floor01.png")
    data["assets"]["battle_hero"] = asset("battle/hero.png")
    data["assets"]["battle_gloomshard"] = asset("battle/gloomshard.png")
    data["assets"]["mission_art"] = asset("battle/mission_art.png", MISSION_FRAMES)
    data["assets"]["ui_icons"] = asset("ui/icons.png", tuple(ICONS))
    data["battle"] = {
        "world": {"width": BW, "height": BH, "safeArea": {"x": 64, "y": 34, "width": 288, "height": 162}},
        "hero": {
            "asset": "battle_hero", "frameSize": [HW, HH], "anchor": [24, 47],
            "animations": animations(
                ("idle", (450, 200, 220, 260)), ("attack", (110, 110, 80, 150, 130)),
                ("guard", (130, 500)), ("hurt", (170, 170)), ("victory", (220, 220, 500)),
                ("death", (220, 240, 240, 150, 600))),
        },
        "monsters": {
            "gloomshard-stalker": {
                "asset": "battle_gloomshard", "frameSize": [MW, MH], "anchor": [46 + SHIFT[0], 66 + SHIFT[1]],
                "animations": animations(
                    ("idle", (260, 220, 260, 220)), ("charge", (280, 280)), ("attack", (180, 90, 180, 150)),
                    ("hurt", (150, 170)), ("death", (200, 220, 200, 240, 600))),
            }
        },
        "floors": {
            "floor-01": {"background": "battle_floor01", "heroSpot": [148, 160], "enemySpot": [270, 164]}
        },
    }
    MANIFEST.write_text(json.dumps(data, indent=1))


def main():
    arena()
    parts = HeroParts()
    sheet(hero_frames(parts), HW, HH, ROOT / "battle/hero.png")
    sheet(stalker_frames(), MW, MH, ROOT / "battle/gloomshard.png")
    missions = [art_floor01(), art_expedition(parts), art_training(True), art_training(False)]
    sheet([missions], TW, TH, ROOT / "battle/mission_art.png")
    icons()
    manifest()


if __name__ == "__main__":
    main()
