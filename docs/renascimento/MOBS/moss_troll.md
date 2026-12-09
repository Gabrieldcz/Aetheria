# Troll Musgoso / Moss Troll (`moss_troll`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `quake`; **movimento:** chão
- **Corpo:** 1.4 × 2.8 blocos, escala do modelo 0.72
- **Vida** 72, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** pequeno e escuro no retrato, pouca leitura da forma
- **Falta:** contraste da textura (musgo mais claro nas bordas)
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 33 ossos, 33 cubos; caixa do modelo 41 × 62 × 27 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/moss_troll.png`, 256×128; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slam, slash_r (preparo 14 ticks, alcance 0.83, avanço 0.31, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo à noite; meio: land
- Bando de 1 a 1, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `aetheria:prism_forest`, `minecraft:dark_forest`, `minecraft:forest`, `minecraft:old_growth_spruce_taiga`

## Sons

- ambient: `ecology.moss_troll.ambient` (3 arquivos)
- hurt: `ecology.moss_troll.hurt` (3 arquivos)
- death: `ecology.moss_troll.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_moss_troll_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Dorme coberto de musgo e caça à noite. A pancada no chão faz tremer um círculo e joga longe: saia da marca.
- en_us: Sleeps covered in moss and hunts at night. Its slam shakes a circle of ground and throws you back: leave the mark.

