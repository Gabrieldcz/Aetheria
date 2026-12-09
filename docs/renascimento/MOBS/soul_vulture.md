# Abutre das Almas / Soul Vulture (`soul_vulture`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `arcane`; **movimento:** voo
- **Corpo:** 0.9 × 1.1 blocos, escala do modelo 0.75
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 15 cubos; caixa do modelo 16 × 24 × 46 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/soul_vulture.png`, 128×128; ≈21 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 8 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: fly
- Golpes: dive, jab (preparo 7 ticks, alcance 1.03, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Coletor oportunista; Atividade contínua; meio: air
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.soul_vulture.ambient` (3 arquivos)
- hurt: `ecology.soul_vulture.hurt` (2 arquivos)
- death: `ecology.soul_vulture.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_soul_vulture_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Abutre que ronda os vales de almas. Atira faíscas arcanas pela linha que risca: ande para o lado.
- en_us: A vulture that circles the soul valleys. It fires arcane sparks down the line it marks: move sideways.

