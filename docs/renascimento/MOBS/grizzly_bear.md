# Urso-pardo / Grizzly Bear (`grizzly_bear`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `claw`; **movimento:** chão
- **Corpo:** 1.3 × 1.55 blocos, escala do modelo 0.92
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-taiga.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 11 cubos; caixa do modelo 16 × 27 × 41 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/grizzly_bear.png`, 128×128; ≈17 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 9 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: maul, sniff, swipe_l, swipe_r
- Poses de estado: nenhuma
- Golpes: paw_r, paw_l, bite (preparo 10 ticks, alcance 1.29, avanço 0.35, clipe `maul`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `minecraft:dark_forest`, `minecraft:forest`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:old_growth_birch_forest`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:snowy_plains`, `minecraft:snowy_taiga`, `minecraft:taiga`, `minecraft:windswept_forest`

## Sons

- ambient: `ecology.grizzly_bear.ambient` (4 arquivos)
- hurt: `ecology.grizzly_bear.hurt` (3 arquivos)
- death: `ecology.grizzly_bear.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_grizzly_bear_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Anda pela taiga de dia atrás de peixe. Se provocado, golpeia com as duas patas e morde. Aceita salmão.
- en_us: Roams the taiga by day after fish. Provoked, it strikes with both paws and bites. Takes salmon.

