# Gambá-listrado / Skunk (`skunk`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `mist`; **movimento:** chão
- **Corpo:** 0.55 × 0.5 blocos, escala do modelo 0.57
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** a cauda enorme cobre o corpo no retrato
- **Falta:** pose da cauda
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 8 ossos, 9 cubos; caixa do modelo 14 × 14 × 25 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/skunk.png`, 64×64; ≈28 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 16 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.59, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Coletor oportunista; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:dark_forest`, `minecraft:plains`

## Sons

- ambient: `ecology.skunk.ambient` (3 arquivos)
- hurt: `ecology.skunk.hurt` (3 arquivos)
- death: `ecology.skunk.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_skunk_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Anda pela floresta de dia sem medo de nada. Só morde quem o provoca. Aceita sementes.
- en_us: Walks the forest by day, afraid of nothing. It only bites those who provoke it. Takes seeds.

