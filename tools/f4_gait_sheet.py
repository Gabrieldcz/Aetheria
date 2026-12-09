"""F4: contact sheet of the bestiary gait shots (tools/f12_view.py --bestiary).

Each row is one creature: its preview at two moments 3 ticks apart, before and after (if a before run is given), so a
rig that stands still shows two equal frames. Usage:
python tools/f4_gait_sheet.py <after-label> [<before-label>] [out.png]
Labels are f12_view labels (view-<label>-s10102026). Also prints, per creature, how much the two frames differ.
"""
import sys
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageStat

ROOT = Path(__file__).resolve().parents[1]
CROP = (600, 228, 1160, 452)      # the bestiary's creature preview at 1280x800, gui scale 2


def folder(label): return ROOT / 'docs/qa-attempts/f12' / f'view-{label}-s10102026'


def frames(label, cid):
    d = folder(label); a, b = d / f'f12-gait-{cid}-a.png', d / f'f12-gait-{cid}-b.png'
    if not (a.exists() and b.exists()): return None
    return Image.open(a).convert('RGB').crop(CROP), Image.open(b).convert('RGB').crop(CROP)


def motion(pair):
    """Mean per-pixel change between the two frames: 0 is a statue."""
    return sum(ImageStat.Stat(ImageChops.difference(*pair)).mean) / 3


def main(after, before=None, out=None):
    ids = sorted({p.stem[len('f12-gait-'):-2] for p in folder(after).glob('f12-gait-*-a.png')})
    w, h = CROP[2] - CROP[0], CROP[3] - CROP[1]; s = .75; tw, th = int(w * s), int(h * s)
    cols = 4 if before else 2
    sheet = Image.new('RGB', (cols * tw + 180, len(ids) * th), (20, 22, 30)); dr = ImageDraw.Draw(sheet)
    for r, cid in enumerate(ids):
        runs = ([before] if before else []) + [after]; x = 180; note = []
        for label in runs:
            pair = frames(label, cid)
            if pair is None: x += 2 * tw; note.append('-'); continue
            for im in pair: sheet.paste(im.resize((tw, th)), (x, r * th)); x += tw
            note.append(f'{motion(pair):.2f}')
        dr.text((6, r * th + 6), cid, fill=(255, 230, 150)); dr.text((6, r * th + 24), ' -> '.join(note), fill=(180, 220, 255))
        print(cid, ' -> '.join(note))
    out = Path(out) if out else folder(after) / 'gait-sheet.png'
    sheet.save(out); print('sheet', out)


if __name__ == '__main__':
    main(*sys.argv[1:4])
