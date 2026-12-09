# Peixe-voador / Flying Fish (`flying_fish`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `gust`; **movimento:** nado
- **Corpo:** 0.6 × 0.4 blocos, escala do modelo 0.68
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-warm_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 8 ossos, 9 cubos; caixa do modelo 8 × 9 × 23 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/flying_fish.png`, 64×64; ≈23 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 2 próprios, 4 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, time, walk
- Clipes: nenhum
- Poses de estado: fly
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.73, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna aquática; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.flying_fish.ambient` (3 arquivos)
- hurt: `ecology.flying_fish.hurt` (3 arquivos)
- death: `ecology.flying_fish.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_flying_fish_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Salta da água e plana sobre as ondas dos mares quentes. Inofensivo. Aceita algas.
- en_us: Leaps out of the water and glides over the waves of warm seas. Harmless. Takes kelp.

