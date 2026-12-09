# Tartaruga-mordedora / Alligator Snapping Turtle (`alligator_snapping_turtle`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `bite`; **movimento:** chão
- **Corpo:** 1.1 × 0.65 blocos, escala do modelo 1.14
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 13 cubos; caixa do modelo 29 × 9 × 33 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/alligator_snapping_turtle.png`, 128×128; ≈14 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 10 ticks, alcance 1.04, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna anfíbia; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: sim; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `minecraft:mangrove_swamp`, `minecraft:river`, `minecraft:swamp`

## Sons

- ambient: `ecology.alligator_snapping_turtle.ambient` (3 arquivos)
- hurt: `ecology.alligator_snapping_turtle.hurt` (2 arquivos)
- death: `ecology.alligator_snapping_turtle.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_alligator_snapping_turtle_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Tartaruga que espera parada de boca aberta. Só morde quem a provoca, mas morde forte. Aceita trigo.
- en_us: A turtle that waits still with its mouth open. It only bites those who provoke it, but it bites hard. Takes wheat.

