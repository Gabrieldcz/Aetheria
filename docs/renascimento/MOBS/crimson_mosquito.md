# Mosquito Carmesim / Crimson Mosquito (`crimson_mosquito`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `sting`; **movimento:** voo
- **Corpo:** 1.0 × 1.3 blocos, escala do modelo 1.39
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 17 ossos, 14 cubos; caixa do modelo 42 × 15 × 33 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/crimson_mosquito.png`, 128×128; ≈12 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: fly
- Golpes: jab, dive (preparo 7 ticks, alcance 1.23, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador noturno; Atividade contínua; meio: air
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.crimson_mosquito.ambient` (3 arquivos)
- hurt: `ecology.crimson_mosquito.hurt` (3 arquivos)
- death: `ecology.crimson_mosquito.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_crimson_mosquito_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Mosquito do tamanho de um gato que caça no Nether. A picada envenena: afaste-se e deixe o veneno passar.
- en_us: A mosquito the size of a cat that hunts in the Nether. Its sting poisons: back off and let the venom wear off.

