# Ornitorrinco / Platypus (`platypus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.6 × 0.4 blocos, escala do modelo 0.84
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-river.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 10 cubos; caixa do modelo 13 × 8 × 27 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/platypus.png`, 64×64; ≈19 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 14 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: swim
- Golpes: bite (preparo 7 ticks, alcance 0.89, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna anfíbia; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: sim; imune a fogo: não

## Onde nasce

- `minecraft:river`

## Sons

- ambient: `ecology.platypus.ambient` (3 arquivos)
- hurt: `ecology.platypus.hurt` (2 arquivos)
- death: `ecology.platypus.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_platypus_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Nada e cava na beira dos rios de dia. Inofensivo. Aceita trigo.
- en_us: Swims and digs along riverbanks by day. Harmless. Takes wheat.

