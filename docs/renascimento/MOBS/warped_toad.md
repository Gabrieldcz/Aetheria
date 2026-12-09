# Sapo Distorcido / Warped Toad (`warped_toad`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `leap`; **movimento:** chão
- **Corpo:** 1.1 × 1.0 blocos, escala do modelo 0.89
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 17 ossos, 21 cubos; caixa do modelo 28 × 18 × 25 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/warped_toad.png`, 128×128; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: rest, swim
- Golpes: jab, bite (preparo 10 ticks, alcance 0.83, avanço 0.67, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna vulcânica; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:warped_fungus`
- Anfíbio: sim; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.warped_toad.ambient` (3 arquivos)
- hurt: `ecology.warped_toad.hurt` (3 arquivos)
- death: `ecology.warped_toad.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_warped_toad_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Sapo das florestas distorcidas. Se provocado, salta sobre quem o incomoda: saia do círculo. Aceita fungos distorcidos.
- en_us: A toad of the warped forests. Provoked, it leaps on whoever bothers it: leave the circle. Takes warped fungus.

