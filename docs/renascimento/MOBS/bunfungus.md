# Coelho dos Fungos / Bunfungus (`bunfungus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `quake`; **movimento:** chão
- **Corpo:** 1.4 × 2.0 blocos, escala do modelo 0.72
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mushroom.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 18 ossos, 15 cubos; caixa do modelo 42 × 44 × 32 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/bunfungus.png`, 256×256; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 2 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, time, walk
- Clipes: belly, eat, slam
- Poses de estado: rest
- Golpes: slam, slash_r (preparo 14 ticks, alcance 0.83, avanço 0.62, clipe `slam`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo de dia; meio: land
- Bando de 1 a 1, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:carrot`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:dark_forest`, `minecraft:deep_dark`, `minecraft:mushroom_fields`

## Sons

- ambient: `ecology.bunfungus.ambient` (5 arquivos)
- hurt: `ecology.bunfungus.hurt` (2 arquivos)
- death: `ecology.bunfungus.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_bunfungus_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Coelho gigante coberto de cogumelos. Calmo, mas se provocado pula e faz o chão tremer num círculo: saia da marca. Aceita cenouras.
- en_us: A giant rabbit covered in mushrooms. Calm, but provoked it jumps and shakes the ground in a circle: leave the mark. Takes carrots.

