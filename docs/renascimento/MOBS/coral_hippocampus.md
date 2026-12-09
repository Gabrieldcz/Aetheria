# Hipocampo de Coral / Coral Hippocampus (`coral_hippocampus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `glow`; **movimento:** nado
- **Corpo:** 1 × 1.2 blocos, escala do modelo 0.56
- **Vida** 28, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 34 ossos, 34 cubos; caixa do modelo 24 × 34 × 91 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/coral_hippocampus.png`, 128×128; ≈28 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 21 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 10 ticks, alcance 0.83, avanço 0.39, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna aquática; Atividade contínua; meio: water
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.coral_hippocampus.ambient` (3 arquivos)
- hurt: `ecology.coral_hippocampus.hurt` (3 arquivos)
- death: `ecology.coral_hippocampus.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:prismarine_shard` (só morto por jogador)
- `aetheria:eco_coral_hippocampus_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Cavalo-marinho que brilha entre os corais. Inofensivo. Aceita algas.
- en_us: A seahorse that glows among the corals. Harmless. Takes kelp.

