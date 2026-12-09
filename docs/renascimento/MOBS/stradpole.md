# Girino de Lava / Stradpole (`stradpole`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `fire`; **movimento:** nado
- **Corpo:** 0.55 × 0.45 blocos, escala do modelo 0.88
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** o retrato aumenta demais o girino
- **Falta:** enquadramento do bestiário para corpos minúsculos
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 5 ossos, 4 cubos; caixa do modelo 16 × 8 × 22 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/stradpole.png`, 64×64; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 3 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.78, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna de lava; Atividade contínua; meio: lava
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:warped_fungus`
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.stradpole.ambient` (3 arquivos)
- hurt: `ecology.stradpole.hurt` (3 arquivos)
- death: `ecology.stradpole.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_stradpole_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Filhote que nada na lava. Inofensivo. Aceita fungos distorcidos.
- en_us: A young one that swims in lava. Harmless. Takes warped fungus.

