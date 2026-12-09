# Macaco-prego / Capuchin Monkey (`capuchin_monkey`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.45 × 0.65 blocos, escala do modelo 0.62
- **Vida** 10, **dano** 0, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 10 cubos; caixa do modelo 6 × 17 × 29 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/capuchin_monkey.png`, 64×64; ≈26 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 11 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: headtilt, scratch, throw
- Poses de estado: nenhuma
- Golpes: slash_r, slash_l (preparo 7 ticks, alcance 0.83, avanço 0.57, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`, `minecraft:sparse_jungle`

## Sons

- ambient: `ecology.capuchin_monkey.ambient` (5 arquivos)
- hurt: `ecology.capuchin_monkey.hurt` (4 arquivos)
- death: `ecology.capuchin_monkey.death` (4 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_capuchin_monkey_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Macaco esperto que anda em bando pelas árvores. Inofensivo. Aceita sementes.
- en_us: A clever monkey that moves in troops through the trees. Harmless. Takes seeds.

