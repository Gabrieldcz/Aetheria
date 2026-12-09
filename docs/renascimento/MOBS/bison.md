# Bisão / Bison (`bison`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `ram`; **movimento:** chão
- **Corpo:** 1.4 × 1.6 blocos, escala do modelo 0.64
- **Vida** 34, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-plains.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 16 cubos; caixa do modelo 20 × 40 × 56 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/bison.png`, 128×128; ≈25 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 14 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: attack, eat, prepare_charge
- Poses de estado: nenhuma
- Golpes: ram (preparo 14 ticks, alcance 1.09, avanço 0.35, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `minecraft:frozen_peaks`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:meadow`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:plains`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_peaks`, `minecraft:taiga`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.bison.ambient` (3 arquivos)
- hurt: `ecology.bison.hurt` (2 arquivos)
- death: `ecology.bison.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_bison_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pasta nas planícies de dia. Se provocado, dá cabeçadas fortes. Aceita trigo.
- en_us: Grazes on the plains by day. Provoked, it rams hard with its head. Takes wheat.

