# Tubarão-cobra / Frilled Shark (`frilled_shark`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `bite`; **movimento:** nado
- **Corpo:** 1.2 × 0.8 blocos, escala do modelo 0.93
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-deep_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 11 cubos; caixa do modelo 15 × 14 × 56 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/frilled_shark.png`, 128×128; ≈17 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: attack
- Poses de estado: nenhuma
- Golpes: bite, ram (preparo 7 ticks, alcance 1.13, avanço 0.35, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador aquático; Ativo à noite; meio: water
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`

## Sons

- ambient: `ecology.frilled_shark.ambient` (3 arquivos)
- hurt: `ecology.frilled_shark.hurt` (3 arquivos)
- death: `ecology.frilled_shark.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_frilled_shark_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Sobe do fundo à noite e caça o que estiver na água. Nada mais rápido que você: saia da água ou enfrente-o de frente.
- en_us: Rises from the depths at night and hunts anything in the water. It swims faster than you: get out of the water or face it head on.

