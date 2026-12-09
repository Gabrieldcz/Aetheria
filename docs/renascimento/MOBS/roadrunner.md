# Papa-léguas / Roadrunner (`roadrunner`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.45 × 0.75 blocos, escala do modelo 0.73
- **Vida** 10, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 13 ossos, 14 cubos; caixa do modelo 8 × 16 × 25 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/roadrunner.png`, 64×64; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 10 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.48, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Insetívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:slime_ball`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.roadrunner.ambient` (3 arquivos)
- hurt: `ecology.roadrunner.hurt` (2 arquivos)
- death: `ecology.roadrunner.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_roadrunner_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Corre pelo deserto atrás de insetos, mais rápido que você a pé. Inofensivo. Aceita bolas de slime.
- en_us: Races across the desert after insects, faster than you on foot. Harmless. Takes slime balls.

