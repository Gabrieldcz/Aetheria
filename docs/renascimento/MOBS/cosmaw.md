# Arraia Cósmica / Cosmaw (`cosmaw`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `arcane`; **movimento:** voo
- **Corpo:** 1.8 × 1.4 blocos, escala do modelo 0.78
- **Vida** 42, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-end.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 18 ossos, 20 cubos; caixa do modelo 28 × 29 × 100 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/cosmaw.png`, 128×128; ≈20 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 20 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive, bite (preparo 14 ticks, alcance 2.1, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião dos céus; Atividade contínua; meio: air
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:chorus_fruit`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:small_end_islands`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.cosmaw.ambient` (3 arquivos)
- hurt: `ecology.cosmaw.hurt` (2 arquivos)
- death: `ecology.cosmaw.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_cosmaw_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Arraia que plana entre as ilhas do End. Se provocada, atira faíscas arcanas pela linha que risca: ande para o lado. Aceita frutas do coro.
- en_us: A ray that glides between the End islands. Provoked, it fires arcane sparks down the line it marks: move sideways. Takes chorus fruit.

