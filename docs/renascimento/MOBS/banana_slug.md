# Lesma-banana / Banana Slug (`banana_slug`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.35 × 0.2 blocos, escala do modelo 0.80
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 6 ossos, 5 cubos; caixa do modelo 5 × 4 × 26 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/banana_slug.png`, 64×64; ≈20 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 1 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Decompositor; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `aetheria:mata_fechada`, `minecraft:birch_forest`, `minecraft:dark_forest`, `minecraft:dripstone_caves`, `minecraft:flower_forest`, `minecraft:forest`, `minecraft:lush_caves`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:sunflower_plains`, `minecraft:swamp`

## Sons

- ambient: `ecology.banana_slug.ambient` (3 arquivos)
- hurt: `ecology.banana_slug.hurt` (3 arquivos)
- death: `ecology.banana_slug.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_banana_slug_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Lesma amarela que limpa o chão da floresta. Inofensiva. Aceita trigo.
- en_us: A yellow slug that cleans the forest floor. Harmless. Takes wheat.

