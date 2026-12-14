"""Draws the 16x16 quiz item textures: the scroll (掛け軸 style: a hanging scroll with two wooden
rollers) and the Hidensho (秘伝書: a stab-bound book).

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


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    images = []
    for tier in TIERS:
        img = draw(tier)
        img.save(OUT / f"scroll_{tier}.png")
        book = draw_book(tier)
        book.save(OUT / f"hidensho_{tier}.png")
        images.append((img, book))
    preview = Image.new("RGBA", (16 * 4 + 3 * 2, 16 * 2 + 2), (60, 60, 60, 255))
    for i, (img, book) in enumerate(images):
        preview.alpha_composite(img, (i * 18, 0))
        preview.alpha_composite(book, (i * 18, 18))
    preview = preview.resize((preview.width * 12, preview.height * 12), Image.NEAREST)
    (ROOT / "build").mkdir(exist_ok=True)
    preview.save(ROOT / "build/scroll_preview.png")
    print("wrote", 2 * len(images), "textures to", OUT)


if __name__ == "__main__":
    main()
