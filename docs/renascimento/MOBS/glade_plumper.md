# Plumper da Clareira / Glade Plumper (`glade_plumper`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 1.1 × 1.1 blocos, escala do modelo 1.96
- **Vida** 22, **dano** 4, **velocidade** 0.28
- **Origem:** Mystical Wildlife (MIT)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-plains.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 5 ossos, 5 cubos; caixa do modelo 21 × 9 × 27 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/glade_plumper.png`, 64×48; ≈8 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 5 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 1.49, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:moonlit_forest`, `aetheria:prism_forest`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:flower_forest`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:plains`, `minecraft:sunflower_plains`

## Sons

- ambient: `ecology.glade_plumper.ambient` (3 arquivos)
- hurt: `ecology.glade_plumper.hurt` (3 arquivos)
- death: `ecology.glade_plumper.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:porkchop` (só morto por jogador)
- `aetheria:eco_glade_plumper_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Bichinho redondo das planícies. Inofensivo. Aceita sementes.
- en_us: A round little creature of the plains. Harmless. Takes seeds.

