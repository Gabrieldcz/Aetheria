# Barata das Cavernas / Cockroach (`cockroach`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.3 × 0.25 blocos, escala do modelo 0.95
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cave.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 13 cubos; caixa do modelo 17 × 4 × 24 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/cockroach.png`, 64×64; ≈17 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 8 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 1.16, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Decompositor; Atividade contínua; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:crimson_forest`, `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:lush_caves`, `minecraft:mushroom_fields`

## Sons

- ambient: `ecology.cockroach.ambient` (3 arquivos)
- hurt: `ecology.cockroach.hurt` (3 arquivos)
- death: `ecology.cockroach.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_cockroach_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Vive de restos no chão das cavernas. Foge de tudo e não faz mal a ninguém. Aceita trigo.
- en_us: Lives on scraps on the cave floor. Flees from everything and harms no one. Takes wheat.

