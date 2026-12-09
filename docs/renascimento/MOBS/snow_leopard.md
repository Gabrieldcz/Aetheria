# Leopardo-das-neves / Snow Leopard (`snow_leopard`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `leap`; **movimento:** chão
- **Corpo:** 0.9 × 1.0 blocos, escala do modelo 0.89
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-snow.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 14 cubos; caixa do modelo 10 × 18 × 48 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/snow_leopard.png`, 64×64; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 10 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: attack_l, attack_r
- Poses de estado: rest
- Golpes: clip:attack_r@8, clip:attack_l@8, bite (preparo 10 ticks, alcance 0.83, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cume_glacial`, `aetheria:pico_das_tempestades`, `minecraft:frozen_peaks`, `minecraft:frozen_river`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:jagged_peaks`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:snowy_slopes`, `minecraft:snowy_taiga`, `minecraft:stony_shore`

## Sons

- ambient: `ecology.snow_leopard.ambient` (3 arquivos)
- hurt: `ecology.snow_leopard.hurt` (3 arquivos)
- death: `ecology.snow_leopard.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_snow_leopard_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caçador silencioso das encostas geladas. Salta sobre a presa à noite: saia do círculo antes do bote.
- en_us: A silent hunter of the frozen slopes. It pounces on its prey at night: leave the circle before it springs.

