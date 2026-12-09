# Ave Solar / Sunbird (`sunbird`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `heal`; **movimento:** voo
- **Corpo:** 1.4 × 1.2 blocos, escala do modelo 0.71
- **Vida** 42, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 17 ossos, 18 cubos; caixa do modelo 180 × 27 × 128 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/sunbird.png`, 256×256; ≈23 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 5 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive (preparo 14 ticks, alcance 1.38, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião dos céus; Ativo de dia; meio: air
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `minecraft:beach`, `minecraft:frozen_peaks`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_peaks`, `minecraft:stony_shore`, `minecraft:the_void`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.sunbird.ambient` (2 arquivos)
- hurt: `ecology.sunbird.hurt` (2 arquivos)
- death: `ecology.sunbird.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_sunbird_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ave dourada que voa nas montanhas de dia. Quem estiver ferido perto dela vai se curando devagar. Inofensiva. Aceita trigo.
- en_us: A golden bird that flies over the mountains by day. Anyone hurt near it slowly heals. Harmless. Takes wheat.

