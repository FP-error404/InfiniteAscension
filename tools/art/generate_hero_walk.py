"""Builds hero_walk.png from the first idle frame: each boot is lifted in turn.

The idle sheet is only read. Run from the repository root.
"""
from PIL import Image

ROOT = "app/src/main/assets/game/characters/"
W, H = 24, 32
LEGS = {"left": (4, 12), "right": (12, 20)}
LEG_TOP, LIFT = 26, 2


def lifted(frame, side):
    left, right = LEGS[side]
    out = frame.copy()
    leg = frame.crop((left, LEG_TOP, right, H))
    out.paste(Image.new("RGBA", leg.size), (left, LEG_TOP))
    out.paste(leg, (left, LEG_TOP - LIFT))
    return out


def main():
    idle = Image.open(ROOT + "hero_idle.png").convert("RGBA").crop((0, 0, W, H))
    passing = Image.new("RGBA", (W, H))
    passing.paste(idle, (0, -1))
    frames = [lifted(idle, "left"), passing, lifted(idle, "right"), passing]
    sheet = Image.new("RGBA", (W * len(frames), H))
    for i, frame in enumerate(frames):
        sheet.paste(frame, (W * i, 0))
    sheet.save(ROOT + "hero_walk.png")


if __name__ == "__main__":
    main()
