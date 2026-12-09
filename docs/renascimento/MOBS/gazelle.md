# Gazela / Gazelle (`gazelle`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `herd`; **movimento:** chão
- **Corpo:** 0.7 × 1.25 blocos, escala do modelo 0.54
- **Vida** 10, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 13 ossos, 13 cubos; caixa do modelo 9 × 37 × 27 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/gazelle.png`, 64×64; ≈30 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 14 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: eat_grass, flick_ears, flick_tail
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.55, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cherry_grove`, `minecraft:flower_forest`, `minecraft:meadow`, `minecraft:plains`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:sunflower_plains`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.gazelle.ambient` (3 arquivos)
- hurt: `ecology.gazelle.hurt` (2 arquivos)
- death: `ecology.gazelle.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_gazelle_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Corre em pequenos grupos pela savana. Inofensiva e rápida. Aceita trigo.
- en_us: Runs in small groups across the savanna. Harmless and quick. Takes wheat.

