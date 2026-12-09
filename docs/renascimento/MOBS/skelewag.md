# Corsário Esquelético / Skelewag (`skelewag`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `charge`; **movimento:** nado
- **Corpo:** 1.2 × 0.75 blocos, escala do modelo 0.39
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 8 ossos, 19 cubos; caixa do modelo 18 × 31 × 79 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/skelewag.png`, 128×128; ≈41 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 7 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: slash, stab
- Poses de estado: nenhuma
- Golpes: clip:stab@4, ram (preparo 7 ticks, alcance 1.09, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Morto-vivo; Ativo à noite; meio: water
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:river`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.skelewag.ambient` (2 arquivos)
- hurt: `ecology.skelewag.hurt` (2 arquivos)
- death: `ecology.skelewag.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_skelewag_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Peixe-pirata esquelético que sobe à noite. Investe com a espada: saia do círculo antes do bote.
- en_us: A skeletal pirate fish that rises at night. It charges with its sword: leave the circle before the lunge.

