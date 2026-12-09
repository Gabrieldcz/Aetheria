# Gelada / Gelada Monkey (`gelada_monkey`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `guard`; **movimento:** chão
- **Corpo:** 0.75 × 0.9 blocos, escala do modelo 0.59
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 13 cubos; caixa do modelo 16 × 25 × 41 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/gelada_monkey.png`, 128×128; ≈27 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 13 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: chest, groom, swipe_l, swipe_r
- Poses de estado: rest
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.51, clipe `swipe_l`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:savanna_plateau`, `minecraft:stony_peaks`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.gelada_monkey.ambient` (3 arquivos)
- hurt: `ecology.gelada_monkey.hurt` (3 arquivos)
- death: `ecology.gelada_monkey.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_gelada_monkey_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Macaco das encostas que vive em bando. Só morde quem mexe com ele. Aceita sementes.
- en_us: A monkey of the slopes that lives in troops. It only bites those who bother it. Takes seeds.

