# Lagosta / Lobster (`lobster`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** nado
- **Corpo:** 0.6 × 0.4 blocos, escala do modelo 1.53
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 11 cubos; caixa do modelo 11 × 4 × 21 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/lobster.png`, 64×64; ≈10 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 9 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 1.23, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Habitante do fundo; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:beach`, `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.lobster.ambient` (3 arquivos)
- hurt: `ecology.lobster.hurt` (2 arquivos)
- death: `ecology.lobster.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_lobster_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Anda pelo fundo do mar atrás de restos. Inofensiva. Aceita algas.
- en_us: Walks the sea floor after scraps. Harmless. Takes kelp.

