# Tubarão-martelo / Hammerhead Shark (`hammerhead_shark`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `bite`; **movimento:** nado
- **Corpo:** 1.35 × 0.85 blocos, escala do modelo 0.44
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-warm_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 15 ossos, 13 cubos; caixa do modelo 37 × 31 × 79 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/hammerhead_shark.png`, 128×128; ≈36 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 9 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram, bite (preparo 7 ticks, alcance 0.83, avanço 0.71, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador aquático; Ativo à noite; meio: water
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:deep_lukewarm_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.hammerhead_shark.ambient` (3 arquivos)
- hurt: `ecology.hammerhead_shark.hurt` (3 arquivos)
- death: `ecology.hammerhead_shark.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_hammerhead_shark_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça nos mares quentes à noite e nada mais rápido que você. Saia da água ou enfrente-o de frente.
- en_us: Hunts warm seas at night and swims faster than you. Get out of the water or face it head on.

