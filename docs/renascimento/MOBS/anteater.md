# Tamanduá / Anteater (`anteater`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.85 × 1.1 blocos, escala do modelo 0.93
- **Vida** 10, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 15 ossos, 16 cubos; caixa do modelo 8 × 19 × 68 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/anteater.png`, 64×64; ≈17 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 7 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 1.96, avanço 0.1, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Insetívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:slime_ball`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:dunas_de_ossos`, `minecraft:bamboo_jungle`, `minecraft:desert`, `minecraft:savanna`, `minecraft:sparse_jungle`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.anteater.ambient` (3 arquivos)
- hurt: `ecology.anteater.hurt` (2 arquivos)
- death: `ecology.anteater.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_anteater_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Procura formigueiros pela savana de dia. Inofensivo. Aceita bolas de slime.
- en_us: Searches the savanna for anthills by day. Harmless. Takes slime balls.

