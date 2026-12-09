# Espectro da Lanterna / Lantern Wraith (`lantern_wraith`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `arcane`; **movimento:** voo
- **Corpo:** 0.7 × 1.8 blocos, escala do modelo 0.88
- **Vida** 34, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cave.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 14 cubos; caixa do modelo 15 × 33 × 15 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/lantern_wraith.png`, 128×64; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l (preparo 10 ticks, alcance 0.83, avanço 0.52, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Atividade contínua; meio: air
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:moonlit_forest`, `minecraft:beach`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:dark_forest`, `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:end_barrens`, `minecraft:flower_forest`, `minecraft:frozen_river`, `minecraft:lush_caves`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:small_end_islands`, `minecraft:snowy_beach`, `minecraft:soul_sand_valley`, `minecraft:stony_shore`, `minecraft:sunflower_plains`, `minecraft:the_void`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.lantern_wraith.ambient` (3 arquivos)
- hurt: `ecology.lantern_wraith.hurt` (3 arquivos)
- death: `ecology.lantern_wraith.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:feather` (só morto por jogador)
- `aetheria:eco_lantern_wraith_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Flutua no escuro com uma luz fria. Atira faíscas arcanas pela linha que risca: ande para o lado, não para trás.
- en_us: Drifts through the dark with a cold light. It fires arcane sparks down the line it marks: move sideways, not backwards.

