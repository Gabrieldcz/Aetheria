# Górgona Lunar / Moon Gorgon (`moon_gorgon`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `gaze`; **movimento:** chão
- **Corpo:** 1.2 × 2.5 blocos, escala do modelo 0.90
- **Vida** 150, **dano** 8, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 99 ossos, 99 cubos; caixa do modelo 23 × 45 × 72 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/moon_gorgon.png`, 128×128; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 21 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l, bite (preparo 14 ticks, alcance 0.83, avanço 0.15, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo à noite; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `aetheria:moonlit_forest`, `minecraft:mangrove_swamp`, `minecraft:swamp`, `minecraft:the_end`

## Sons

- ambient: `ecology.moon_gorgon.ambient` (3 arquivos)
- hurt: `ecology.moon_gorgon.hurt` (3 arquivos)
- death: `ecology.moon_gorgon.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:aetherite_ingot` (só morto por jogador)
- `aetheria:eco_moon_gorgon_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Górgona que acorda com a lua. É elite: o olhar deixa lento quem está no círculo e olha para ela. Vire o rosto e ataque de lado.
- en_us: A gorgon that wakes with the moon. An elite: its gaze slows anyone in the circle who looks at it. Turn away and strike from the side.

