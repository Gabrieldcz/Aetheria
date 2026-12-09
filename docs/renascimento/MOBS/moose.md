# Alce / Moose (`moose`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `ram`; **movimento:** chão
- **Corpo:** 1.2 × 2.0 blocos, escala do modelo 0.68
- **Vida** 34, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-taiga.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 13 cubos; caixa do modelo 42 × 47 × 56 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/moose.png`, 128×128; ≈24 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 14 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: attack, eat_grass
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 1.55, avanço 0.35, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 1, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `minecraft:frozen_peaks`, `minecraft:grove`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:taiga`

## Sons

- ambient: `ecology.moose.ambient` (3 arquivos)
- hurt: `ecology.moose.hurt` (2 arquivos)
- death: `ecology.moose.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_moose_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pasta sozinho na taiga. Se provocado, dá chifradas fortes. Aceita trigo.
- en_us: Grazes alone in the taiga. Provoked, it rams hard with its antlers. Takes wheat.

