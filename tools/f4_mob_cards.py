#!/usr/bin/env python3
"""Fichas da F4: uma por criatura do catálogo, em docs/renascimento/MOBS/<id>.md, mais o índice README.md.

    python tools/f4_mob_cards.py            escreve as fichas e o índice
    python tools/f4_mob_cards.py --check    só diz quantas mudariam

Também leva a nota de notas.json para as linhas "criatura" do docs/renascimento/CENSO.csv (nota_visual, problemas,
ação, status e evidência), sem tocar nas outras linhas.

Tudo o que dá para ler dos dados vem dos dados (catálogo, ecologia, geometria, textura, sons, loot, biomas, idiomas).
O que só se sabe olhando (nota visual, o que se viu nas fotos, o que falta fazer) fica em
docs/renascimento/MOBS/notas.json, escrito à mão depois de ver as folhas: {"<id>": {"nota": 4, "visto": "...",
"falta": "...", "evidencia": "..."}}. Uma ficha sem nota diz isso; nunca inventa uma.
"""
import csv
import io
import json
import math
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
ASSETS = RES / 'assets/aetheria'
OUT = ROOT / 'docs/renascimento/MOBS'
NOTES = OUT / 'notas.json'

ROLE = {'passive': 'pacífico', 'neutral': 'neutro', 'hostile': 'hostil', 'elite': 'elite'}
MOVE = {'ground': 'chão', 'fly': 'voo', 'swim': 'nado'}
CHAMPIONS = {'basalt_colossus', 'living_flame', 'tide_guardian', 'gale_lord'}
# Corpos sem ciclos no JSON que se mexem por código próprio (EcologyAnimations.fallback, FantasyRenderers).
CODED = {'comb_jelly': 'pulsar de água-viva', 'farseer': 'flutuar do vigia', 'mimic_octopus': 'tentáculos do polvo',
         'rattlesnake': 'ondular de cobra', 'mudskipper': 'pulo do saltador', 'flutter': 'bater de pétalas',
         'tide_serpent': 'ondular da serpente (FantasyRenderers)'}


def load(path):
    return json.loads(Path(path).read_text(encoding='utf-8'))


def walk(nodes):
    for n in nodes:
        yield n
        yield from walk(n.get('children', []))


def geometry_facts(sid):
    path = ASSETS / f'geometry/{sid}.json'
    if not path.exists():
        return None
    g = load(path)
    bones = list(walk(g.get('nodes', [])))
    boxes = [b for n in bones for b in n.get('boxes', [])]
    extent_u = max((b['uv'][0] + 2 * (b['size'][0] + b['size'][2]) for b in boxes if isinstance(b.get('uv'), list)), default=0)
    extent_v = max((b['uv'][1] + b['size'][1] + b['size'][2] for b in boxes if isinstance(b.get('uv'), list)), default=0)
    cycles = g.get('cycles', [])
    anims = g.get('animations', {})
    return {
        'bones': len(bones), 'boxes': len(boxes), 'bounds': g.get('bounds'),
        'uv_extent': (extent_u, extent_v),
        'cycles_own': sum(1 for c in cycles if not c.get('generated')),
        'cycles_generated': sum(1 for c in cycles if c.get('generated')),
        'drives': sorted({c.get('drive', 'time') for c in cycles}),
        'clips': sorted(anims) if isinstance(anims, dict) else [],
        'poses': sorted(g.get('statePoses', {})) if isinstance(g.get('statePoses'), dict) else [],
        'license': g.get('license', ''), 'source': g.get('source', ''),
    }


def pow2(n):
    return 1 << max(0, math.ceil(math.log2(max(1, n))))


def texture_facts(sid, geo, scale):
    path = ASSETS / f'textures/entity/fantasy/{sid}.png'
    if not path.exists():
        return None
    with Image.open(path) as im:
        w, h = im.size
    facts = {'path': path.relative_to(ROOT).as_posix(), 'size': (w, h)}
    if geo and geo['uv_extent'][0]:
        declared = max(pow2(geo['uv_extent'][0]), pow2(geo['uv_extent'][1]))
        per_px = w / declared
        facts['per_model_px'] = per_px
        # A model pixel is scale/16 of a block: vanilla mobs show 16 texels a block.
        facts['per_block'] = per_px * 16 / max(scale, 1e-6)
    return facts


def loot_lines(sid):
    path = RES / f'data/aetheria/loot_table/entities/{sid}.json'
    if not path.exists():
        return ['sem tabela de loot']
    out = []
    for pool in load(path).get('pools', []):
        cond = ' (só morto por jogador)' if any(c.get('condition') == 'minecraft:killed_by_player' for c in pool.get('conditions', [])) else ''
        for e in pool.get('entries', []):
            count = ''
            for f in e.get('functions', []):
                if f.get('function') == 'minecraft:set_count':
                    c = f['count']
                    count = f" {c.get('min')}–{c.get('max')}" if isinstance(c, dict) else f' {c}'
            out.append(f"`{e.get('name', e.get('type'))}`{count}{cond}")
    return out or ['tabela vazia']


def card(s, p, geo, tex, biomes, sounds, pt, en, note):
    sid = s['id']
    L = [f"# {pt.get('entity.aetheria.' + sid, s['name'])} / {en.get('entity.aetheria.' + sid, sid)} (`{sid}`)", '',
         '> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.', '']
    L += ['## Visão geral', '',
          f"- **Papel:** {ROLE.get(s['role'], s['role'])}; **habilidade:** `{s['ability']}`; **movimento:** {MOVE.get(s['movement'], s['movement'])}",
          f"- **Corpo:** {s['width']} × {s['height']} blocos, escala do modelo {s.get('scale', 1):.2f}",
          f"- **Vida** {s['health']}, **dano** {s['damage']}, **velocidade** {s['speed']}",
          f"- **Origem:** {s.get('source', '?')} ({s.get('license', '?')})", '']
    L += ['## Nota visual', '']
    if note.get('nota') is not None:
        L.append(f"- **Nota:** {note['nota']}/5")
        for key, label in (('visto', 'Visto nas fotos'), ('falta', 'Falta'), ('evidencia', 'Evidência')):
            if note.get(key):
                L.append(f'- **{label}:** {note[key]}')
    else:
        L.append('- Ainda sem nota: precisa da folha de fotos da família.')
    L.append('')
    L += ['## Modelo e textura', '']
    if geo:
        b = geo['bounds'] or [0] * 6
        L.append(f"- {geo['bones']} ossos, {geo['boxes']} cubos; caixa do modelo {b[3]-b[0]:.0f} × {b[4]-b[1]:.0f} × {b[5]-b[2]:.0f} px")
    else:
        L.append('- **sem geometria** em `geometry/`')
    if tex:
        line = f"- Textura `{tex['path']}`, {tex['size'][0]}×{tex['size'][1]}"
        if 'per_block' in tex:
            line += f"; ≈{tex['per_block']:.0f} texels por bloco (vanilla: 16)"
        L.append(line)
    else:
        L.append('- **sem textura** em `textures/entity/fantasy/`')
    L.append('')
    L += ['## Animações', '']
    if sid in CHAMPIONS:
        L.append('- Corpo inteiro animado à mão por `ChampionAnimations` (os ciclos do JSON não são lidos)')
    elif sid in CODED:
        L.append(f'- Movimento escrito no código ({CODED[sid]}), não em ciclos do JSON')
    elif geo:
        L.append(f"- Ciclos: {geo['cycles_own']} próprios, {geo['cycles_generated']} gerados (`tools/generate_fantasy_gaits.py`); acionados por {', '.join(geo['drives']) or 'nada'}")
        L.append(f"- Clipes: {', '.join(geo['clips']) or 'nenhum'}")
        L.append(f"- Poses de estado: {', '.join(geo['poses']) or 'nenhuma'}")
    L.append(f"- Golpes: {', '.join(p.get('attacks', [])) or 'nenhum'} (preparo {p.get('windup')} ticks, alcance {p.get('reach')}, avanço {p.get('lunge')}, clipe `{p.get('attackClip') or '—'}`)")
    L.append('- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.')
    L.append('')
    L += ['## Ecologia', '',
          f"- {pt.get('bestiary.aetheria.ecology.' + p['ecology'], p['ecology'])}; {pt.get('bestiary.aetheria.activity.' + p['activity'], p['activity'])}; meio: {p['medium']}",
          f"- Bando de {p['groupMin']} a {p['groupMax']}, peso de nascimento {p['weight']}"
          + (' (um quarto disso para não hostis)' if s['role'] in ('passive', 'neutral') else ''),
          f"- Comida: `{p['food']}`" if p.get('food') else '- Não aceita comida',
          f"- Anfíbio: {'sim' if p.get('amphibious') else 'não'}; imune a fogo: {'sim' if p.get('fireImmune') else 'não'}", '']
    L += ['## Onde nasce', '']
    L.append('- No santuário do campeão (evento do mundo), não em bioma' if sid in CHAMPIONS else '- ' + (', '.join(f'`{b}`' for b in biomes) if biomes else '**nenhum bioma** lista esta espécie'))
    L.append('')
    L += ['## Sons', '']
    for kind in ('ambientSound', 'hurtSound', 'deathSound'):
        key = p.get(kind)
        files = len(sounds.get(key, {}).get('sounds', [])) if key else 0
        L.append(f"- {kind.replace('Sound', '')}: `{key}` ({files} arquivo{'s' if files != 1 else ''})" if key else f"- {kind.replace('Sound', '')}: nenhum")
    L.append('- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.')
    L.append('')
    L += ['## Loot', ''] + [f'- {x}' for x in loot_lines(sid)] + ['']
    key = f'bestiary.aetheria.champion.{sid}' if sid in CHAMPIONS else f'bestiary.aetheria.lore.{sid}'
    desc_pt, desc_en = pt.get(key), en.get(key)
    L += ['## Bestiário', '',
          f'- pt_br: {desc_pt}' if desc_pt else '- pt_br: **sem texto próprio** (só os rótulos de ecologia e atividade)',
          f'- en_us: {desc_en}' if desc_en else '- en_us: **sem texto próprio**', '']
    return '\n'.join(L)


def censo(notes, check):
    path = ROOT / 'docs/renascimento/CENSO.csv'
    raw = path.read_text(encoding='utf-8')
    rows = list(csv.reader(io.StringIO(raw)))
    head = rows[0]
    col = {name: head.index(name) for name in ('tipo', 'id', 'nota_visual', 'problemas', 'acao', 'status', 'evidencia')}
    for row in rows[1:]:
        note = notes.get(row[col['id']]) if row[col['tipo']] == 'criatura' else None
        if not note:
            continue
        row[col['nota_visual']] = str(note['nota'])
        row[col['problemas']] = note.get('falta', '') and note['visto']
        row[col['acao']] = note.get('falta', '')
        row[col['status']] = 'revisado (F4)' if note['nota'] >= 4 else 'revisado (F4), a melhorar'
        row[col['evidencia']] = note.get('evidencia', '')
    out = io.StringIO()
    csv.writer(out, lineterminator='\r\n' if '\r\n' in raw else '\n').writerows(rows)
    if out.getvalue() != raw:
        if not check:
            path.write_text(out.getvalue(), encoding='utf-8', newline='')
        return 1
    return 0


def main():
    check = '--check' in sys.argv
    creatures = load(RES / 'aetheria_creatures.json')
    eco = load(RES / 'aetheria_ecology.json')
    profiles = {p['id']: p for p in eco['profiles']}
    biomes = {}
    for b in eco['biomes']:
        for sid in b['species']:
            biomes.setdefault(sid, []).append(b['id'])
    sounds = load(ASSETS / 'sounds.json')
    pt, en = load(ASSETS / 'lang/pt_br.json'), load(ASSETS / 'lang/en_us.json')
    notes = load(NOTES) if NOTES.exists() else {}
    OUT.mkdir(parents=True, exist_ok=True)
    changed, rows = 0, []
    for s in sorted(creatures, key=lambda c: c['id']):
        sid = s['id']
        p = profiles[sid]
        geo = geometry_facts(sid)
        tex = texture_facts(sid, geo, s.get('scale', 1))
        note = notes.get(sid, {})
        text = card(s, p, geo, tex, sorted(biomes.get(sid, [])), sounds, pt, en, note) + '\n'
        path = OUT / f'{sid}.md'
        if not path.exists() or path.read_text(encoding='utf-8') != text:
            changed += 1
            if not check:
                path.write_text(text, encoding='utf-8', newline='\n')
        has_lore = (f'bestiary.aetheria.champion.{sid}' if sid in CHAMPIONS else f'bestiary.aetheria.lore.{sid}') in pt
        moving = 'à mão' if sid in CHAMPIONS or sid in CODED else 'sim' if geo and any(d in ('walk', 'fly') for d in geo['drives']) else 'não'
        rows.append((sid, pt.get('entity.aetheria.' + sid, s['name']), ROLE.get(s['role'], s['role']),
                     note.get('nota', '—'), moving, 'sim' if has_lore else 'não', len(biomes.get(sid, []))))
    index = ['# F4 — Fichas das criaturas', '',
             f'{len(rows)} criaturas do catálogo. Gerado por `tools/f4_mob_cards.py`; notas visuais em `notas.json`.', '',
             f"- Com nota visual: {sum(1 for r in rows if r[3] != '—')} de {len(rows)}",
             f"- Com andar dirigido pelo passo ou pelo voo: {sum(1 for r in rows if r[4] == 'sim')} de {len(rows)}, mais {sum(1 for r in rows if r[4] == 'à mão')} com movimento escrito no código",
             f"- Com texto próprio no bestiário: {sum(1 for r in rows if r[5] == 'sim')} de {len(rows)}",
             f"- Sem bioma de nascimento: {sum(1 for r in rows if r[6] == 0)}", '',
             '| Criatura | Nome | Papel | Nota | Anda | Texto | Biomas |', '|---|---|---|---|---|---|---|']
    index += [f'| [`{r[0]}`]({r[0]}.md) | {r[1]} | {r[2]} | {r[3]} | {r[4]} | {r[5]} | {r[6]} |' for r in rows]
    text = '\n'.join(index) + '\n'
    path = OUT / 'README.md'
    if not path.exists() or path.read_text(encoding='utf-8') != text:
        changed += 1
        if not check:
            path.write_text(text, encoding='utf-8', newline='\n')
    changed += censo(notes, check)
    print(f'{len(rows)} fichas; {changed} arquivo(s) {"mudariam" if check else "escritos"}')


if __name__ == '__main__':
    main()
