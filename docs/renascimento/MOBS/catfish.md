# Bagre / Catfish (`catfish`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** nado
- **Corpo:** 0.65 × 0.5 blocos, escala do modelo 0.48
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-river.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 13 cubos; caixa do modelo 26 × 17 × 57 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/catfish.png`, 128×128; ≈34 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 3 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.58, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna aquática; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:frozen_river`, `minecraft:river`

## Sons

- ambient: `ecology.catfish.ambient` (3 arquivos)
- hurt: `ecology.catfish.hurt` (3 arquivos)
- death: `ecology.catfish.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_catfish_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Peixe de bigodes do fundo dos rios. Inofensivo. Aceita algas.
- en_us: A whiskered fish of the riverbed. Harmless. Takes kelp.

