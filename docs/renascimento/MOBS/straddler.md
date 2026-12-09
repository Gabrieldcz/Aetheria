# Arqueiro Basáltico / Straddler (`straddler`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `fire`; **movimento:** chão
- **Corpo:** 1.3 × 1.9 blocos, escala do modelo 0.69
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 8 cubos; caixa do modelo 28 × 44 × 26 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/straddler.png`, 128×128; ≈23 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 12 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: launch
- Poses de estado: nenhuma
- Golpes: ram, engulf (preparo 10 ticks, alcance 0.83, avanço 0.7, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: land
- Bando de 1 a 1, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `aetheria:cinder_forest`, `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.straddler.ambient` (3 arquivos)
- hurt: `ecology.straddler.hurt` (2 arquivos)
- death: `ecology.straddler.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_straddler_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Anda sobre pernas de pedra nos mares de lava. Atira bolas de fogo pela linha que risca: saia da faixa para o lado.
- en_us: Walks on stone legs across the lava seas. It fires fireballs down the line it marks: step out of the lane sideways.

