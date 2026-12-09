# Cicáptera / Cicaptera (`cicaptera`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `glow`; **movimento:** voo
- **Corpo:** 0.5 × 0.45 blocos, escala do modelo 1.15
- **Vida** 10, **dano** 4, **velocidade** 0.28
- **Origem:** Mystical Wildlife (MIT)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** o retrato corta o corpo e as asas
- **Falta:** enquadramento do bestiário
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 10 cubos; caixa do modelo 11 × 6 × 17 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/cicaptera.png`, 32×32; ≈14 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.41, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:cinder_forest`, `aetheria:mata_fechada`, `aetheria:moonlit_forest`, `aetheria:prism_forest`, `aetheria:selva_esmeralda`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:dark_forest`, `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:end_barrens`, `minecraft:end_midlands`, `minecraft:flower_forest`, `minecraft:forest`, `minecraft:jungle`, `minecraft:mangrove_swamp`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:plains`, `minecraft:small_end_islands`, `minecraft:sparse_jungle`, `minecraft:sunflower_plains`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.cicaptera.ambient` (3 arquivos)
- hurt: `ecology.cicaptera.hurt` (3 arquivos)
- death: `ecology.cicaptera.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:honeycomb` (só morto por jogador)
- `aetheria:eco_cicaptera_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Inseto de asas brilhantes que voa nas árvores de dia. Inofensivo. Aceita trigo.
- en_us: An insect with glowing wings that flies among the trees by day. Harmless. Takes wheat.

