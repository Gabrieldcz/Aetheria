# Tardígrado do End / Endergrade (`endergrade`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.9 × 0.7 blocos, escala do modelo 0.90
- **Vida** 10, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** o retrato corta o corpo
- **Falta:** enquadramento do bestiário
- **Evidência:** docs/renascimento/f4/familia-end.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 11 cubos; caixa do modelo 10 × 12 × 32 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/endergrade.png`, 64×64; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 1 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 0.9, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:chorus_fruit`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:small_end_islands`, `minecraft:the_end`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.endergrade.ambient` (3 arquivos)
- hurt: `ecology.endergrade.hurt` (1 arquivo)
- death: `ecology.endergrade.death` (1 arquivo)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_endergrade_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Bicho lento que pasta nas ilhas do End. Inofensivo. Aceita frutas do coro.
- en_us: A slow creature that grazes on the End islands. Harmless. Takes chorus fruit.

