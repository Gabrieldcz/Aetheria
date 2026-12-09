#!/usr/bin/env python3
"""Melee data of every creature, derived from its own model (Renascimento round, front F3).

For each profile of aetheria_ecology.json this writes:

  windup, attackTicks  the tick the blow lands on and the length of the whole swing, by the size of the body:
                       small things strike fast, big things take their time and can be read
  reach                blocks its blow carries beyond its own box, from where the front of the model really is
  lunge                blocks the drawn body throws itself forward at the contact frame, so that mouth or claw is
                       seen arriving at the edge of that reach
  attacks              the blows it has (client/model/StrikeAnimations draws them, the server only counts them):
                       "bite", "paw_l", "slash_r", "slam", "sting", "jab", "ram", "dive", "whirl", "engulf", or an
                       authored clip of the rig as "clip:<name>@<contact tick>"

Idempotent: run it again after changing a model or a rule here. The attack clip named by the older `attackClip`
field is left alone (validate_ecology.py still checks it) and no longer drives the melee animation.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
ECOLOGY = RES / 'aetheria_ecology.json'

# The blows of the hostile and elite species, and of the neutral ones whose rig is unusual, chosen by looking at the
# model. Everything else gets its blows from its bones (see auto()).
STYLES = {
    'thorn_cockatrice': ['jab', 'bite'],
    'runic_cyclops': ['slam', 'slash_r', 'slash_l'],
    'dune_maw': ['bite', 'engulf'],
    'frost_beast': ['bite', 'paw_r', 'paw_l'],
    'crypt_ghoul': ['slash_r', 'slash_l'],
    'root_scuttler': ['bite', 'sting'],
    'lantern_wraith': ['slash_r', 'slash_l'],
    'moon_gorgon': ['slash_r', 'slash_l', 'bite'],
    'amber_queen': ['bite', 'jab', 'paw_r'],
    'amber_sentinel': ['sting', 'bite', 'paw_l'],
    'bronze_raptor': ['dive', 'bite'],
    'moss_troll': ['slam', 'slash_r'],
    'ember_drake': ['bite', 'paw_r', 'paw_l'],
    'frost_drake': ['bite', 'paw_l', 'paw_r'],
    'tide_serpent': ['bite', 'dive'],  # its head swims above its prey: the second blow stoops on it
    'crimson_mosquito': ['jab', 'dive'],
    'crocodile': ['clip:lunge@8', 'bite'],
    'drop_bear': ['clip:swipe_r@10', 'clip:swipe_l@10', 'clip:bite@7'],
    'enderiophage': ['jab', 'engulf'],
    'farseer': ['ram', 'jab', 'engulf'],  # a mask in a frame of arms: it throws its whole self
    'frilled_shark': ['bite', 'ram'],
    'froststalker': ['clip:slash_r@7', 'clip:slash_l@7', 'clip:bite@8'],
    'guster': ['whirl', 'ram'],
    'hammerhead_shark': ['ram', 'bite'],
    'komodo_dragon': ['bite', 'paw_r'],
    'mimicube': ['engulf', 'ram'],
    'sea_bear': ['slash_r', 'slash_l', 'bite'],
    'skelewag': ['clip:stab@4', 'ram'],
    'skreecher': ['slash_r', 'slash_l'],
    'snow_leopard': ['clip:attack_r@8', 'clip:attack_l@8', 'bite'],
    'soul_vulture': ['dive', 'jab'],
    'straddler': ['ram', 'engulf'],
    'tarantula_hawk': ['sting', 'dive'],
    'tiger': ['clip:paw_r@8', 'clip:paw_l@8', 'bite'],
    'warped_mosco': ['clip:punch_r@15', 'clip:punch_l@15', 'clip:slam@20'],
    # the elemental champions keep the poses of util/ChampionPoses; the list only names their blows for the sounds
    'basalt_colossus': ['slam', 'slash_r'],
    'living_flame': ['slash_r', 'slash_l'],
    'tide_guardian': ['slash_r', 'bite'],
    'gale_lord': ['slash_r', 'slash_l'],
    # neutral animals with a blow of their own
    'grizzly_bear': ['paw_r', 'paw_l', 'bite'],
    'gorilla': ['slam', 'slash_r'],
    'elephant': ['ram', 'slam'],
    'rhinoceros': ['ram'],
    'moose': ['ram'],
    'bison': ['ram'],
    'tusklin': ['ram'],
    'rune_ibex': ['ram'],
    'kangaroo': ['slash_r', 'slash_l'],
    'rattlesnake': ['bite'],
    'emu': ['jab'],
    'shoebill': ['jab'],
    'bald_eagle': ['dive', 'jab'],
    'orca': ['bite', 'ram'],
    'cachalot_whale': ['ram'],
    'giant_squid': ['engulf'],
    'mimic_octopus': ['engulf'],
    'mantis_shrimp': ['jab'],
    'river_crab': ['jab'],
    'walking_sapling': ['slash_r', 'slash_l'],
    'bunfungus': ['slam', 'slash_r'],
    'mungus': ['ram'],
    'rocky_roller': ['ram'],
    'warped_toad': ['jab', 'bite'],
    'feathered_wyrm': ['bite', 'dive'],
    'cloud_hippogryph': ['jab', 'paw_r'],
    'laviathan': ['ram'],
}
# The lunge where the photographed contact frame showed the rule of thumb wrong (tools/renascimento_strike_sheet.py).
LUNGE = {
    'tide_serpent': .1,  # its swimming pose carries the head well ahead of the resting bounds
    'crypt_ghoul': .35,  # its arms reach further than its resting bounds show
    'moon_gorgon': .15,
    'farseer': .5,       # the frame of arms stands ahead of the mask
    'straddler': .7,
    'warped_mosco': .1,  # F4: at .73, then .3, its punch clip still carried the body into the dummy (f4strike1)
}
# The reach, likewise: the sea serpent's head swims some three blocks ahead of its middle.
REACH = {
    'tide_serpent': 2.6,
    'warped_mosco': 1.4,  # F4: the punch clip throws long arms and the body well ahead of its box (f4strike1)
}
# The timing where the arena showed the size rule wrong (AETHERIA_QA_ONLY=attack, phase sprint).
TIMING = {
    'komodo_dragon': (15, 30),  # F16: its long head reaches 1.66 blocks; at windup 10 a runner never left that reach
}
KINDS = {'bite', 'paw_l', 'paw_r', 'slash_l', 'slash_r', 'slam', 'sting', 'jab', 'ram', 'dive', 'whirl', 'engulf'}


def bones(nodes):
    out = []
    for node in nodes:
        out.append(node['name'].lower())
        out.extend(bones(node.get('children', [])))
    return out


def auto(spec, names):
    """Blows for a rig nobody chose them for: wings stoop, jaws bite, arms on an upright body swing, the rest ram."""
    has = lambda pattern: any(re.search(pattern, n) for n in names)
    out = []
    if spec['movement'] == 'fly':
        out.append('dive')
    if has(r'jaw|mandible|fang|teeth|tooth'):
        out.append('bite')
    if has(r'stinger'):
        out.append('sting')
    if has(r'arm') and spec['height'] > spec['width'] * 1.35:
        out += ['slash_r', 'slash_l']
    elif has(r'^(arm|leg)_?(left|right)$|^(left|right)_?(arm|leg)$|^legl1$|^leg_?front') and spec['movement'] == 'ground' and not out:
        out += ['bite']
    if has(r'beak|bill') and 'bite' not in out:
        out.append('jab')
    if not out:
        out.append('ram' if spec['movement'] != 'fly' else 'dive')
    return out[:3]


def timing(spec):
    """(windup, attackTicks): the heavier the body, the longer it winds up and the longer it takes to recover."""
    w, h, hp = spec['width'], spec['height'], spec['health']
    elite = spec['role'] == 'elite'
    if w >= 1.9 or hp >= 200:
        return 16, 34
    if elite or w >= 1.4 or h >= 2.5 or hp >= 70:
        return 14, 30
    if w < .85 and h < 1.45 or hp <= 18:
        return 7, 20
    return 10, 24


ARM = re.compile(r'(?:left|right)_?(?:upper)?arm(?:pivot)?|(?:upper)?arm_?(?:left|right|l|r)|shoulder_(?:left|right)')
UPPER = re.compile(r'upperbody|upper_body|bodyupper|body_upper|torso|chest')


def arm_length(nodes):
    """Pixels from shoulder to fist of the first arm of the rig: its longest box plus that of the forearm it carries."""
    longest = lambda node: max((max(box['size']) for box in node.get('boxes', [])), default=0)
    for node in nodes:
        if ARM.fullmatch(node['name'].lower()):
            return longest(node) + max((longest(child) for child in node.get('children', [])), default=0)
        found = arm_length(node.get('children', []))
        if found:
            return found
    return 0


def reach(spec, geometry, styles):
    """(reach, lunge) in blocks.

    The front of the model is where its bounds say it is, at the creature's scale. A body that stands upright and
    swings its arms (client/model/StrikeAnimations.Rig.upright) reaches as far as its arm thrown forward does, which
    the bounds of the resting pose do not show. The lunge is what is left between that and the near side of its prey
    standing at the edge of its reach: mouth, claw or fist is seen arriving there on the contact frame.
    """
    half = spec['width'] / 2
    bounds = geometry.get('bounds')
    front = -bounds[2] * spec['scale'] / 16 if bounds else half
    front = max(front, half * .5)
    cap = min(2.6, 1.2 + .9 * spec['width'])
    r = max(.83, min(cap, front + .45 - half))
    names = bones(geometry['nodes'])
    armed = styles[0].split('_')[0] in ('slash', 'slam') and any(UPPER.fullmatch(n) for n in names)
    tip = max(front, arm_length(geometry['nodes']) * spec['scale'] / 16 * .85) if armed else front
    lunge = max(.1, min(1.5, half + r - .1 - tip))
    return round(r, 2), round(lunge, 2)


def main():
    creatures = {c['id']: c for c in json.loads((RES / 'aetheria_creatures.json').read_text(encoding='utf-8'))}
    raw = ECOLOGY.read_bytes()
    eol = '\r\n' if b'\r\n' in raw else '\n'
    data = json.loads(raw.decode('utf-8'))
    rows = []
    for profile in data['profiles']:
        spec = creatures[profile['id']]
        geometry = json.loads((RES / 'assets/aetheria/geometry' / f"{spec['id']}.json").read_text(encoding='utf-8'))
        names = bones(geometry['nodes'])
        styles = STYLES.get(spec['id']) or auto(spec, names)
        for style in styles:
            if style.startswith('clip:'):
                name, contact = style[5:].split('@')
                clip = geometry.get('animations', {}).get(name)
                assert clip and 0 < float(contact) < clip['ticks'], (spec['id'], style)
            else:
                assert style in KINDS, (spec['id'], style)
        profile['windup'], profile['attackTicks'] = TIMING.get(spec['id']) or timing(spec)
        profile['reach'], profile['lunge'] = reach(spec, geometry, styles)
        profile['reach'] = REACH.get(spec['id'], profile['reach'])
        profile['lunge'] = LUNGE.get(spec['id'], profile['lunge'])
        profile['attacks'] = styles
        rows.append((spec['id'], spec['role'], profile['windup'], profile['attackTicks'], profile['reach'], profile['lunge'], ' '.join(styles)))
    text = json.dumps(data, ensure_ascii=False, indent=2) + '\n'
    ECOLOGY.write_bytes(text.replace('\n', eol).encode('utf-8'))
    if '--table' in sys.argv:
        for row in rows:
            print('%-26s %-8s windup=%-2d swing=%-2d reach=%-4s lunge=%-4s %s' % row)
    print(f'{len(rows)} profiles written')


if __name__ == '__main__':
    main()
