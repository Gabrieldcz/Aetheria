# Urso das Profundezas / Sea Bear (`sea_bear`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `tide`; **movimento:** nado
- **Corpo:** 1.5 × 1.65 blocos, escala do modelo 0.52
- **Vida** 180, **dano** 6, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-deep_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 15 cubos; caixa do modelo 16 × 51 × 71 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/sea_bear.png`, 128×128; ≈31 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 10 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: attack, point
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l, bite (preparo 14 ticks, alcance 0.83, avanço 0.41, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: water
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`, `minecraft:ocean`

## Sons

- ambient: `ecology.sea_bear.ambient` (3 arquivos)
- hurt: `ecology.sea_bear.hurt` (3 arquivos)
- death: `ecology.sea_bear.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_sea_bear_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Guarda as fossas do oceano. É elite: rasga com as garras e levanta ondas que empurram. Lute de longe e fuja da marca.
- en_us: Guards the ocean trenches. An elite: it rakes with its claws and raises waves that push. Fight from range and flee the mark.

