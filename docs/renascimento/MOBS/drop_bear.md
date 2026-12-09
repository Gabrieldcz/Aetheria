# Coala das Sombras / Drop Bear (`drop_bear`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `leap`; **movimento:** chão
- **Corpo:** 0.8 × 0.85 blocos, escala do modelo 0.54
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 15 cubos; caixa do modelo 20 × 25 × 37 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/drop_bear.png`, 128×128; ≈29 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 16 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: bite, jumpup, swipe_l, swipe_r
- Poses de estado: nenhuma
- Golpes: clip:swipe_r@10, clip:swipe_l@10, clip:bite@7 (preparo 7 ticks, alcance 0.83, avanço 0.35, clipe `bite`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador de emboscada; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:bamboo_jungle`, `minecraft:dark_forest`

## Sons

- ambient: `ecology.drop_bear.ambient` (3 arquivos)
- hurt: `ecology.drop_bear.hurt` (3 arquivos)
- death: `ecology.drop_bear.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_drop_bear_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Coala sombrio que se esconde nas copas e salta sobre quem passa à noite. Saia do círculo no chão antes do bote.
- en_us: A shadowy koala that hides in the canopy and drops on passers-by at night. Leave the circle on the ground before it pounces.

