# Rastejante das Raízes / Root Scuttler (`root_scuttler`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `venom`; **movimento:** chão
- **Corpo:** 1.3 × 1.1 blocos, escala do modelo 0.42
- **Vida** 30, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 33 ossos, 33 cubos; caixa do modelo 54 × 41 × 40 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/root_scuttler.png`, 128×128; ≈38 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 18 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, sting (preparo 10 ticks, alcance 0.83, avanço 0.93, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador noturno; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `aetheria:mata_fechada`, `aetheria:prism_forest`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:flower_forest`, `minecraft:forest`, `minecraft:lush_caves`, `minecraft:mangrove_swamp`, `minecraft:meadow`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:plains`, `minecraft:sunflower_plains`, `minecraft:swamp`

## Sons

- ambient: `ecology.root_scuttler.ambient` (3 arquivos)
- hurt: `ecology.root_scuttler.hurt` (3 arquivos)
- death: `ecology.root_scuttler.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_root_scuttler_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Aranha de raízes que caça nos pântanos à noite. Espalha veneno num círculo: saia da marca.
- en_us: A root spider that hunts the swamps at night. It spreads venom in a circle: leave the mark.

