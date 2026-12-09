# Tatú Rochoso / Rocky Roller (`rocky_roller`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `charge`; **movimento:** chão
- **Corpo:** 1.0 × 0.9 blocos, escala do modelo 0.48
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cave.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 19 cubos; caixa do modelo 30 × 30 × 38 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/rocky_roller.png`, 128×128; ≈17 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 5 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 0.83, avanço 0.76, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:cume_glacial`, `aetheria:desfiladeiro_rubro`, `aetheria:pico_das_tempestades`, `minecraft:badlands`, `minecraft:basalt_deltas`, `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:eroded_badlands`, `minecraft:frozen_peaks`, `minecraft:jagged_peaks`, `minecraft:lush_caves`, `minecraft:nether_wastes`, `minecraft:old_growth_pine_taiga`, `minecraft:snowy_slopes`, `minecraft:soul_sand_valley`, `minecraft:stony_peaks`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.rocky_roller.ambient` (4 arquivos)
- hurt: `ecology.rocky_roller.hurt` (2 arquivos)
- death: `ecology.rocky_roller.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_rocky_roller_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Enrola-se numa bola de pedra e investe contra quem o incomoda. Deixe-o em paz e ele segue cavando. Aceita trigo.
- en_us: Curls into a stone ball and charges whoever bothers it. Leave it be and it goes back to digging. Takes wheat.

