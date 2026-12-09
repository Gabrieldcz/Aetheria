# Serpente das Marés / Tide Serpent (`tide_serpent`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `tide`; **movimento:** nado
- **Corpo:** 1.6 × 1.5 blocos, escala do modelo 1.79
- **Vida** 70, **dano** 4, **velocidade** 0.25
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** os segmentos do corpo aparecem soltos, com vãos entre eles
- **Falta:** os pivôs do clipe do Leviatã servem no eixo z (4/7) mas não no y; tirar os pivôs separou as barbatanas do corpo (f4fix1), então voltou como estava
- **Evidência:** docs/renascimento/f4/familia-ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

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

