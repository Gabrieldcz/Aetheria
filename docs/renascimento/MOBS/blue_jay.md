# Gaio-azul / Blue Jay (`blue_jay`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** voo
- **Corpo:** 0.3 × 0.4 blocos, escala do modelo 0.54
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 9 cubos; caixa do modelo 6 × 12 × 20 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/blue_jay.png`, 64×64; ≈30 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 16 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, idle, walk
- Clipes: nenhum
- Poses de estado: fly
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.56, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Ave de pequeno porte; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `aetheria:prism_forest`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:flower_forest`, `minecraft:forest`, `minecraft:grove`, `minecraft:meadow`, `minecraft:old_growth_birch_forest`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:plains`, `minecraft:sunflower_plains`, `minecraft:taiga`

## Sons

- ambient: `ecology.blue_jay.ambient` (3 arquivos)
- hurt: `ecology.blue_jay.hurt` (2 arquivos)
- death: `ecology.blue_jay.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_blue_jay_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pássaro azul das copas, ativo de dia. Inofensivo. Aceita sementes.
- en_us: A blue bird of the treetops, active by day. Harmless. Takes seeds.

