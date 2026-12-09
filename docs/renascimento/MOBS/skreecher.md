# Gritador das Profundezas / Skreecher (`skreecher`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `quake`; **movimento:** chão
- **Corpo:** 0.8 × 1.3 blocos, escala do modelo 0.76
- **Vida** 16, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cave.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 16 ossos, 13 cubos; caixa do modelo 12 × 27 × 16 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/skreecher.png`, 64×64; ≈21 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l (preparo 7 ticks, alcance 0.83, avanço 0.6, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador noturno; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:deep_dark`, `minecraft:dripstone_caves`

## Sons

- ambient: `ecology.skreecher.ambient` (3 arquivos)
- hurt: `ecology.skreecher.hurt` (2 arquivos)
- death: `ecology.skreecher.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_skreecher_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça nas profundezas pelo som. O grito faz o chão tremer num círculo e joga longe quem está dentro: saia da marca e ataque pelos lados.
- en_us: Hunts the depths by sound. Its scream shakes the ground in a circle and throws back anyone inside: leave the mark and strike from the side.

