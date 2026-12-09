# Urutau / Potoo (`potoo`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** voo
- **Corpo:** 0.4 × 0.55 blocos, escala do modelo 0.44
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 13 cubos; caixa do modelo 10 × 20 × 7 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/potoo.png`, 64×64; ≈36 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: fly
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.82, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Ave noturna; Ativo à noite; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:moonlit_forest`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`, `minecraft:sparse_jungle`

## Sons

- ambient: `ecology.potoo.ambient` (3 arquivos)
- hurt: `ecology.potoo.hurt` (3 arquivos)
- death: `ecology.potoo.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_potoo_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ave noturna que se disfarça de galho seco. Inofensiva. Aceita sementes.
- en_us: A night bird that disguises itself as a dead branch. Harmless. Takes seeds.

