# Elefante / Elephant (`elephant`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `ram`; **movimento:** chão
- **Corpo:** 2.1 × 2.7 blocos, escala do modelo 0.51
- **Vida** 34, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 19 ossos, 21 cubos; caixa do modelo 50 × 84 × 89 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/elephant.png`, 256×256; ≈31 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 15 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: breakleaves, charge_prepare, eat, fling, stomp, trumpet_0, trumpet_1
- Poses de estado: rest
- Golpes: ram, slam (preparo 16 ticks, alcance 1.38, avanço 0.35, clipe `stomp`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Ativo de dia; meio: land
- Bando de 1 a 1, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.elephant.ambient` (4 arquivos)
- hurt: `ecology.elephant.hurt` (3 arquivos)
- death: `ecology.elephant.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_elephant_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Anda sozinho pela savana de dia. Se provocado, dá cabeçadas e pisa forte. Aceita trigo.
- en_us: Walks the savanna alone by day. Provoked, it rams and stomps hard. Takes wheat.

