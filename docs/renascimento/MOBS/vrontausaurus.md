# Vrontossauro / Vrontausaurus (`vrontausaurus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `herd`; **movimento:** chão
- **Corpo:** 1.4 × 1.8 blocos, escala do modelo 1.15
- **Vida** 40, **dano** 4, **velocidade** 0.28
- **Origem:** Mystical Wildlife (MIT)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** corpo baixo e largo com dentes à mostra; não parece um herbívoro de pescoço longo
- **Falta:** silhueta: pescoço e cabeça erguidos
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 11 cubos; caixa do modelo 50 × 25 × 44 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/vrontausaurus.png`, 128×64; ≈7 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 14 ticks, alcance 1.33, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.vrontausaurus.ambient` (3 arquivos)
- hurt: `ecology.vrontausaurus.hurt` (3 arquivos)
- death: `ecology.vrontausaurus.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:beef` (só morto por jogador)
- `aetheria:eco_vrontausaurus_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Gigante verde e pesado que pasta em grupo nas savanas. Apesar dos dentes, é inofensivo. Aceita sementes.
- en_us: A heavy green giant that grazes in groups on the savanna. Despite its teeth, it is harmless. Takes seeds.

