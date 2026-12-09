# Hipogrifo das Nuvens / Cloud Hippogryph (`cloud_hippogryph`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `gust`; **movimento:** voo
- **Corpo:** 1.4 × 1.9 blocos, escala do modelo 0.82
- **Vida** 52, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 62 ossos, 61 cubos; caixa do modelo 34 × 37 × 54 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/cloud_hippogryph.png`, 256×128; ≈19 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 28 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: jab, paw_r (preparo 14 ticks, alcance 0.99, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador de pequenos animais; Ativo de dia; meio: air
- Bando de 1 a 1, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `aetheria:prism_forest`, `minecraft:birch_forest`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:frozen_ocean`, `minecraft:frozen_peaks`, `minecraft:frozen_river`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:meadow`, `minecraft:old_growth_birch_forest`, `minecraft:small_end_islands`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_peaks`, `minecraft:stony_shore`, `minecraft:the_end`, `minecraft:the_void`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.cloud_hippogryph.ambient` (3 arquivos)
- hurt: `ecology.cloud_hippogryph.hurt` (3 arquivos)
- death: `ecology.cloud_hippogryph.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:glow_berries` (só morto por jogador)
- `aetheria:eco_cloud_hippogryph_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Meio águia, meio cavalo, voa sobre os picos de dia. Se provocado, a rajada das asas empurra quem está no círculo: cuidado com a beira do penhasco. Aceita salmão.
- en_us: Half eagle, half horse, it flies over the peaks by day. Provoked, the gust of its wings pushes anyone in the circle: mind the cliff edge. Takes salmon.

