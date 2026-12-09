# Beija-flor / Hummingbird (`hummingbird`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** voo
- **Corpo:** 0.25 × 0.25 blocos, escala do modelo 0.48
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 8 cubos; caixa do modelo 5 × 8 × 12 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/hummingbird.png`, 32×32; ≈33 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: fly
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.66, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Polinizador; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:sugar`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:prism_forest`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:flower_forest`, `minecraft:jungle`, `minecraft:meadow`, `minecraft:sparse_jungle`, `minecraft:sunflower_plains`

## Sons

- ambient: `ecology.hummingbird.ambient` (3 arquivos)
- hurt: `ecology.hummingbird.hurt` (2 arquivos)
- death: `ecology.hummingbird.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_hummingbird_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pássaro minúsculo que poliniza as flores da selva. Inofensivo. Aceita açúcar.
- en_us: A tiny bird that pollinates the jungle flowers. Harmless. Takes sugar.

