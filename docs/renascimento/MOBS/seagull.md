# Gaivota / Seagull (`seagull`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** voo
- **Corpo:** 0.45 × 0.45 blocos, escala do modelo 0.55
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-beach.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 13 ossos, 10 cubos; caixa do modelo 6 × 13 × 19 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/seagull.png`, 64×64; ≈29 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 9 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, idle, walk
- Clipes: nenhum
- Poses de estado: fly, rest
- Golpes: dive, jab (preparo 7 ticks, alcance 0.83, avanço 0.61, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Coletor oportunista; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:beach`, `minecraft:cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`, `minecraft:frozen_river`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:river`, `minecraft:snowy_beach`, `minecraft:stony_shore`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.seagull.ambient` (5 arquivos)
- hurt: `ecology.seagull.hurt` (2 arquivos)
- death: `ecology.seagull.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_seagull_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Plana sobre a praia atrás de restos e mergulha bicando o que encontra. Inofensiva; segue quem carrega sementes.
- en_us: Glides over the beach after scraps and dives to peck at what it finds. Harmless; follows anyone holding seeds.

