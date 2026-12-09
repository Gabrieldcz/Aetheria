# Mosca / Fly (`fly`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** voo
- **Corpo:** 0.25 × 0.2 blocos, escala do modelo 0.53
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** o retrato aumenta tanto a mosca que ela vira um bloco
- **Falta:** enquadramento do bestiário para corpos minúsculos
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 6 ossos, 5 cubos; caixa do modelo 10 × 6 × 7 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/fly.png`, 32×32; ≈30 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 1 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.72, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Decompositor; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `minecraft:beach`, `minecraft:mangrove_swamp`, `minecraft:swamp`

## Sons

- ambient: `ecology.fly.ambient` (3 arquivos)
- hurt: `ecology.fly.hurt` (2 arquivos)
- death: `ecology.fly.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_fly_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Zumbe pelos pântanos atrás de restos. Inofensiva. Aceita trigo.
- en_us: Buzzes through the swamps after scraps. Harmless. Takes wheat.

