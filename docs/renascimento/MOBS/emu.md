# Emu / Emu (`emu`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `peck`; **movimento:** chão
- **Corpo:** 0.8 × 1.7 blocos, escala do modelo 0.68
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 13 cubos; caixa do modelo 12 × 40 × 32 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/emu.png`, 128×128; ≈24 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 18 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: dodge_left, dodge_right, peck_ground, puzzled, scratch
- Poses de estado: nenhuma
- Golpes: jab (preparo 10 ticks, alcance 0.83, avanço 0.38, clipe `peck_ground`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:sunflower_plains`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.emu.ambient` (3 arquivos)
- hurt: `ecology.emu.hurt` (3 arquivos)
- death: `ecology.emu.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_emu_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ave grande que corre pela savana. Se provocada, bica com força. Aceita sementes.
- en_us: A big bird that runs across the savanna. Provoked, it pecks hard. Takes seeds.

