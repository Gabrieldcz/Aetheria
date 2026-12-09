# Serpente das Marés / Tide Serpent (`tide_serpent`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `tide`; **movimento:** nado
- **Corpo:** 1.6 × 1.5 blocos, escala do modelo 1.79
- **Vida** 70, **dano** 4, **velocidade** 0.25
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** corpo inteiro e contínuo com a crista; os buracos eram faces lendo texels vazios (uvSize resolveu)
- **Evidência:** docs/qa-attempts/f12/view-f4uv1-s10102026 (rodada f4uv1, depois do uvSize)

## Modelo e textura

- 36 ossos, 36 cubos; caixa do modelo 15 × 13 × 56 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tide_serpent.png`, 512×256; ≈18 texels por bloco (vanilla: 16)

## Animações

- Movimento escrito no código (ondular da serpente (FantasyRenderers)), não em ciclos do JSON
- Golpes: bite, dive (preparo 14 ticks, alcance 2.6, avanço 0.1, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador aquático; Atividade contínua; meio: water
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:beach`, `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:river`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.tide_serpent.ambient` (3 arquivos)
- hurt: `ecology.tide_serpent.hurt` (3 arquivos)
- death: `ecology.tide_serpent.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:prismarine_shard` (só morto por jogador)
- `aetheria:eco_tide_serpent_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Serpente do mar aberto que caça a qualquer hora. A onda que levanta empurra quem está no círculo: nade para longe da marca.
- en_us: A serpent of the open sea that hunts at any hour. The wave it raises pushes anyone in the circle: swim away from the mark.

