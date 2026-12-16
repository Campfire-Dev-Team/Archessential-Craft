"""Crop approved Aseprite atlases; never regenerate or redesign their pixels."""
import json
import os
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ART_ROOT = Path(os.environ.get("ARCHESSENTIAL_ART_ROOT", ROOT / "art_sources"))
ART = ART_ROOT / "v050"
DEST = ROOT / "src/main/resources/assets/archessential/textures"

atlas = Image.open(ART / "material_atlas.png")
for name, xy in json.loads((ART / "atlas_manifest.json").read_text()).items():
    directory = "block" if name.startswith(("machine_", "crucible_", "deepslate_")) else "item"
    out = DEST / directory
    out.mkdir(parents=True, exist_ok=True)
    x, y = xy["x"], xy["y"]
    atlas.crop((x, y, x + 16, y + 16)).save(out / f"{name}.png")

effects = Image.open(ART / "effects.png")
out = DEST / "mob_effect"
out.mkdir(parents=True, exist_ok=True)
for i, name in enumerate(json.loads((ART / "effect_manifest.json").read_text())):
    effects.crop((18 * i, 0, 18 * (i + 1), 18)).save(out / f"{name}.png")
alloy_dir = ART_ROOT / "plixel-alloys-20261215/final"
if (alloy_dir / "manifest.json").exists():
    for entry in json.loads((alloy_dir / "manifest.json").read_text(encoding="utf-8")):
        from shutil import copyfile
        copyfile(alloy_dir / (entry["id"] + ".png"), DEST / "item" / (entry["id"] + ".png"))
print("Exported reviewed textures, effect sprites and any approved alloy overrides")
