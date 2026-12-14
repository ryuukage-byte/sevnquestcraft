"""Draws the 16x16 item textures: the scroll (掛け軸 style: a hanging scroll with two wooden
rollers), the Hidensho (秘伝書: a stab-bound book) and the お札 Ofuda talismans.

Run from the project folder:  python scripts/make_textures.py
Writes src/main/resources/assets/sevnquestcraft/textures/item/{scroll,hidensho}_<tier>.png
and build/scroll_preview.png (all eight, scaled up, for a quick look).
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/sevnquestcraft/textures/item"

# Shared palette
T = (0, 0, 0, 0)
WOOD_D = (74, 44, 24, 255)
WOOD = (122, 78, 42, 255)
WOOD_L = (160, 110, 62, 255)
PAPER_D = (196, 172, 128, 255)
PAPER = (232, 214, 172, 255)
PAPER_L = (246, 234, 204, 255)
INK = (40, 32, 30, 255)
SEAL = (196, 40, 36, 255)

# Per tier: (cord / mounting colour dark, light, knob colour)
TIERS = {
    "n5": ((120, 120, 120, 255), (190, 190, 190, 255), (220, 220, 220, 255)),
    "n4": ((176, 128, 20, 255), (236, 196, 60, 255), (250, 222, 110, 255)),
    "n3": ((24, 120, 140, 255), (70, 196, 210, 255), (140, 232, 240, 255)),
    "extreme": ((96, 30, 130, 255), (170, 80, 210, 255), (220, 150, 250, 255)),
}

# Map: . transparent, c cord, m mounting (tier fabric), w wood, W wood light, d wood dark,
# k roller knob, p paper, P paper light, s paper shade, i ink, r red seal
ART = [
    "......cc........",
    ".....c..c.......",
    "....c....c......",
    "..kdwwwwwwwwdk..",
    "..kdWWWWWWWWdk..",
    "...mmmmmmmmmm...",
    "...mPPPPPPPPsm..",
    "...mPiiPPiPPsm..",
    "...mPPiPPiiPsm..",
    "...mPiiPPPPPsm..",
    "...mPPiPPiiPsm..",
    "...mPiPiPPiPsm..",
    "...mPPPPPPPPsm..",
    "...mmmmmmmmmm...",
    "..kdwwwwwwwwdk..",
    "...dddddddddd...",
]
ART = [row.ljust(16, ".")[:16] for row in ART]


def draw(tier: str) -> Image.Image:
    m_dark, m_light, knob = TIERS[tier]
    colours = {
        ".": T, "c": m_dark, "m": m_light, "w": WOOD, "W": WOOD_L, "d": WOOD_D,
        "k": knob, "p": PAPER, "P": PAPER_L, "s": PAPER_D, "i": INK, "r": SEAL,
    }
    img = Image.new("RGBA", (16, 16), T)
    for y, row in enumerate(ART):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colours[ch])
    if tier == "extreme":
        # Red hanko seal in the lower right of the paper.
        for x, y in [(10, 11), (11, 11), (10, 12), (11, 12)]:
            img.putpixel((x, y), SEAL)
    return img


# Hidensho (秘伝書): a stab-bound (和綴じ) book. b spine, t binding thread, C cover, c cover shade,
# l title slip, i ink, e page edges.
BOOK = [
    "................",
    ".bbCCCCCCCCCCCc.",
    ".btCCCCCCClllCc.",
    ".bbCCCCCCClilCc.",
    ".btCCCCCCClllCc.",
    ".bbCCCCCCClilCc.",
    ".btCCCCCCClllCc.",
    ".bbCCCCCCClilCc.",
    ".btCCCCCCClllCc.",
    ".bbCCCCCCCCCCCc.",
    ".btCCCCCCCCCCCc.",
    ".bbCCCCCCCCCCCc.",
    ".btCCCCCCCCCCCc.",
    ".bbcccccccccccc.",
    "..eeeeeeeeeeeee.",
    "................",
]
SPINE = (36, 26, 26, 255)
THREAD = (240, 236, 220, 255)


def draw_book(tier: str) -> Image.Image:
    m_dark, m_light, _ = TIERS[tier]
    colours = {".": T, "b": SPINE, "t": THREAD, "C": m_light, "c": m_dark,
               "l": PAPER_L, "i": INK, "e": PAPER_D}
    img = Image.new("RGBA", (16, 16), T)
    for y, row in enumerate(BOOK):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colours[ch])
    if tier == "extreme":
        img.putpixel((11, 10), SEAL)
        img.putpixel((12, 11), SEAL)
    return img


# Ofuda (お札): a vertical paper talisman. a band (type colour), A band shade, p paper,
# s paper shade, i ink mark (type glyph), r red seal.
OFUDA = [
    "................",
    "......aaaa......",
    ".....aAAAAa.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPPPs.....",
    ".....pPPrrs.....",
    ".....pPPrrs.....",
    ".....pPPPPs.....",
    ".....aAAAAa.....",
    "................",
]
# Per type: band colour, shade, and a small ink glyph drawn in the paper (x, y) cells.
OFUDA_TYPES = {
    "hama": ((236, 236, 236, 255), (180, 40, 40, 255), [(7, 4), (8, 4), (7, 5), (8, 5), (7, 6), (8, 7), (7, 8), (8, 8), (7, 9)]),
    "kaminari": ((250, 210, 40, 255), (150, 110, 10, 255), [(8, 3), (7, 4), (7, 5), (8, 5), (8, 6), (7, 7), (7, 8), (8, 8), (8, 9)]),
    "chikara": ((200, 60, 40, 255), (120, 30, 20, 255), [(7, 3), (8, 3), (8, 4), (7, 5), (8, 5), (7, 6), (8, 7), (7, 8), (7, 9)]),
    "mamori": ((60, 110, 200, 255), (30, 60, 120, 255), [(7, 3), (8, 3), (6, 4), (9, 4), (7, 5), (8, 5), (7, 6), (8, 7), (7, 8), (8, 8)]),
    "iyashi": ((90, 190, 100, 255), (40, 110, 50, 255), [(7, 4), (8, 4), (6, 5), (9, 5), (7, 6), (8, 6), (7, 7), (8, 7), (7, 8)]),
    "kaze": ((150, 220, 230, 255), (70, 140, 160, 255), [(6, 4), (7, 4), (8, 5), (9, 5), (6, 6), (7, 6), (8, 7), (9, 7), (7, 8)]),
    "kikan": ((150, 90, 200, 255), (80, 40, 120, 255), [(7, 3), (8, 4), (6, 5), (9, 5), (7, 6), (8, 6), (7, 7), (8, 8), (7, 9), (8, 9)]),
    "umi": ((40, 90, 190, 255), (20, 50, 110, 255), [(6, 4), (8, 4), (7, 5), (9, 5), (6, 7), (8, 7), (7, 8), (9, 8)]),
    "hosaku": ((230, 170, 40, 255), (140, 100, 20, 255), [(7, 3), (8, 3), (7, 4), (8, 4), (6, 5), (9, 5), (7, 6), (8, 6), (7, 7), (8, 8), (7, 9)]),
    "kekkai": ((240, 240, 250, 255), (120, 120, 170, 255), [(6, 4), (7, 4), (8, 4), (9, 4), (6, 5), (9, 5), (6, 6), (9, 6), (6, 7), (7, 7), (8, 7), (9, 7)]),
}

# 福袋 Fukubukuro: a red cloth lucky bag tied with a gold cord. R red, D dark red, L light red,
# g gold cord, w white 福 patch, i ink.
BAG = [
    "................",
    "......g..g......",
    ".....RgggR......",
    "......ggg.......",
    ".....DRRRL......",
    "....DRRRRRL.....",
    "...DRRRRRRRL....",
    "..DRRwwwwRRRL...",
    "..DRRwiiwRRRL...",
    "..DRRwiiwRRRL...",
    "..DRRwwwwRRRL...",
    "..DRRRRRRRRRL...",
    "..DDRRRRRRRRL...",
    "...DDRRRRRLL....",
    "....DDDDDDD.....",
    "................",
]


def draw_bag() -> Image.Image:
    colours = {".": T, "R": (200, 30, 40, 255), "D": (120, 15, 25, 255), "L": (235, 80, 80, 255),
               "g": (240, 190, 50, 255), "w": PAPER_L, "i": INK}
    img = Image.new("RGBA", (16, 16), T)
    for y, row in enumerate(BAG):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colours[ch])
    return img


def draw_ofuda(kind: str) -> Image.Image:
    band, shade, glyph = OFUDA_TYPES[kind]
    colours = {".": T, "a": shade, "A": band, "p": PAPER, "P": PAPER_L, "s": PAPER_D, "r": SEAL}
    img = Image.new("RGBA", (16, 16), T)
    for y, row in enumerate(OFUDA):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colours[ch])
    for x, y in glyph:
        img.putpixel((x, y), INK)
    return img


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    images = []
    for tier in TIERS:
        img = draw(tier)
        img.save(OUT / f"scroll_{tier}.png")
        book = draw_book(tier)
        book.save(OUT / f"hidensho_{tier}.png")
        images.append((img, book))
    ofuda = []
    for kind in OFUDA_TYPES:
        img = draw_ofuda(kind)
        img.save(OUT / f"ofuda_{kind}.png")
        ofuda.append(img)
    bag = draw_bag()
    bag.save(OUT / "fukubukuro.png")
    preview = Image.new("RGBA", (18 * 6, 18 * 5), (60, 60, 60, 255))
    for i, (img, book) in enumerate(images):
        preview.alpha_composite(img, (i * 18, 0))
        preview.alpha_composite(book, (i * 18, 18))
    for i, img in enumerate(ofuda):
        preview.alpha_composite(img, ((i % 6) * 18, 36 + (i // 6) * 18))
    preview.alpha_composite(bag, (5 * 18, 72))
    preview = preview.resize((preview.width * 12, preview.height * 12), Image.NEAREST)
    (ROOT / "build").mkdir(exist_ok=True)
    preview.save(ROOT / "build/scroll_preview.png")
    print("wrote", 2 * len(images), "textures to", OUT)


if __name__ == "__main__":
    main()
