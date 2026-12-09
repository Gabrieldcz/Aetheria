# Fungo Errante / Mungus (`mungus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `venom`; **movimento:** chão
- **Corpo:** 1.1 × 1.4 blocos, escala do modelo 0.80
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mushroom.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 8 ossos, 7 cubos; caixa do modelo 12 × 28 × 13 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/mungus.png`, 64×64; ≈20 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 9 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 0.83, avanço 0.98, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:dark_forest`, `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:lush_caves`, `minecraft:mushroom_fields`

## Sons

- ambient: `ecology.mungus.ambient` (3 arquivos)
- hurt: `ecology.mungus.hurt` (2 arquivos)
- death: `ecology.mungus.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_mungus_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Bicho de cogumelo que anda devagar pelos campos de fungos. Se provocado, espalha esporos venenosos num círculo. Aceita trigo.
- en_us: A mushroom creature that wanders the fungus fields. Provoked, it spreads poisonous spores in a circle. Takes wheat.

