# Carniçal das Criptas / Crypt Ghoul (`crypt_ghoul`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `leap`; **movimento:** chão
- **Corpo:** 0.7 × 2 blocos, escala do modelo 1.01
- **Vida** 32, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cave.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 9 ossos, 9 cubos; caixa do modelo 19 × 32 × 9 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/crypt_ghoul.png`, 128×64; ≈16 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 6 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l (preparo 10 ticks, alcance 0.83, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Morto-vivo; Atividade contínua; meio: land
- Bando de 1 a 1, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:deep_dark`, `minecraft:dripstone_caves`, `minecraft:lush_caves`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`

## Sons

- ambient: `ecology.crypt_ghoul.ambient` (3 arquivos)
- hurt: `ecology.crypt_ghoul.hurt` (3 arquivos)
- death: `ecology.crypt_ghoul.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_crypt_ghoul_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ronda as criptas e cavernas a qualquer hora. Salta sobre a presa: o círculo no chão mostra onde vai cair, saia dele antes do pulo.
- en_us: Prowls crypts and caves at any hour. It leaps on its prey: the circle on the ground shows where it will land, get out before the jump.

