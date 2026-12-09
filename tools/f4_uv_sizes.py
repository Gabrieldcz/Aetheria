"""Give every box of the sculpted models the size its texture was painted for.

import_fantasy_models.py --identity-only stretches 13 licensed models per axis (a wider Serpente das Marés, a lower
Vrontossauro, longer drake wings...). Minecraft lays a box's faces out on the texture from the box's own size, so a
stretched box read its faces from the wrong texels, often blank ones: the body showed holes and floating strips.

This reads each upstream model again through the importer, takes every box's original size and writes it as
"uvSize" next to the sculpted "size" in the current geometry, matched by node name and box order, without touching
anything else in the file. FantasyRenderers builds such a box at uvSize, so the faces land where they were painted,
and shrinks or grows it to "size" with a per-axis Dilation, which moves the corners and leaves the texture alone.

    python tools/f4_uv_sizes.py           writes the 13 geometries
    python tools/f4_uv_sizes.py --check   only reports
"""
import json
import sys
from pathlib import Path

sys.argv = [sys.argv[0]] + [a for a in sys.argv[1:] if a == '--check']
import import_fantasy_models as imp  # noqa: E402  (reads its sources from third_party_sources)

ROOT = Path(__file__).resolve().parents[1]
GEO = ROOT / 'src/main/resources/assets/aetheria/geometry'
IDS = ['amber_drone', 'amber_queen', 'amber_sentinel', 'amber_soldier', 'amber_worker', 'dune_maw', 'ember_drake',
       'feathered_wyrm', 'frost_drake', 'moss_troll', 'tide_serpent', 'velvet_lurker', 'vrontausaurus']


def upstream(sid):
    model = next(x for x in imp.CATALOG if x[0] == sid)[1]
    if sid in ('velvet_lurker', 'vrontausaurus'):
        return imp.java_model(imp.SRC / 'mysticalwildlife' / f'Model{model}.java')
    java = imp.SRC / 'iceandfire' / f'Model{model}.java'
    return imp.java_model(java) if java.exists() else imp.tabula(imp.SRC / 'iceandfire' / f'{model}.tbl')


def boxes(nodes, out):
    for n in nodes:
        out.setdefault(n['name'], []).append(n['boxes'])
        boxes(n['children'], out)
    return out


def main(check):
    changed = 0
    for sid in IDS:
        path = GEO / f'{sid}.json'
        raw = path.read_text(encoding='utf-8')
        g = json.loads(raw)
        source = boxes(upstream(sid)['nodes'], {})
        seen = {}
        count = 0

        def walk(nodes):
            nonlocal count
            for n in nodes:
                index = seen.get(n['name'], 0)
                seen[n['name']] = index + 1
                original = source[n['name']][index]
                assert len(original) == len(n['boxes']), (sid, n['name'])
                for box, old in zip(n['boxes'], original):
                    assert box['uv'] == old['uv'] or [int(v) for v in box['uv']] == [int(v) for v in old['uv']], (sid, n['name'])
                    if [round(a, 4) for a in box['size']] != [round(b, 4) for b in old['size']]:
                        box['uvSize'] = [float(v) for v in old['size']]
                        count += 1
                    else:
                        box.pop('uvSize', None)
                walk(n['children'])

        walk(g['nodes'])
        text = json.dumps(g, ensure_ascii=False, indent=2) + ('\n' if raw.endswith('\n') else '')
        if text != raw:
            changed += 1
            if not check:
                path.write_text(text, encoding='utf-8')
        print(f'{sid}: {count} caixas com uvSize')
    print(f'{changed} arquivo(s) {"mudariam" if check else "escritos"}')


if __name__ == '__main__':
    main('--check' in sys.argv)
