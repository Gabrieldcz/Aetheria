# Broto Andarilho / Walking Sapling (`walking_sapling`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `roots`; **movimento:** chão
- **Corpo:** 0.8 × 1.3 blocos, escala do modelo 0.23
- **Vida** 24, **dano** 4, **velocidade** 0.28
- **Origem:** FrenchKrab (CC-BY-4.0)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 34 ossos, 23 cubos; caixa do modelo 78 × 92 × 80 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/walking_sapling.png`, 1024×1024; ≈71 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 11 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l (preparo 7 ticks, alcance 0.83, avanço 0.59, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:mata_fechada`, `aetheria:moonlit_forest`, `aetheria:prism_forest`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:end_highlands`, `minecraft:flower_forest`, `minecraft:forest`, `minecraft:lush_caves`, `minecraft:meadow`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:plains`, `minecraft:sunflower_plains`

## Sons

- ambient: `ecology.walking_sapling.ambient` (3 arquivos)
- hurt: `ecology.walking_sapling.hurt` (3 arquivos)
- death: `ecology.walking_sapling.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:oak_sapling` (só morto por jogador)
- `aetheria:eco_walking_sapling_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Muda de árvore que anda pela floresta de dia. Se atacada, raízes prendem quem está no círculo e deixam lento. Aceita sementes.
- en_us: A tree sapling that walks the forest by day. Attacked, roots grip anyone in the circle and slow them. Takes seeds.

