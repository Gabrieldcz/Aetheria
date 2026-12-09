# Vórtice das Dunas / Guster (`guster`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `gust`; **movimento:** voo
- **Corpo:** 1.0 × 2.2 blocos, escala do modelo 1.10
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 7 cubos; caixa do modelo 30 × 32 × 30 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/guster.png`, 128×128; ≈15 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 1 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: whirl, ram (preparo 7 ticks, alcance 0.98, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Ativo à noite; meio: air
- Bando de 1 a 1, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:dunas_de_ossos`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:stony_peaks`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`

## Sons

- ambient: `ecology.guster.ambient` (4 arquivos)
- hurt: `ecology.guster.hurt` (2 arquivos)
- death: `ecology.guster.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_guster_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Redemoinho vivo que corre as dunas à noite. A rajada empurra e levanta quem está no círculo: fique longe de beiradas.
- en_us: A living whirlwind that roams the dunes at night. Its gust pushes and lifts anyone in the circle: stay away from edges.

