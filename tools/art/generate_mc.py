#!/usr/bin/env python3
"""Draws the player character (MC) spritesheet and the joystick. Original pixel art.

Usage: python3 tools/art/generate_mc.py   (run from the repository root, needs Pillow)

Sheet layout: 24x32 frames, rows DOWN, LEFT, RIGHT, UP; columns 0-3 idle, 4-9 walk.
Every frame shares the anchor (12, 31), the same as the Hero sprite.
"""
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("app/src/main/assets/game")
FRAME_W, FRAME_H = 24, 32
IDLE, WALK = 4, 6

PALETTE = {
    "K": "#14111f",  # outline
    "h": "#5b3430", "H": "#8c4f3c", "I": "#bd7650",  # auburn hair
    "g": "#c4a052", "G": "#ecd488",  # gold
    "s": "#f0c3a0", "d": "#c99379",  # skin
    "e": "#2e2b47", "w": "#eef1fc",
    "r": "#a9364f", "R": "#e0607a",  # crimson scarf
    "u": "#3f2a68", "v": "#6a46a0", "V": "#9a72d4",  # violet coat
    "p": "#2e2b47", "P": "#4a4668",  # trousers
    "b": "#422c29", "B": "#7a5240",  # boots
}


def rgba(hex_color, alpha=255):
    return tuple(int(hex_color[i:i + 2], 16) for i in (1, 3, 5)) + (alpha,)


def paint(image, rows, dx=0, dy=0, swap=None):
    for y, row in enumerate(rows):
        for x, code in enumerate(row):
            if code == ".":
                continue
            if swap and code in swap:
                code = swap[code]
            px, py = x + dx, y + dy
            if 0 <= px < image.width and 0 <= py < image.height:
                image.putpixel((px, py), rgba(PALETTE[code]))


def grid(*rows):
    for row in rows:
        assert len(row) == FRAME_W, (len(row), row)
    return list(rows)


# Heads start at frame row 1.
HEAD_DOWN = grid(
    ".........KKKKKK.........",
    ".......KKIIHHHHKK.......",
    "......KIIIHHHHHHHK......",
    ".....KIIHHHHHHHHHhK.....",
    ".....KHHHHHHHHHHHhK.....",
    ".....KgGGGGGGggggggK....",
    ".....KHHHsHHHHHsHHhK....",
    ".....KHssssssssssHhK....",
    ".....KhsesssssseshK.....",
    ".....KhsesssssseshK.....",
    "......KssssssssssK......",
    ".......KddssssddK.......",
)
HEAD_UP = grid(
    ".........KKKKKK.........",
    ".......KKHHHHHHKK.......",
    "......KHIIHHHHHHHK......",
    ".....KHIIHHHHHHHHhK.....",
    ".....KHHHHHHHHHHHhK.....",
    ".....KggggggggggggK.....",
    ".....KHHHHHHHHHHHhK.....",
    ".....KHHHHHHHHHHHhK.....",
    ".....KhHHHHHHHHHhhK.....",
    ".....KhhHHHHHHHhhhK.....",
    "......KhhhHHHhhhhK......",
    ".......KKhhhhhhKK.......",
)
HEAD_LEFT = grid(
    "........KKKKKKK.........",
    "......KKIIIHHHHKK.......",
    ".....KIIIHHHHHHHHK......",
    "....KIIHHHHHHHHHHHK.....",
    "....KHHHHHHHHHHHHhK.....",
    "....KgGGGGggggggggK.....",
    "....KHsHHHHHHHHHHhK.....",
    "....KssssssHHHHHHhK.....",
    "...KsseessssHHHhhhK.....",
    "...KsseessddHHHhhK......",
    "....KssssssKhhhhK.......",
    ".....KddsssKKKKK........",
)

# Torsos start at frame row 13.
TORSO_DOWN = grid(
    "......KrRRRRRRRRrK......",
    ".....KrrRRRRRRrrrrK.....",
    "....KVVKKrrrrrrKKvvK....",
    "....KVvKVvKRRKvuKvuK....",
    "....KVvKVvvggvvuKvuK....",
    "....KssKVvvggvvuKdsK....",
    ".....KKKgggGGgggKKK.....",
    "......KVvvvKKvvvuK......",
    "......KVvvKppKvvuK......",
    "......KKKKppppKKKK......",
)
TORSO_UP = grid(
    "......KrrrrrrrrrrK......",
    ".....KVVrrrrrrrrvvK.....",
    "....KVVVVVrrrrvvvvuK....",
    "....KVvKVVvgGvvuKvuK....",
    "....KVvKVvgGGgvuKvuK....",
    "....KssKVvvgGvvuKdsK....",
    ".....KKKVvvvvvvuKKK.....",
    "......KVvvvvvvvvuK......",
    "......KVvvvuuvvvuK......",
    "......KKKKKppKKKKK......",
)
TORSO_LEFT = grid(
    ".......KrRRRRRrK........",
    "......KrRRRRRrrrKKK.....",
    ".......KVVrrrvvrrrRK....",
    ".......KVVKVvKvuKrrK....",
    ".......KVvKVvKvuuKK.....",
    ".......KVvKssKvuuK......",
    ".......KgggKKggggK......",
    ".......KVvvvvvvvuK......",
    "......KVvvvKvvvvuK......",
    "......KKKKKpppKKKK......",
)

# Legs start at frame row 23. Front and back views: (left leg, right leg) lengths.
LEG_LEFT = [".KPPK", ".KPPK", ".KPPK", ".KPPK", "KBBBK", "KbbbK", "KKKKK"]
LEG_RIGHT = ["KppK.", "KppK.", "KppK.", "KppK.", "KBBBK", "KbbbK", "KKKKK"]


def front_legs(image, left_lift, right_lift, dy=0):
    """A lifted leg is drawn shorter: its boot moves up."""
    for rows, x, lift in ((LEG_LEFT, 6, left_lift), (LEG_RIGHT, 12, right_lift)):
        shortened = rows[:4 - lift] + rows[4:]
        paint(image, shortened, x, 23 + dy)


SIDE_LEGS = {
    # Standing / passing: legs together.
    "stand": [
        ".........KPPpKK.........",
        ".........KPPpKK.........",
        ".........KPPpK..........",
        ".........KPPpK..........",
        ".........KBBbK..........",
        "........KBBBbK..........",
        "........KKKKKK..........",
    ],
    # Full stride: front leg to the left.
    "stride": [
        ".........KPPppK.........",
        "........KPPPppK.........",
        ".......KPPKKppK.........",
        "......KPPK..KppK........",
        ".....KBBK...KbbK........",
        "....KBBBK....KbbK.......",
        "....KKKKK....KKKK.......",
    ],
    # Half stride.
    "half": [
        ".........KPPpK..........",
        ".........KPPpK..........",
        "........KPPppK..........",
        "........KPKKpK..........",
        ".......KBBKKbbK.........",
        "......KBBBKKbbK.........",
        "......KKKKKKKKK.........",
    ],
    # Stride with the back leg leading (darker leg in front).
    "stride_back": [
        ".........KppPPK.........",
        "........KpppPPK.........",
        ".......KppKKPPK.........",
        "......KppK..KPPK........",
        ".....KbbK...KBBK........",
        "....KbbbK....KBBK.......",
        "....KKKKK....KKKK.......",
    ],
}


def frame_front(head, torso, kind, index):
    image = Image.new("RGBA", (FRAME_W, FRAME_H))
    if kind == "idle":
        bob = 1 if index == 2 else 0
        front_legs(image, 0, 0)
        paint(image, torso, 0, 13 + bob)
        paint(image, head, 0, 1 + bob)
        if index == 3 and head is HEAD_DOWN:  # blink
            for x in range(FRAME_W):
                for y in (9, 10):
                    if image.getpixel((x, y))[:3] in (rgba(PALETTE["e"])[:3], rgba(PALETTE["w"])[:3]):
                        image.putpixel((x, y), rgba(PALETTE["d" if y == 10 else "s"]))
        return image
    # Walk: contact, down, passing for each leg.
    lifts = [(0, 1), (0, 2), (0, 1), (1, 0), (2, 0), (1, 0)][index]
    bob = [1, 0, 0, 1, 0, 0][index]
    front_legs(image, *lifts)
    paint(image, torso, 0, 13 + bob)
    paint(image, head, 0, 1 + bob)
    # Arm swing: the hand opposite the lifted leg moves forward (down on screen).
    swing = 1 if lifts[1] else -1
    for x0, delta in ((5, swing), (17, -swing)):
        hand = [image.getpixel((x, 18 + bob)) for x in (x0, x0 + 1)]
        if delta > 0:
            for i, x in enumerate((x0, x0 + 1)):
                image.putpixel((x, 19 + bob), hand[i])
                image.putpixel((x, 18 + bob), rgba(PALETTE["v" if x0 > 10 else "V"]))
    return image


def frame_side(kind, index):
    image = Image.new("RGBA", (FRAME_W, FRAME_H))
    if kind == "idle":
        legs, bob = "stand", 1 if index == 2 else 0
    else:
        legs = ["stride", "half", "stand", "stride_back", "half", "stand"][index]
        bob = [1, 0, 0, 1, 0, 0][index]
    paint(image, SIDE_LEGS[legs], 0, 23)
    paint(image, TORSO_LEFT, 0, 13 + bob)
    paint(image, HEAD_LEFT, 0, 1 + bob)
    # Scarf tail flutters while walking.
    if kind == "walk" and index % 3 != 0:
        lift = -1 if index % 3 == 1 else 1
        for x, y, code in ((19, 15, "R"), (20, 15, "r"), (21, 15, "K"), (20, 14, "K"), (20, 16, "K")):
            image.putpixel((x, y + lift + bob), rgba(PALETTE[code]))
    if kind == "idle" and index == 3:  # blink
        for x in range(5, 9):
            for y in (9, 10):
                if image.getpixel((x, y))[:3] == rgba(PALETTE["e"])[:3]:
                    image.putpixel((x, y), rgba(PALETTE["d" if y == 10 else "s"]))
    return image


def build_sheet():
    sheet = Image.new("RGBA", ((IDLE + WALK) * FRAME_W, 4 * FRAME_H))
    frames = [("idle", i) for i in range(IDLE)] + [("walk", i) for i in range(WALK)]
    for column, (kind, index) in enumerate(frames):
        left = frame_side(kind, index)
        rows = [
            frame_front(HEAD_DOWN, TORSO_DOWN, kind, index),
            left,
            left.transpose(Image.Transpose.FLIP_LEFT_RIGHT),
            frame_front(HEAD_UP, TORSO_UP, kind, index),
        ]
        for row, frame in enumerate(rows):
            sheet.paste(frame, (column * FRAME_W, row * FRAME_H))
    return sheet


def joystick_base():
    """64x64 ring with eight direction ticks."""
    image = Image.new("RGBA", (64, 64))
    d = ImageDraw.Draw(image)
    d.ellipse((1, 1, 62, 62), fill=rgba("#14111f", 120), outline=rgba("#14111f", 230))
    d.ellipse((2, 2, 61, 61), outline=rgba("#c4a052", 210))
    d.ellipse((3, 3, 60, 60), outline=rgba("#83672f", 190))
    d.ellipse((4, 4, 59, 59), outline=rgba("#14111f", 200))
    d.ellipse((14, 14, 49, 49), outline=rgba("#8a63c4", 120))
    arrow = rgba("#e6d8ff", 215)
    for points in (
        [(31, 7), (32, 7), (35, 11), (28, 11)],
        [(31, 56), (32, 56), (35, 52), (28, 52)],
        [(7, 31), (7, 32), (11, 35), (11, 28)],
        [(56, 31), (56, 32), (52, 35), (52, 28)],
    ):
        d.polygon(points, fill=arrow)
    for x, y in ((15, 15), (47, 15), (15, 47), (47, 47)):
        d.rectangle((x, y, x + 1, y + 1), fill=rgba("#b48cff", 200))
    return image


def joystick_knob():
    """28x28 violet gem in a gold rim."""
    image = Image.new("RGBA", (28, 28))
    d = ImageDraw.Draw(image)
    d.ellipse((0, 0, 27, 27), fill=rgba("#14111f"))
    d.ellipse((1, 1, 26, 26), fill=rgba("#c4a052"))
    d.ellipse((2, 2, 24, 24), fill=rgba("#ecd488"))
    d.ellipse((3, 3, 24, 24), fill=rgba("#83672f"))
    d.ellipse((4, 4, 23, 23), fill=rgba("#4e3282"))
    d.ellipse((5, 5, 21, 21), fill=rgba("#7a4fd0"))
    d.ellipse((6, 6, 17, 17), fill=rgba("#8a63c4"))
    d.polygon([(14, 7), (20, 14), (14, 21), (7, 14)], fill=rgba("#b48cff"))
    d.polygon([(14, 7), (14, 21), (7, 14)], fill=rgba("#9a72d4"))
    d.polygon([(14, 9), (10, 13), (14, 13)], fill=rgba("#e6d8ff"))
    d.rectangle((8, 7, 9, 8), fill=rgba("#eef1fc"))
    return image


def main():
    (ASSETS / "characters").mkdir(parents=True, exist_ok=True)
    (ASSETS / "ui").mkdir(parents=True, exist_ok=True)
    build_sheet().save(ASSETS / "characters/mc.png", optimize=True)
    joystick_base().save(ASSETS / "ui/joystick_base.png", optimize=True)
    joystick_knob().save(ASSETS / "ui/joystick_knob.png", optimize=True)
    print("wrote characters/mc.png, ui/joystick_base.png, ui/joystick_knob.png")


if __name__ == "__main__":
    main()
