# Petauro / Sugar Glider (`sugar_glider`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.35 × 0.3 blocos, escala do modelo 0.85
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 10 cubos; caixa do modelo 12 × 6 × 20 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/sugar_glider.png`, 64×64; ≈19 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: rest
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.43, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:mata_fechada`, `aetheria:selva_esmeralda`, `minecraft:cherry_grove`, `minecraft:forest`, `minecraft:jungle`, `minecraft:sparse_jungle`

## Sons

- ambient: `ecology.sugar_glider.ambient` (4 arquivos)
- hurt: `ecology.sugar_glider.hurt` (2 arquivos)
- death: `ecology.sugar_glider.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_sugar_glider_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pequeno planador das árvores. Inofensivo. Aceita sementes.
- en_us: A small glider of the trees. Harmless. Takes seeds.

