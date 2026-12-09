#!/usr/bin/env python3
"""F4: uma folha por família (habitat do catálogo) com a página de bestiário de cada criatura.

    python tools/f4_family_sheet.py <label> [saida]

<label> é o rótulo de uma rodada de tools/f12_view.py com --bestiary (pasta view-<label>-s10102026). A folha põe,
para cada criatura, a prévia do modelo (quadro "a") em tamanho real, com o nome e o id. Saída padrão:
docs/renascimento/f4/familia-<habitat>.png.
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
CROP = (600, 228, 1160, 452)      # a prévia do bestiário em 1280x800, escala de interface 2
COLS, LABEL = 3, 20


def font():
    for name in ('arial.ttf', 'DejaVuSans.ttf'):
        try:
            return ImageFont.truetype(name, 14)
        except OSError:
            pass
    return ImageFont.load_default()


def main(label, out=None):
    shots = ROOT / 'docs/qa-attempts/f12' / f'view-{label}-s10102026'
    out = Path(out) if out else ROOT / 'docs/renascimento/f4'
    out.mkdir(parents=True, exist_ok=True)
    creatures = json.loads((ROOT / 'src/main/resources/aetheria_creatures.json').read_text(encoding='utf-8'))
    families = {}
    for c in creatures:
        families.setdefault(c['habitat'], []).append(c)
    w, h = CROP[2] - CROP[0], CROP[3] - CROP[1]
    made, label_font = 0, font()
    for habitat, members in sorted(families.items()):
        found = [(c, shots / f"f12-gait-{c['id']}-a.png") for c in members]
        found = [(c, p) for c, p in found if p.exists()]
        if not found:
            continue
        rows = (len(found) + COLS - 1) // COLS
        sheet = Image.new('RGB', (COLS * w, rows * (h + LABEL)), (20, 22, 30))
        draw = ImageDraw.Draw(sheet)
        for i, (c, path) in enumerate(found):
            x, y = (i % COLS) * w, (i // COLS) * (h + LABEL)
            sheet.paste(Image.open(path).convert('RGB').crop(CROP), (x, y + LABEL))
            draw.text((x + 6, y + 4), f"{c['name']}  ({c['id']}, {c['role']})", fill=(255, 230, 150), font=label_font)
        sheet.save(out / f'familia-{habitat}.png')
        made += 1
        print(habitat, len(found), 'de', len(members))
    print(made, 'folhas em', out)


if __name__ == '__main__':
    main(*sys.argv[1:3])
