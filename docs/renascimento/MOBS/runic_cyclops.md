# Ciclope Rúnico / Runic Cyclops (`runic_cyclops`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `quake`; **movimento:** chão
- **Corpo:** 2.2 × 4.1 blocos, escala do modelo 1.06
- **Vida** 180, **dano** 8, **velocidade** 0.25
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 26 ossos, 26 cubos; caixa do modelo 30 × 62 × 12 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/runic_cyclops.png`, 128×128; ≈15 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slam, slash_r, slash_l (preparo 16 ticks, alcance 0.83, avanço 0.25, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo à noite; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `aetheria:prism_forest`, `minecraft:basalt_deltas`, `minecraft:frozen_peaks`, `minecraft:jagged_peaks`, `minecraft:meadow`, `minecraft:snowy_slopes`, `minecraft:stony_peaks`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.runic_cyclops.ambient` (3 arquivos)
- hurt: `ecology.runic_cyclops.hurt` (3 arquivos)
- death: `ecology.runic_cyclops.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:aetherite_ingot` (só morto por jogador)
- `aetheria:eco_runic_cyclops_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Gigante de um olho que guarda as montanhas à noite. É elite: a pancada no chão faz tremer um círculo largo e joga longe. Saia da marca e ataque quando ele se levantar.
- en_us: A one-eyed giant that guards the mountains at night. An elite: its slam shakes a wide circle and throws you back. Leave the mark and strike as it rises.

