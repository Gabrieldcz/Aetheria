# Caranguejo de Cristal / River Crab (`river_crab`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `guard`; **movimento:** chão
- **Corpo:** 0.8 × 0.5 blocos, escala do modelo 0.44
- **Vida** 18, **dano** 4, **velocidade** 0.28
- **Origem:** FrenchKrab (CC-BY-4.0)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-beach.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 60 ossos, 41 cubos; caixa do modelo 40 × 18 × 12 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/river_crab.png`, 1024×1024; ≈36 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 12 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: jab (preparo 7 ticks, alcance 0.83, avanço 0.93, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:beach`, `minecraft:frozen_river`, `minecraft:lukewarm_ocean`, `minecraft:river`, `minecraft:snowy_beach`, `minecraft:stony_shore`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.river_crab.ambient` (3 arquivos)
- hurt: `ecology.river_crab.hurt` (3 arquivos)
- death: `ecology.river_crab.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:kelp` (só morto por jogador)
- `aetheria:eco_river_crab_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Patrulha a areia de dia com a pinça erguida. Defende o seu pedaço de praia, mas não persegue ninguém longe. Aceita sementes.
- en_us: Patrols the sand by day with its claw raised. It defends its patch of beach but chases no one far. Takes seeds.

