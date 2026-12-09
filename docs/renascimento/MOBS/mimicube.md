# Mímico Gelatinoso / Mimicube (`mimicube`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `arcane`; **movimento:** chão
- **Corpo:** 1.0 × 1.0 blocos, escala do modelo 1.14
- **Vida** 16, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** cubo de gelatina translúcido com o miolo e os olhos visíveis por dentro
- **Evidência:** docs/qa-attempts/f12/view-f4fix1-s10102026 (rodada f4fix1, depois das correções)

## Modelo e textura

- 6 ossos, 5 cubos; caixa do modelo 16 × 14 × 16 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/mimicube.png`, 128×64; ≈14 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 2 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: engulf, ram (preparo 7 ticks, alcance 0.83, avanço 0.66, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:small_end_islands`, `minecraft:the_end`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.mimicube.ambient` (3 arquivos)
- hurt: `ecology.mimicube.hurt` (2 arquivos)
- death: `ecology.mimicube.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_mimicube_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Parece um bloco de gelatina parado. Quando você chega perto, atira uma faísca arcana pela linha que risca: ande para o lado.
- en_us: Looks like a still block of jelly. When you come close it fires an arcane spark down the line it marks: move sideways.

