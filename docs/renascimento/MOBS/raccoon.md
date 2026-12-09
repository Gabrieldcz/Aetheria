# Guaxinim / Raccoon (`raccoon`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.6 × 0.5 blocos, escala do modelo 0.48
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 10 cubos; caixa do modelo 11 × 16 × 42 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/raccoon.png`, 64×64; ≈33 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 6 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: attack
- Poses de estado: rest
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.58, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Coletor oportunista; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `minecraft:beach`, `minecraft:birch_forest`, `minecraft:dark_forest`, `minecraft:forest`, `minecraft:mangrove_swamp`, `minecraft:old_growth_birch_forest`, `minecraft:old_growth_spruce_taiga`, `minecraft:plains`, `minecraft:taiga`

## Sons

- ambient: `ecology.raccoon.ambient` (3 arquivos)
- hurt: `ecology.raccoon.hurt` (2 arquivos)
- death: `ecology.raccoon.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_raccoon_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Revira o chão da floresta atrás de comida. Inofensivo. Aceita sementes.
- en_us: Rummages the forest floor for food. Harmless. Takes seeds.

