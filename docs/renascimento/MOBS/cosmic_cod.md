# Bacalhau Cósmico / Cosmic Cod (`cosmic_cod`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `glow`; **movimento:** voo
- **Corpo:** 0.55 × 0.4 blocos, escala do modelo 1.01
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-end.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 7 ossos, 7 cubos; caixa do modelo 5 × 6 × 21 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/cosmic_cod.png`, 32×32; ≈16 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.5, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna dos céus; Atividade contínua; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:chorus_fruit`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:small_end_islands`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.cosmic_cod.ambient` (3 arquivos)
- hurt: `ecology.cosmic_cod.hurt` (3 arquivos)
- death: `ecology.cosmic_cod.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_cosmic_cod_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Cardume que nada no ar do End, brilhando de leve. Inofensivo. Aceita frutas do coro.
- en_us: A school that swims through the End's air, faintly glowing. Harmless. Takes chorus fruit.

