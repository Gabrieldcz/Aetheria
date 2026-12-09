# Tigre / Tiger (`tiger`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `claw`; **movimento:** chão
- **Corpo:** 1.1 × 1.1 blocos, escala do modelo 0.73
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- Ainda sem nota: precisa da folha de fotos da família.

## Modelo e textura

- 12 ossos, 13 cubos; caixa do modelo 11 × 24 × 36 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tiger.png`, 64×64; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 18 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: leap, paw_l, paw_r, tail_flick
- Poses de estado: rest
- Golpes: clip:paw_r@8, clip:paw_l@8, bite (preparo 10 ticks, alcance 0.86, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`, `minecraft:sparse_jungle`

## Sons

- ambient: `ecology.tiger.ambient` (4 arquivos)
- hurt: `ecology.tiger.hurt` (3 arquivos)
- death: `ecology.tiger.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_tiger_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: **sem texto próprio** (só os rótulos de ecologia e atividade)
- en_us: **sem texto próprio**

