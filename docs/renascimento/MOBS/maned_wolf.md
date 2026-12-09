# Lobo-guará / Maned Wolf (`maned_wolf`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `bite`; **movimento:** chão
- **Corpo:** 0.7 × 1.35 blocos, escala do modelo 0.74
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 13 cubos; caixa do modelo 10 × 29 × 31 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/maned_wolf.png`, 64×64; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 12 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l (preparo 7 ticks, alcance 0.99, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Insetívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:slime_ball`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:desfiladeiro_rubro`, `minecraft:badlands`, `minecraft:eroded_badlands`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:stony_peaks`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`, `minecraft:windswept_savanna`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.maned_wolf.ambient` (3 arquivos)
- hurt: `ecology.maned_wolf.hurt` (2 arquivos)
- death: `ecology.maned_wolf.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_maned_wolf_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Lobo de pernas longas da savana, ativo de dia. Só ataca quem o provoca. Aceita bolas de slime.
- en_us: A long-legged wolf of the savanna, active by day. It only attacks those who provoke it. Takes slime balls.

