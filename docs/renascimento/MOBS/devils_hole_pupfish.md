# Peixe das Nascentes / Devils Hole Pupfish (`devils_hole_pupfish`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** nado
- **Corpo:** 0.3 × 0.22 blocos, escala do modelo 0.39
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert_water.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 7 ossos, 6 cubos; caixa do modelo 5 × 9 × 14 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/devils_hole_pupfish.png`, 32×32; ≈41 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.76, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna aquática; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:river`

## Sons

- ambient: `ecology.devils_hole_pupfish.ambient` (3 arquivos)
- hurt: `ecology.devils_hole_pupfish.hurt` (3 arquivos)
- death: `ecology.devils_hole_pupfish.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_devils_hole_pupfish_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Peixinho que só existe nas nascentes do deserto. Inofensivo. Aceita algas.
- en_us: A tiny fish found only in desert springs. Harmless. Takes kelp.

