# Crocodilo / Crocodile (`crocodile`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `bite`; **movimento:** chão
- **Corpo:** 1.2 × 0.8 blocos, escala do modelo 0.71
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 21 ossos, 26 cubos; caixa do modelo 26 × 18 × 122 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/crocodile.png`, 256×256; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 8 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: lunge
- Poses de estado: nenhuma
- Golpes: clip:lunge@8, bite (preparo 10 ticks, alcance 1.76, avanço 0.35, clipe `lunge`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador de emboscada; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:charco_profundo`, `aetheria:selva_esmeralda`, `minecraft:beach`, `minecraft:jungle`, `minecraft:mangrove_swamp`, `minecraft:sparse_jungle`, `minecraft:swamp`

## Sons

- ambient: `ecology.crocodile.ambient` (4 arquivos)
- hurt: `ecology.crocodile.hurt` (3 arquivos)
- death: `ecology.crocodile.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_crocodile_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Espera parado na beira da água e ataca à noite. A investida é curta e rápida: não fique de pé na margem.
- en_us: Waits still at the water's edge and strikes at night. Its lunge is short and fast: don't stand on the bank.

