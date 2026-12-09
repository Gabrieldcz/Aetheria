# Corvo / Crow (`crow`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** voo
- **Corpo:** 0.4 × 0.45 blocos, escala do modelo 0.81
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 8 cubos; caixa do modelo 4 × 9 × 12 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/crow.png`, 32×32; ≈20 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 7 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: fly, rest
- Golpes: dive, jab (preparo 7 ticks, alcance 0.83, avanço 0.56, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Coletor oportunista; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `aetheria:moonlit_forest`, `minecraft:dark_forest`, `minecraft:forest`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:plains`, `minecraft:river`, `minecraft:taiga`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.crow.ambient` (4 arquivos)
- hurt: `ecology.crow.hurt` (2 arquivos)
- death: `ecology.crow.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_crow_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Anda em bandos pequenos atrás de restos. Inofensivo. Aceita sementes.
- en_us: Travels in small flocks after scraps. Harmless. Takes seeds.

