# Cágado / Terrapin (`terrapin`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.55 × 0.35 blocos, escala do modelo 1.12
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-river.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 13 ossos, 12 cubos; caixa do modelo 12 × 5 × 16 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/terrapin.png`, 64×64; ≈14 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 14 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: swim
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.38, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna anfíbia; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: sim; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `minecraft:mangrove_swamp`, `minecraft:river`, `minecraft:swamp`

## Sons

- ambient: `ecology.terrapin.ambient` (3 arquivos)
- hurt: `ecology.terrapin.hurt` (3 arquivos)
- death: `ecology.terrapin.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_terrapin_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Cágado que toma sol na margem e mergulha quando assustado. Inofensivo. Aceita trigo.
- en_us: A turtle that basks on the bank and dives when startled. Harmless. Takes wheat.

