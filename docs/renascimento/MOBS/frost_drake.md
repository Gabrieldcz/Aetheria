# Draco Boreal / Frost Drake (`frost_drake`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `frost`; **movimento:** chão
- **Corpo:** 2 × 2.7 blocos, escala do modelo 2.53
- **Vida** 200, **dano** 8, **velocidade** 0.25
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-snow.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 110 ossos, 110 cubos; caixa do modelo 50 × 17 × 46 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/frost_drake.png`, 512×256; ≈13 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 30 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, paw_l, paw_r (preparo 16 ticks, alcance 2.2, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo à noite; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:moonlit_forest`, `aetheria:pico_das_tempestades`, `minecraft:deep_frozen_ocean`, `minecraft:frozen_ocean`, `minecraft:frozen_peaks`, `minecraft:frozen_river`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_shore`, `minecraft:taiga`

## Sons

- ambient: `ecology.frost_drake.ambient` (3 arquivos)
- hurt: `ecology.frost_drake.hurt` (3 arquivos)
- death: `ecology.frost_drake.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:aetherite_ingot` (só morto por jogador)
- `aetheria:eco_frost_drake_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Dorme nos picos gelados e acorda à noite. É elite: atira três estilhaços de gelo em leque, que deixam lento. Fique fora das três linhas.
- en_us: Sleeps on the frozen peaks and wakes at night. An elite: it fires three ice shards in a fan that slow you. Stay out of all three lines.

