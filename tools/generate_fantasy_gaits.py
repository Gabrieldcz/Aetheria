"""F4: gives a real walk and run to the licensed fantasy rigs whose upstream animation lived in Java we never run.

The ecology importer reads walk/swing/flap/bob cycles out of the upstream setupAnim; the fantasy importer cannot, so
those rigs fell back to a generic wobble. This reads each rig's bones (names and where they sit) and writes the same
kind of cycles EcologyAnimations already plays:

- legs: the hip of each leg swings, the knee follows a little later; two legs alternate, four trot (diagonal pairs
  together), six or more walk in tripods (insects swing the hip sideways, as their legs stand out from the body);
- arms: alternate against the leg of their side; arms down by the legs are front legs and walk as legs;
- wings: beat while flying (and fold still on the ground);
- tails: a wave down the chain while walking and a slow sway at rest; fins paddle;
- body: a bounce twice a stride; head: a small nod with it.

Which side a bone is on comes from where it sits (its pivot), not from its name: some rigs mirror "R" bones as "R_1".
Upstream cycles are never touched. A rig whose upstream cycles already walk or fly is left alone; one whose upstream
cycles only idle (their walk lived in Java) keeps them and gets a walk on the bones they leave free. Every generated
cycle is marked ("generated": true) and rewritten each run, so this is idempotent. Run after tools/import_fantasy_models.py (which calls it). Usage:
python tools/generate_fantasy_gaits.py [--check]   (--check prints what would change, writes nothing)
"""
import json
import math
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GEO = ROOT / 'src/main/resources/assets/aetheria/geometry'
CATALOG = ROOT / 'src/main/resources/aetheria_creatures.json'
MARK = 'generated (tools/generate_fantasy_gaits.py)'
# Rigs that move on their own terms (EcologyAnimations.fallback, SeaAnimations): left alone.
# Hoppers push off with both hind legs at once.
HOPPERS = {'kangaroo', 'jerboa', 'rain_frog', 'warped_toad', 'bunfungus'}
HEAVY = {'vrontausaurus'}    # broad, low-slung grazers: short leg swing reads as weight (F4)
# The four elemental champions are posed by hand (ChampionAnimations); cycles would never be read.
OWN_MOTION = {'basalt_colossus', 'living_flame', 'tide_guardian', 'gale_lord', 'comb_jelly', 'farseer', 'mimic_octopus', 'rattlesnake', 'mudskipper', 'flutter', 'tide_serpent'}

SKIP = re.compile(r'^(cube_[0-9a-f]+|scene|saddle.*|stirrup.*|chest[lr]?|rein.*|noseband|spike\d*|teeth\d*|tooth.*|.*eye.*|.*pupil.*|crest.*|comb\d*|horn.*|antler.*|mirror.*)$')


def kind(n):
    n = n.lower()
    if SKIP.match(n) or 'spine' in n: return None
    if re.match(r'^root\d', n): return 'leg'                    # a walking tree walks on its roots
    if re.match(r'^(leaves|branches)\d', n): return 'sway'
    if re.search(r'wing', n) and not re.search(r'finger', n): return 'wing'
    if re.search(r'leg|thigh|shin|foot|feet', n) and not re.search(r'toe|claw', n): return 'leg'
    if re.search(r'arm', n) and 'forearm' not in n and 'wing' not in n: return 'arm'
    if 'forearm' in n: return 'forearm'
    if re.search(r'^tail|tail\d|_tail|tail_', n) or n == 'tail' or 'fluke' in n: return 'tail'
    if re.search(r'^fin|fin[lr]|fin_|_fin', n): return 'fin'
    if n.startswith('neck'): return 'neck'
    if n in ('head', 'headbase', 'h_head', 'head_pivot', 'headpivot'): return 'head'
    return None


def bones(nodes, origin=(0., 0., 0.), parent=None, out=None):
    out = [] if out is None else out
    for n in nodes:
        at = tuple(o + p for o, p in zip(origin, n.get('pivot', [0, 0, 0])))
        out.append({'name': n['name'], 'kind': kind(n['name']), 'at': at, 'parent': parent})
        bones(n.get('children', []), at, out[-1], out)
    return out


def chain_root(b, k):
    """The bone is the top of its chain of this kind (its parent is not of the same kind)."""
    return b['kind'] == k and (b['parent'] is None or b['parent']['kind'] != k)


def gait(geo, spec, sid='', taken=frozenset()):
    bs = [b for b in bones(geo['nodes']) if b['name'].lower() not in taken]
    height = max(1e-3, geo['bounds'][4] - geo['bounds'][1]) if geo.get('bounds') else 16.
    legs = [b for b in bs if chain_root(b, 'leg')]
    arms = [b for b in bs if chain_root(b, 'arm')]
    if legs and arms:
        # Arms down at the legs' height are front legs (a turtle, a crab's walking arms): they walk as legs.
        low = min(b['at'][1] for b in legs); high = max(b['at'][1] for b in legs)
        if all(abs(a['at'][1] - (low + high) / 2) < .25 * height for a in arms):
            legs += arms; arms = []
    cycles = []

    def add(bone, k, speed, degree, phase=0., invert=False, weight=0., drive='walk'):
        cycles.append({'bone': bone['name'], 'kind': k, 'speed': round(speed, 3), 'degree': round(degree, 3), 'invert': invert,
                       'phase': round(phase, 3), 'weight': weight, 'drive': drive, 'generated': True})

    side = lambda b: 1 if b['at'][0] >= 0 else -1
    stride = .7 if height > 20 else .9          # big beasts take longer strides
    many = len(legs) >= 6
    if legs:
        for s in (1, -1):
            row = sorted([b for b in legs if side(b) == s], key=lambda b: b['at'][2])    # front (-z) to back
            for i, b in enumerate(row):
                if sid in HOPPERS: ph = 0
                elif len(legs) <= 2: ph = 0 if s > 0 else math.pi
                elif many: ph = ((i + (0 if s > 0 else 1)) % 2) * math.pi
                else: ph = ((i + (0 if s > 0 else 1)) % 2) * math.pi            # four: diagonal pairs
                add(b, 'swing' if many else 'walk', stride, .35 if many else (.4 if sid in HEAVY else .6), ph, invert=many and s < 0)
                # The joint below the hip follows a little behind it.
                knee = next((c for c in bs if c['parent'] is b and c['kind'] == 'leg'), None)
                if knee: add(knee, 'walk', stride, .3 if many else .35, ph + .9)
    if arms:
        for b in arms:
            add(b, 'walk', stride, .45, math.pi if side(b) > 0 else 0)
            low = next((c for c in bs if c['parent'] is b and c['kind'] in ('arm', 'forearm')), None)
            if low: add(low, 'walk', stride, .2, (math.pi if side(b) > 0 else 0) + .7)
    for b in bs:
        if chain_root(b, 'wing'):
            add(b, 'flap', .55, .7, 0, invert=side(b) < 0, drive='fly')
            tip = next((c for c in bs if c['parent'] is b and c['kind'] == 'wing'), None)
            if tip: add(tip, 'flap', .55, .35, .8, invert=side(b) < 0, drive='fly')
    tails = [b for b in bs if b['kind'] == 'tail']
    for i, b in enumerate(tails[:10]):
        add(b, 'swing', stride, .1 + .02 * i, -.6 * i)
        add(b, 'swing', .08, .03 + .01 * i, -.5 * i, drive='time')
    for i, b in enumerate(x for x in bs if x['kind'] == 'sway'):
        add(b, 'flap', .05, .04, i * 1.7, drive='time')
    for b in bs:
        if chain_root(b, 'fin'): add(b, 'flap', .3, .18, 0, invert=side(b) < 0, drive='time')
    neck = next((b for b in bs if chain_root(b, 'neck')), None) or next((b for b in bs if b['kind'] == 'head'), None)
    if neck: add(neck, 'walk', stride * 2, .05)
    # The body bobs: a root named like a torso, else the first root that is not a limb (a leg root bobbing alone hops).
    roots = [b for b in bs if b['parent'] is None]
    body = next((b for b in roots if re.match(r'^(body|torso|chest|main)', b['name'].lower())), None) \
        or next((b for b in roots if b['kind'] not in ('leg', 'arm', 'wing', 'tail', 'fin')), None)
    if body and legs:
        add(body, 'bob', stride * 2, .5 if height > 20 else .35, invert=True)
    elif body and spec.get('flying'):
        add(body, 'bob', .1, .6, drive='time')
    return cycles


def main():
    check = '--check' in sys.argv
    specs = {s['id']: s for s in json.loads(CATALOG.read_text(encoding='utf-8'))}
    changed = []
    for path in sorted(GEO.glob('*.json')):
        sid = path.stem
        if sid not in specs or sid in OWN_MOTION: continue
        geo = json.loads(path.read_text(encoding='utf-8'))
        # Older output marked the whole rig instead of each cycle.
        mine = geo.get('gaitSource') == MARK
        upstream = [] if mine else [c for c in geo.get('cycles', []) if not c.get('generated')]
        if any(c['drive'] in ('walk', 'fly') for c in upstream): continue          # upstream already walks
        cyc = gait(geo, specs[sid], sid, frozenset(c['bone'].lower() for c in upstream))
        if not cyc: continue
        new = dict(geo); new.pop('gaitSource', None); new['cycles'] = upstream + cyc; new.setdefault('animations', {})
        if new != geo:
            changed.append((sid, len(cyc), sorted({c['bone'] for c in cyc if c['drive'] == 'walk' and c['kind'] in ('walk', 'swing')})[:8]))
            if not check: path.write_text(json.dumps(new, ensure_ascii=False, indent=2), encoding='utf-8')
    for c in changed: print(*c)
    print(('would change' if check else 'changed'), len(changed), 'rigs')


if __name__ == '__main__':
    main()
