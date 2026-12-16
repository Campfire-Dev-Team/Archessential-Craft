"""Generate small draft sprites for the Basic Studies update."""

from pathlib import Path

if (Path(__file__).parent.parent / "art/v050/material_atlas.aseprite").exists():
    raise SystemExit("Reviewed 0.5.0 art exists. Edit the Aseprite source and use tools/export_reviewed_art_v050.py; this legacy draft generator is disabled.")

from PIL import Image, ImageDraw


ROOT = Path(__file__).parent / "src/main/resources/assets/archessential/textures"


def save(name, draw_sprite):
    folder, filename = name.split("/", 1)
    target = ROOT / folder / f"{filename}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw_sprite(ImageDraw.Draw(image))
    image.save(target)
    print(target)


def ore(d):
    d.rectangle((0, 0, 15, 15), fill="#353c43")
    for x, y, color in [
        (0, 0, "#4e565a"), (4, 0, "#20272d"), (9, 0, "#4a5359"),
        (13, 1, "#1e252b"), (1, 4, "#1f272d"), (5, 5, "#50585e"),
        (11, 4, "#242d34"), (14, 7, "#505961"), (0, 10, "#242b31"),
        (7, 10, "#515b60"), (12, 11, "#20292e"), (2, 14, "#4c555b"),
    ]:
        d.rectangle((x, y, min(x + 2, 15), min(y + 2, 15)), fill=color)
    d.polygon([(2, 2), (5, 2), (6, 4), (4, 5), (5, 7), (2, 8), (1, 6)], fill="#72b9b7")
    d.rectangle((3, 3, 4, 4), fill="#d6eeec")
    d.polygon([(10, 7), (13, 6), (14, 9), (12, 10), (13, 12), (10, 13), (8, 11)], fill="#6fb3b1")
    d.rectangle((11, 8, 12, 9), fill="#d5eeeb")
    d.rectangle((7, 1, 8, 2), fill="#87ceca")


def raw(d):
    d.polygon([(3, 3), (8, 1), (13, 4), (14, 10), (10, 14), (4, 13), (1, 9)], fill="#263f49")
    d.polygon([(4, 3), (8, 2), (12, 4), (13, 9), (9, 12), (4, 11), (2, 8)], fill="#6bafb2")
    d.polygon([(5, 4), (8, 3), (11, 5), (9, 7), (5, 7)], fill="#cae9e5")
    d.polygon([(3, 9), (7, 8), (10, 10), (8, 12), (4, 11)], fill="#478390")
    d.point((11, 8), fill="#e6f4f0")


def ingot(d):
    d.polygon([(3, 5), (11, 5), (14, 8), (12, 12), (2, 12), (1, 8)], fill="#26424e")
    d.polygon([(3, 5), (11, 5), (13, 8), (2, 8)], fill="#d2eeec")
    d.polygon([(2, 9), (13, 9), (12, 11), (2, 11)], fill="#74b7bd")
    d.line([(4, 6), (10, 6)], fill="#ffffff", width=1)
    d.line([(4, 10), (10, 10)], fill="#a4d6d7", width=1)


def lens(d):
    d.ellipse((2, 1, 12, 11), fill="#52465e", outline="#d4b874", width=2)
    d.ellipse((4, 3, 10, 9), fill="#72bdd0")
    d.polygon([(5, 4), (9, 4), (6, 8), (4, 7)], fill="#d0edee")
    d.line([(10, 10), (14, 14)], fill="#423447", width=3)
    d.line([(11, 11), (14, 14)], fill="#b69a66", width=1)


if __name__ == "__main__":
    save("block/deepslate_mithril_ore", ore)
    save("item/raw_mithril", raw)
    save("item/mithril_ingot", ingot)
    save("item/magic_lens", lens)
