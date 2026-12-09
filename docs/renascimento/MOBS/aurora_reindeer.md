# Rena da Aurora / Aurora Reindeer (`aurora_reindeer`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `glow`; **movimento:** chão
- **Corpo:** 0.9 × 1.6 blocos, escala do modelo 0.37
- **Vida** 26, **dano** 4, **velocidade** 0.28
- **Origem:** FrenchKrab (CC-BY-4.0)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-snow.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 32 ossos, 24 cubos; caixa do modelo 18 × 70 × 51 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/aurora_reindeer.png`, 1024×1024; ≈43 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 0.83, avanço 0.65, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:moonlit_forest`, `aetheria:pico_das_tempestades`, `aetheria:prism_forest`, `minecraft:frozen_peaks`, `minecraft:frozen_river`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_shore`, `minecraft:taiga`

## Sons

- ambient: `ecology.aurora_reindeer.ambient` (3 arquivos)
- hurt: `ecology.aurora_reindeer.hurt` (3 arquivos)
- death: `ecology.aurora_reindeer.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:leather` (só morto por jogador)
- `aetheria:eco_aurora_reindeer_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Rena de chifres que brilham como a aurora. Inofensiva. Aceita trigo.
- en_us: A reindeer whose antlers glow like the aurora. Harmless. Takes wheat.

