# Espreitador Aveludado / Velvet Lurker (`velvet_lurker`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `mist`; **movimento:** chão
- **Corpo:** 1 × 1.1 blocos, escala do modelo 1.26
- **Vida** 24, **dano** 4, **velocidade** 0.28
- **Origem:** Mystical Wildlife (MIT)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-taiga.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 7 ossos, 7 cubos; caixa do modelo 13 × 14 × 32 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/velvet_lurker.png`, 64×48; ≈13 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 1.84, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `aetheria:moonlit_forest`, `minecraft:birch_forest`, `minecraft:dark_forest`, `minecraft:deep_dark`, `minecraft:forest`, `minecraft:meadow`, `minecraft:old_growth_birch_forest`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:plains`, `minecraft:stony_peaks`, `minecraft:taiga`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.velvet_lurker.ambient` (3 arquivos)
- hurt: `ecology.velvet_lurker.hurt` (3 arquivos)
- death: `ecology.velvet_lurker.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:rabbit_hide` (só morto por jogador)
- `aetheria:eco_velvet_lurker_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caçador de pelo macio das taigas. Se provocado, solta uma névoa que cega por alguns segundos: recue. Aceita salmão.
- en_us: A soft-furred hunter of the taiga. Provoked, it releases a mist that blinds for a few seconds: back off. Takes salmon.

