# Águia-de-cabeça-branca / Bald Eagle (`bald_eagle`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `peck`; **movimento:** voo
- **Corpo:** 0.8 × 0.9 blocos, escala do modelo 0.73
- **Vida** 22, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 20 ossos, 18 cubos; caixa do modelo 8 × 20 × 25 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/bald_eagle.png`, 64×32; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 13 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, idle, walk
- Clipes: nenhum
- Poses de estado: fly, rest
- Golpes: dive, jab (preparo 7 ticks, alcance 0.83, avanço 0.82, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador de pequenos animais; Ativo de dia; meio: air
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `minecraft:beach`, `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:frozen_ocean`, `minecraft:frozen_peaks`, `minecraft:frozen_river`, `minecraft:jagged_peaks`, `minecraft:snowy_beach`, `minecraft:snowy_slopes`, `minecraft:stony_peaks`, `minecraft:stony_shore`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.bald_eagle.ambient` (3 arquivos)
- hurt: `ecology.bald_eagle.hurt` (2 arquivos)
- death: `ecology.bald_eagle.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_bald_eagle_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça do alto dos picos de dia. Se provocada, mergulha e bica com força. Aceita salmão.
- en_us: Hunts from the high peaks by day. Provoked, it dives and pecks hard. Takes salmon.

