#!/usr/bin/env python3
"""Gameplay layout of the six interiors: walkable floor, collision, hotspots and occluders.

Usage: python3 tools/art/generate_interior_layout.py   (from the repository root, needs Pillow)

The room backgrounds are not changed. For every piece of floor furniture this script repeats
its drawing calls on an empty canvas to get its exact silhouette, cuts those pixels out of the
finished background into one small atlas per room, and writes the atlas rectangles together
with the collision and hotspot data into the "interiors" section of the manifest.

All coordinates are world units (one background pixel). Boxes are [x, y, width, height].
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw

import generate_interiors as art

ASSETS = Path("app/src/main/assets/game")
MANIFEST = ASSETS / "manifest.json"
ATLAS_WIDTH = 256
# Left, top, width, height of the floor the player may stand on (the same in every room).
# It stops at the back wall, the front wall and the edge of a 16:9 screen.
WALKABLE = [84, 150, 632, 242]
SPAWN = [300, 386]


class Silhouette(art.Scene):
    """Records only solid furniture pixels: no shadows, glows or translucent veils."""

    def __init__(self):
        super().__init__(0)
        self.image = Image.new("RGBA", (art.W, art.H), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.image)

    def shadow(self, *args, **kwargs):
        pass

    def light(self, *args, **kwargs):
        pass

    def veil(self, *args, **kwargs):
        pass


def thing(collision, draw=None):
    """One piece of furniture: its ground footprint boxes and how to draw it."""
    return {"collision": collision, "draw": draw}


def hotspot(identifier, kind, visual, zone):
    """[visual] is what gets highlighted; [zone] is where the player's feet must be."""
    return {"id": identifier, "kind": kind, "visual": visual, "zone": zone}


# ---- shared furniture ---------------------------------------------------------------------
def column(x):
    ramp = (art.STONE[2], art.STONE[3], art.STONE[4])
    return thing([[x - 4, 150, 30, 12]], lambda s: s.column(x, ramp))


def plant(x, y):
    return thing([[x - 9, y - 8, 18, 8]], lambda s: s.plant(x, y))


def barrel(x, y, liquid=None):
    return thing([[x - 14, y - 10, 28, 10]], lambda s: s.barrel(x, y, liquid=liquid))


def round_table(x, y):
    return thing([[x - 26, y + 4, 52, 14]], lambda s: s.round_table(x, y))


def stool(x, y):
    return thing([[x - 8, y + 2, 16, 8]], lambda s: s.stool(x, y))


def crystal(x, y, height):
    return thing([[x - 10, y - 8, 20, 8]], lambda s: s.crystal(x, y, height))


def door_posts():
    """The two posts of the doorway reach a little into the floor in every room."""
    def post(x):
        def draw(s):
            s.box(x, art.SILL - 14, 9, 40, art.GOLD[1], light=art.GOLD[2], dark=art.GOLD[0])
            s.box(x - 1, art.SILL - 18, 11, 6, art.GOLD[2], dark=art.GOLD[0])
        return thing([[x - 1, 386, 11, 6]], draw)
    return [post(254), post(338)]


# ---- rooms ----------------------------------------------------------------------------------
def lobby():
    def desk(s):
        s.block(222, 160, 156, 18, 34, (art.WOOD[2], art.WOOD[3], art.WOOD[5]))
        s.box(246, 152, 28, 14, art.VIOLET[3])
        s.candle(350, 166, 12)
        s.ellipse(322, 163, 6, 4, fill=art.GOLD[3], outline=art.INK)
        s.rect(321, 155, 3, 5, art.GOLD[2], art.INK)

    # The floor behind the counter is closed: the desk is taller than the player.
    things = [column(88), column(500), column(690), thing([[222, 150, 156, 62]], desk)]
    for x, y in ((142, 300), (456, 316), (600, 230), (650, 330)):
        things += [round_table(x, y), stool(x - 40, y + 8), stool(x + 40, y + 8)]
    things += [stool(142, 334), stool(456, 350)]
    things += [plant(x, y) for x, y in ((96, 196), (518, 196), (232, 388), (368, 388), (710, 196))]
    things += [barrel(96, 372), barrel(124, 384)]
    # Closes the unreachable corner behind the two barrels.
    things += [thing([[84, 372, 28, 20]])]
    spots = [
        hotspot("reception", "RECEPTION", [222, 150, 156, 62], [232, 213, 136, 34]),
        hotspot("roster-board", "ROSTER_BOARD", [394, 56, 96, 74], [392, 150, 100, 40]),
    ]
    return things, spots


def training():
    def dummy(x, y):
        def draw(s):
            s.box(x - 3, y - 18, 7, 20, art.WOOD[2])
            s.box(x - 18, y - 36, 37, 7, art.WOOD[4])
            s.box(x - 10, y - 42, 21, 27, art.SAND[1])
            s.ellipse(x, y - 50, 9, 9, fill=art.SAND[2], outline=art.INK)
            s.box(x - 12, y - 1, 25, 6, art.WOOD[3])
        return thing([[x - 12, y - 4, 25, 9]], draw)

    def ring_post(x, y):
        def draw(s):
            s.box(x - 2, y - 24, 10, 30, art.WOOD[3])
            s.box(x - 3, y - 29, 12, 7, art.GOLD[2])
        return thing([[x - 2, y - 2, 10, 8]], draw)

    def ropes(s):
        for y in (206, 214):
            s.line([(192, y), (408, y)], art.RED[2], 2)

    def bag(s):
        s.box(498, 252, 7, 92, art.WOOD[2])
        s.box(470, 252, 35, 7, art.WOOD[3])
        s.line([(477, 259), (477, 278)], art.METAL[2], 2)
        s.box(467, 276, 21, 46, art.RED[1])

    def bench(s):
        for x in (103, 179):
            s.box(x, 384, 7, 10, art.WOOD[1])
        s.block(100, 372, 88, 12, 6, (art.WOOD[2], art.WOOD[3], art.WOOD[5]))

    def weights(s):
        for x in (384, 412, 440):
            s.ellipse(x - 8, 376, 6, 8, fill=art.METAL[1], outline=art.INK)
            s.ellipse(x + 8, 376, 6, 8, fill=art.METAL[1], outline=art.INK)
            s.box(x - 6, 374, 13, 4, art.METAL[2])

    things = [dummy(112, 236), dummy(112, 318), dummy(472, 232)]
    things += [ring_post(x, y) for x, y in ((186, 222), (408, 222), (186, 348), (408, 348))]
    # The north side of the ring is roped off; the other sides are open.
    things += [thing([[194, 222, 212, 6]], ropes)]
    things += [thing([[466, 332, 41, 12]], bag), thing([[100, 378, 88, 14]], bench),
               thing([[370, 374, 85, 10]], weights)]
    things += [barrel(216, 386, art.TEAL[4]), barrel(500, 196), barrel(600, 232), barrel(636, 244)]
    spots = [
        hotspot("dummy-west", "TRAINING_DUMMY", [94, 177, 37, 64], [94, 212, 66, 58]),
        hotspot("dummy-east", "TRAINING_DUMMY", [454, 173, 37, 64], [424, 208, 70, 54]),
        hotspot("sparring-ring", "TRAINING_AREA", [186, 222, 228, 132], [236, 254, 128, 72]),
    ]
    return things, spots


def synthesis():
    def altar(s):
        s.ellipse(300, 286, 62, 26, fill=art.STONE[1], outline=art.INK)
        s.rect(238, 262, 125, 24, art.STONE[2])
        s.ellipse(300, 260, 62, 26, fill=art.STONE[3], outline=art.INK)
        s.crystal(300, 244, 40)

    def bench(s):
        s.table(92, 222, 110, 22, leg=22)
        for i, color in enumerate((art.TEAL[4], art.VIOLET[5], art.RED[3], art.GOLD[3], art.BLUE[4])):
            s.flask(108 + i * 20, 236, color, i % 3)
        s.line([(108, 218), (108, 204), (148, 204), (148, 220)], art.GOLD[2], 3)
        s.line([(148, 210), (188, 210), (188, 222)], art.GOLD[2], 3)

    def desk(s):
        s.table(96, 330, 92, 20, leg=18)
        s.box(108, 322, 30, 16, art.VIOLET[3])
        s.flask(154, 344, art.TEAL[4], 0)
        s.candle(176, 342, 12)

    def cauldron(s):
        for x in (436, 484):
            s.box(x, 326, 7, 16, art.STONE[1])
        s.ellipse(462, 312, 32, 27, fill="#241f33", outline=art.INK)
        s.ellipse(462, 291, 30, 10, fill=art.METAL[1], outline=art.INK)

    def pedestal(x, y):
        def draw(s):
            s.box(x - 9, y - 10, 19, 12, art.STONE[3])
            s.crystal(x, y - 8, 28)
        return thing([[x - 9, y - 8, 19, 10]], draw)

    def shelf_table(s):
        s.table(440, 184, 70, 14, leg=14)
        for x in (452, 470, 492):
            s.flask(x, 192, art.VIOLET[5], 2)

    things = [
        thing([[262, 260, 77, 52], [240, 272, 121, 28]], altar),
        thing([[92, 240, 110, 26]], bench),
        thing([[96, 346, 92, 22]], desk),
        thing([[432, 318, 61, 24]], cauldron),
        thing([[440, 196, 70, 16]], shelf_table),
        thing([[590, 336, 100, 20]], lambda s: s.table(590, 320, 100, 20)),
    ]
    things += [pedestal(x, y) for x, y in ((214, 196), (386, 196), (214, 372), (386, 372))]
    things += [barrel(140, 382, art.VIOLET[4]), barrel(164, 388, art.VIOLET[4])]
    things += [crystal(600, 250, 46), crystal(668, 250, 46)]
    spots = [
        hotspot("synthesis-altar", "SYNTHESIS_ALTAR", [238, 204, 125, 108], [216, 238, 168, 100]),
        hotspot("material-table", "MATERIAL_TABLE", [92, 204, 110, 62], [92, 262, 120, 46]),
    ]
    return things, spots


def blacksmith():
    def forge(s):
        s.fireplace(166, 96, 130, 72)

    def bellows(s):
        s.poly([(104, 156), (156, 166), (156, 180), (104, 188)], art.WOOD[3])
        s.box(154, 169, 18, 6, art.METAL[1])
        s.box(96, 166, 10, 12, art.WOOD[4])

    def anvil(s):
        s.box(286, 270, 34, 26, art.WOOD[3])
        s.ellipse(303, 270, 17, 5, fill=art.WOOD[4], outline=art.INK)
        s.box(292, 256, 22, 14, art.METAL[0])
        s.poly([(266, 240), (330, 240), (330, 252), (314, 258), (290, 258), (282, 250), (266, 246)], art.METAL[1])
        s.box(300, 232, 26, 8, art.FIRE[3])
        s.line([(276, 238), (254, 222)], art.WOOD[4], 4)
        s.box(244, 214, 18, 11, art.METAL[2])

    def coal(s):
        for x, y in ((104, 256), (116, 250), (128, 246), (138, 256), (122, 258), (112, 244)):
            s.ellipse(x, y, 7, 6, fill="#282537", outline=art.INK)

    def bench(s):
        s.table(92, 318, 108, 24, leg=18, ramp=(art.WOOD[1], art.WOOD[3], art.WOOD[4]))
        for row, count in enumerate((3, 2)):
            for i in range(count):
                x, y = 104 + i * 22 + row * 11, 326 - row * 7
                s.poly([(x + 3, y), (x + 17, y), (x + 20, y + 8), (x, y + 8)], art.METAL[2])
        s.box(172, 320, 16, 14, art.METAL[1])

    def stand(x, y):
        def draw(s):
            s.block(x - 18, y - 16, 37, 8, 8, (art.STONE[1], art.STONE[3], art.STONE[5]))
        return thing([[x - 18, y - 8, 37, 8]], draw)

    def mannequin(x):
        def draw(s):
            s.box(x - 2, 206, 5, 26, art.WOOD[2])
            s.box(x - 11, 228, 23, 5, art.WOOD[3])
            s.poly([(x - 16, 180), (x + 16, 180), (x + 11, 212), (x - 11, 212)], art.METAL[1])
            s.ellipse(x - 15, 183, 7, 7, fill=art.METAL[2], outline=art.INK)
            s.ellipse(x + 15, 183, 7, 7, fill=art.METAL[2], outline=art.INK)
            s.ellipse(x, 171, 8, 9, fill=art.METAL[2], outline=art.INK)
            s.rect(x - 1, 158, 3, 6, art.VIOLET[4], art.INK)
        return thing([[x - 12, 223, 24, 10]], draw)

    things = [
        thing([[160, 150, 142, 20]], forge),
        thing([[96, 164, 76, 24]], bellows),
        thing([[268, 276, 60, 20]], anvil),
        thing([[96, 244, 52, 18]], coal),
        thing([[92, 336, 108, 24]], bench),
        thing([[586, 286, 100, 20]], lambda s: s.table(586, 270, 100, 20)),
        mannequin(430), mannequin(488),
        barrel(378, 284, art.TEAL[4]), barrel(96, 382), barrel(600, 240), barrel(660, 340),
    ]
    things += [stand(x, y) for x, y in ((424, 334), (484, 334), (424, 374), (484, 374))]
    spots = [
        hotspot("forge", "FORGE", [160, 88, 142, 82], [170, 171, 122, 36]),
        hotspot("workbench", "EQUIPMENT_WORKBENCH", [92, 311, 108, 49], [92, 302, 124, 76]),
    ]
    return things, spots


def recreation():
    def bed(y, blanket):
        def draw(s):
            s.box(84, y, 12, 60, art.WOOD[3])
            s.box(94, y + 10, 88, 46, art.WOOD[2])
            s.box(96, y + 8, 84, 40, art.SAND[3])
            s.box(126, y + 6, 56, 44, blanket)
            s.box(180, y + 6, 8, 52, art.WOOD[3])
        return thing([[84, y + 18, 104, 42]], draw)

    def couch(s):
        s.box(232, 164, 136, 30, art.VIOLET[2])
        s.box(232, 188, 136, 22, art.VIOLET[3])
        for x in (222, 366):
            s.box(x, 176, 14, 36, art.VIOLET[2])
        s.box(244, 178, 24, 18, art.GOLD[2])
        s.box(332, 178, 24, 18, art.TEAL[3])

    def tea(s):
        s.table(258, 244, 84, 24, leg=10)
        s.ellipse(286, 250, 10, 8, fill=art.METAL[3], outline=art.INK)
        s.line([(295, 248), (304, 243)], art.METAL[2], 3)
        for x in (312, 326):
            s.box(x, 250, 8, 8, art.TEAL[4])

    def towels(s):
        s.box(498, 372, 26, 14, art.SAND[3])

    things = [bed(168, art.VIOLET[3]), bed(244, art.BLUE[2]), bed(320, art.TEAL[2])]
    things += [thing([[222, 182, 158, 30]], couch), thing([[258, 258, 84, 20]], tea)]
    things += [stool(232, 262), stool(368, 262)]
    # The bath is flat, so it blocks the way but never covers anyone.
    things += [thing([[400, 272, 96, 96], [378, 296, 140, 48], [386, 282, 124, 76]])]
    things += [thing([[498, 374, 26, 12]], towels)]
    things += [plant(x, y) for x, y in (
        (96, 176), (204, 182), (404, 182), (516, 196), (228, 390), (372, 390), (520, 388), (710, 196))]
    things += [thing([[584, 236, 92, 22]], lambda s: s.table(584, 220, 92, 22)), round_table(640, 330)]
    spots = [
        hotspot("beds", "RESTING_AREA", [84, 168, 104, 212], [190, 200, 40, 176]),
        hotspot("lounge", "LOUNGE", [222, 164, 158, 114], [244, 280, 112, 42]),
    ]
    return things, spots


def summoning():
    def pillar(x, y):
        def draw(s):
            s.block(x - 12, y - 14, 25, 8, 10, (art.STONE[1], art.STONE[3], art.STONE[4]))
            s.box(x - 7, y - 52, 15, 40, art.STONE[2])
            s.box(x - 10, y - 57, 21, 7, art.GOLD[2])
            s.crystal(x, y - 57, 24)
        return thing([[x - 12, y - 6, 25, 10]], draw)

    def candles(x, y):
        def draw(s):
            for dx, height in ((-7, 8), (0, 13), (7, 6)):
                s.candle(x + dx, y, height, glow=False)
        return thing([[x - 9, y - 6, 18, 6]], draw)

    def plinth(s):
        s.block(468, 266, 45, 10, 14, (art.STONE[1], art.STONE[3], art.STONE[5]))
        s.box(472, 196, 37, 62, "#1d1633")

    things = [pillar(x, y) for x, y in ((150, 222), (450, 222), (140, 344), (460, 344))]
    things += [candles(x, y) for x, y in ((182, 196), (418, 196), (176, 372), (424, 372), (300, 184))]
    things += [thing([[468, 274, 45, 16]], plinth)]
    things += [thing([[80, 380, 30, 8]], lambda s: (s.crystal(88, 388, 40), s.crystal(100, 388, 40)))]
    things += [crystal(94, 214, 46), crystal(504, 390, 38), crystal(610, 260, 50),
               crystal(680, 260, 50), crystal(640, 370, 36)]
    spots = [
        hotspot("summoning-circle", "SUMMONING_CIRCLE", [166, 188, 268, 168], [240, 238, 120, 70]),
        hotspot("summoning-altar", "SUMMONING_ALTAR", [238, 48, 125, 101], [244, 151, 112, 42]),
    ]
    return things, spots


ROOMS = {
    "LOBBY": lobby, "TRAINING": training, "SYNTHESIS": synthesis,
    "BLACKSMITH": blacksmith, "RECREATION": recreation, "SUMMONING": summoning,
}

# Hero spots from v1.0 that now fall inside a furniture footprint, and where they move to.
MOVED_HERO_SLOTS = {"LOBBY": {(152, 348): [164, 352]}}


# ---- output ---------------------------------------------------------------------------------
def build_atlas(name, things):
    """Cuts every drawable piece out of the finished background and packs the pieces."""
    background = Image.open(ASSETS / "interiors" / f"{name}.png").convert("RGBA")
    pieces = []
    for item in things:
        if item["draw"] is None:
            continue
        shape = Silhouette()
        item["draw"](shape)
        mask = shape.image.getchannel("A").point(lambda a: 255 if a else 0)
        box = mask.getbbox()
        piece = Image.new("RGBA", (box[2] - box[0], box[3] - box[1]), (0, 0, 0, 0))
        piece.paste(background.crop(box), (0, 0), mask.crop(box))
        depth = max(y + h for _, y, _, h in item["collision"])
        pieces.append((piece, box, depth))

    # Simple shelf packing, tallest first, one transparent pixel between pieces.
    order = sorted(range(len(pieces)), key=lambda i: (-pieces[i][0].height, i))
    places, x, y, shelf = {}, 0, 0, 0
    for i in order:
        piece = pieces[i][0]
        if x + piece.width > ATLAS_WIDTH:
            x, y, shelf = 0, y + shelf + 1, 0
        places[i] = (x, y)
        x += piece.width + 1
        shelf = max(shelf, piece.height)
    atlas = Image.new("RGBA", (ATLAS_WIDTH, y + shelf), (0, 0, 0, 0))
    occluders = []
    for i, (piece, box, depth) in enumerate(pieces):
        atlas.paste(piece, places[i])
        occluders.append({
            "src": [places[i][0], places[i][1], piece.width, piece.height],
            "pos": [box[0], box[1]],
            "depth": depth,
        })
    occluders.sort(key=lambda o: (o["depth"], o["pos"]))
    atlas.save(ASSETS / "interiors" / f"{name}_front.png", optimize=True)
    return atlas.size, occluders


def main():
    manifest = json.loads(MANIFEST.read_text())
    for room, define in ROOMS.items():
        name = room.lower()
        things, spots = define()
        things += door_posts()
        size, occluders = build_atlas(name, things)
        manifest["assets"][f"interior_{name}_front"] = {
            "file": f"interiors/{name}_front.png", "size": list(size), "worldSize": list(size),
        }
        previous = manifest["interiors"][room]
        manifest["interiors"][room] = {
            "asset": previous["asset"],
            "front": f"interior_{name}_front",
            "player": SPAWN,
            "walkable": WALKABLE,
            "collision": [box for item in things for box in item["collision"]],
            "occluders": occluders,
            "hotspots": spots,
            "heroSlots": [MOVED_HERO_SLOTS.get(room, {}).get(tuple(slot), slot) for slot in previous["heroSlots"]],
        }
    MANIFEST.write_text(json.dumps(manifest, indent=1))


if __name__ == "__main__":
    main()
