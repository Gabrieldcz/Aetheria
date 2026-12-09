# Peixe-bolha / Blobfish (`blobfish`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** nado
- **Corpo:** 0.5 × 0.45 blocos, escala do modelo 1.20
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-deep_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 7 ossos, 6 cubos; caixa do modelo 11 × 6 × 18 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/blobfish.png`, 32×32; ≈13 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.38, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna aquática; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`

## Sons

- ambient: `ecology.blobfish.ambient` (3 arquivos)
- hurt: `ecology.blobfish.hurt` (3 arquivos)
- death: `ecology.blobfish.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_blobfish_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Vive no fundo escuro do oceano, quase parado. Inofensivo. Aceita algas.
- en_us: Lives in the dark depths of the ocean, barely moving. Harmless. Takes kelp.

