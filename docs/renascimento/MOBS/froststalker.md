# Caçador da Geada / Froststalker (`froststalker`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `frost`; **movimento:** chão
- **Corpo:** 0.9 × 1.4 blocos, escala do modelo 0.90
- **Vida** 16, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-snow.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 20 cubos; caixa do modelo 8 × 25 × 46 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/froststalker.png`, 128×128; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: bite, shove, slash_l, slash_r, speak
- Poses de estado: nenhuma
- Golpes: clip:slash_r@7, clip:slash_l@7, clip:bite@8 (preparo 7 ticks, alcance 0.98, avanço 0.35, clipe `bite`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador noturno; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `minecraft:frozen_peaks`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`

## Sons

- ambient: `ecology.froststalker.ambient` (5 arquivos)
- hurt: `ecology.froststalker.hurt` (2 arquivos)
- death: `ecology.froststalker.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_froststalker_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça na neve à noite. Atira estilhaços de gelo que deixam lento e depois chega rasgando: saia da linha e não pare.
- en_us: Hunts the snow at night. It fires ice shards that slow you, then closes in clawing: leave the line and keep moving.

