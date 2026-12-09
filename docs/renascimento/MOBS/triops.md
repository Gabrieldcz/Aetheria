# Triops / Triops (`triops`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** nado
- **Corpo:** 0.3 × 0.15 blocos, escala do modelo 0.74
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-river.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 11 cubos; caixa do modelo 13 × 3 × 18 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/triops.png`, 64×64; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 5 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.63, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Habitante do fundo; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:dripstone_caves`, `minecraft:frozen_river`, `minecraft:river`

## Sons

- ambient: `ecology.triops.ambient` (3 arquivos)
- hurt: `ecology.triops.hurt` (2 arquivos)
- death: `ecology.triops.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_triops_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Crustáceo antigo do fundo das poças e rios. Inofensivo. Aceita algas.
- en_us: An ancient crustacean of pond and river beds. Harmless. Takes kelp.

