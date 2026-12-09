# Formiga-cortadeira / Leafcutter Ant (`leafcutter_ant`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.25 × 0.2 blocos, escala do modelo 0.17
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 15 ossos, 13 cubos; caixa do modelo 13 × 19 × 28 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/leafcutter_ant.png`, 32×32; ≈47 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 14 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: bite
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.64, clipe `bite`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Decompositor; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:cherry_grove`, `minecraft:flower_forest`, `minecraft:jungle`, `minecraft:lush_caves`, `minecraft:mushroom_fields`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:sparse_jungle`

## Sons

- ambient: `ecology.leafcutter_ant.ambient` (3 arquivos)
- hurt: `ecology.leafcutter_ant.hurt` (2 arquivos)
- death: `ecology.leafcutter_ant.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_leafcutter_ant_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Carrega pedaços de folha em fila pela selva. Inofensiva. Aceita trigo.
- en_us: Carries pieces of leaf in a line through the jungle. Harmless. Takes wheat.

