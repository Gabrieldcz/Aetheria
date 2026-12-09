# Canguru / Kangaroo (`kangaroo`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `leap`; **movimento:** chão
- **Corpo:** 0.85 × 1.55 blocos, escala do modelo 0.75
- **Vida** 34, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 19 ossos, 18 cubos; caixa do modelo 12 × 33 × 59 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/kangaroo.png`, 128×128; ≈21 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 6 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: eat_grass, kick, punch_l, punch_r
- Poses de estado: rest
- Golpes: slash_r, slash_l (preparo 10 ticks, alcance 0.91, avanço 0.35, clipe `kick`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:plains`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.kangaroo.ambient` (3 arquivos)
- hurt: `ecology.kangaroo.hurt` (2 arquivos)
- death: `ecology.kangaroo.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_kangaroo_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Salta pela savana de dia. Se provocado, pula sobre quem o incomoda e chuta: saia do círculo. Aceita trigo.
- en_us: Hops across the savanna by day. Provoked, it leaps at whoever bothers it and kicks: leave the circle. Takes wheat.

