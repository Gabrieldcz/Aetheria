# Espectro Celeste / Spectre (`spectre`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `glow`; **movimento:** voo
- **Corpo:** 1.1 × 0.8 blocos, escala do modelo 1.16
- **Vida** 10, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-end.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 8 ossos, 5 cubos; caixa do modelo 71 × 11 × 72 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/spectre.png`, 256×256; ≈14 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 2 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, idle, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive (preparo 7 ticks, alcance 1.13, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna dos céus; Atividade contínua; meio: air
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:chorus_fruit`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:moonlit_forest`, `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:ice_spikes`, `minecraft:small_end_islands`, `minecraft:soul_sand_valley`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.spectre.ambient` (5 arquivos)
- hurt: `ecology.spectre.hurt` (3 arquivos)
- death: `ecology.spectre.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_spectre_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Grande sombra celeste que plana devagar sobre o End. Inofensiva. Aceita frutas do coro.
- en_us: A great sky shadow that glides slowly over the End. Harmless. Takes chorus fruit.

