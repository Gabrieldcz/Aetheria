# Fera da Geada / Frost Beast (`frost_beast`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `frost`; **movimento:** chão
- **Corpo:** 1.1 × 1.5 blocos, escala do modelo 1.01
- **Vida** 38, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-snow.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 28 ossos, 28 cubos; caixa do modelo 11 × 24 × 54 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/frost_beast.png`, 256×128; ≈32 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 16 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, paw_r, paw_l (preparo 10 ticks, alcance 1.71, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:frozen_river`, `minecraft:grove`, `minecraft:ice_spikes`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:snowy_plains`, `minecraft:snowy_taiga`, `minecraft:taiga`

## Sons

- ambient: `ecology.frost_beast.ambient` (3 arquivos)
- hurt: `ecology.frost_beast.hurt` (3 arquivos)
- death: `ecology.frost_beast.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_frost_beast_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Fera branca que caça na neve à noite. Atira estilhaços de gelo pela linha que risca e deixa lento quem acerta: ande para o lado.
- en_us: A white beast that hunts the snow at night. It fires ice shards down the line it marks and slows whoever it hits: move sideways.

