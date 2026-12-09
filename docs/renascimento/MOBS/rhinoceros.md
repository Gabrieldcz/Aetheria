# Rinoceronte / Rhinoceros (`rhinoceros`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `ram`; **movimento:** chão
- **Corpo:** 1.6 × 1.7 blocos, escala do modelo 0.82
- **Vida** 34, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 12 cubos; caixa do modelo 22 × 33 × 62 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/rhinoceros.png`, 128×128; ≈19 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 9 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: eat_grass, flick_ears, fling, slash
- Poses de estado: nenhuma
- Golpes: ram (preparo 14 ticks, alcance 1.77, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.rhinoceros.ambient` (3 arquivos)
- hurt: `ecology.rhinoceros.hurt` (2 arquivos)
- death: `ecology.rhinoceros.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_rhinoceros_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pasta sozinho na savana. Se provocado, dá chifradas fortes. Aceita trigo.
- en_us: Grazes alone on the savanna. Provoked, it gores hard with its horn. Takes wheat.

