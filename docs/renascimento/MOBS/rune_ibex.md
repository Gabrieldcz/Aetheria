# Íbex das Runas / Rune Ibex (`rune_ibex`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `charge`; **movimento:** chão
- **Corpo:** 0.8 × 1.3 blocos, escala do modelo 0.41
- **Vida** 28, **dano** 4, **velocidade** 0.28
- **Origem:** FrenchKrab (CC-BY-4.0)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 33 ossos, 20 cubos; caixa do modelo 23 × 50 × 47 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/rune_ibex.png`, 1024×1024; ≈39 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.48, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:cume_glacial`, `aetheria:desfiladeiro_rubro`, `aetheria:pico_das_tempestades`, `minecraft:badlands`, `minecraft:eroded_badlands`, `minecraft:frozen_peaks`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:meadow`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_peaks`, `minecraft:stony_shore`, `minecraft:taiga`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.rune_ibex.ambient` (3 arquivos)
- hurt: `ecology.rune_ibex.hurt` (3 arquivos)
- death: `ecology.rune_ibex.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:leather` (só morto por jogador)
- `aetheria:eco_rune_ibex_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Cabra das rochas com runas nos chifres. Se provocada, dá um salto em investida: saia do círculo. Aceita trigo.
- en_us: A rock goat with runes on its horns. Provoked, it charges in a leap: leave the circle. Takes wheat.

