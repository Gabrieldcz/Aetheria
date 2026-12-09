# Rã-da-chuva / Rain Frog (`rain_frog`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.35 × 0.25 blocos, escala do modelo 0.57
- **Vida** 6, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 10 cubos; caixa do modelo 12 × 7 × 11 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/rain_frog.png`, 64×64; ≈28 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 5 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.65, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Insetívoro; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:slime_ball`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `aetheria:dunas_de_ossos`, `minecraft:desert`, `minecraft:lush_caves`, `minecraft:swamp`

## Sons

- ambient: `ecology.rain_frog.ambient` (6 arquivos)
- hurt: `ecology.rain_frog.hurt` (4 arquivos)
- death: `ecology.rain_frog.death` (4 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_rain_frog_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Sapinho redondo das dunas, ativo de dia. Inofensivo. Aceita bolas de slime.
- en_us: A round little frog of the dunes, active by day. Harmless. Takes slime balls.

