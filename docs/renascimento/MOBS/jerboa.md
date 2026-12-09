# Jerboa / Jerboa (`jerboa`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.3 × 0.35 blocos, escala do modelo 0.43
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 8 cubos; caixa do modelo 10 × 13 × 21 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/jerboa.png`, 64×64; ≈37 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 3 próprios, 5 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: rest
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.77, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.jerboa.ambient` (3 arquivos)
- hurt: `ecology.jerboa.hurt` (2 arquivos)
- death: `ecology.jerboa.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_jerboa_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pula pelas dunas de dia procurando sementes. Inofensivo. Aceita sementes.
- en_us: Hops across the dunes by day looking for seeds. Harmless. Takes seeds.

