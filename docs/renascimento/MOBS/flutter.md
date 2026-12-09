# Flor Alada / Flutter (`flutter`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `heal`; **movimento:** voo
- **Corpo:** 0.65 × 0.6 blocos, escala do modelo 1.00
- **Vida** 6, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-magic_forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 11 cubos; caixa do modelo 16 × 10 × 16 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/flutter.png`, 64×64; ≈16 texels por bloco (vanilla: 16)

## Animações

- Movimento escrito no código (bater de pétalas), não em ciclos do JSON
- Golpes: dive (preparo 7 ticks, alcance 0.83, avanço 0.56, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Polinizador; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:sugar`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:moonlit_forest`, `aetheria:prism_forest`, `minecraft:bamboo_jungle`, `minecraft:birch_forest`, `minecraft:cherry_grove`, `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:flower_forest`, `minecraft:lush_caves`, `minecraft:meadow`, `minecraft:mushroom_fields`, `minecraft:old_growth_birch_forest`, `minecraft:small_end_islands`, `minecraft:sunflower_plains`, `minecraft:the_end`, `minecraft:the_void`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.flutter.ambient` (2 arquivos)
- hurt: `ecology.flutter.hurt` (2 arquivos)
- death: `ecology.flutter.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_flutter_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Flor que voa nos bosques mágicos de dia. Quem estiver ferido perto dela vai se curando devagar. Inofensiva. Aceita açúcar.
- en_us: A flower that flies through the magic woods by day. Anyone hurt near it slowly heals. Harmless. Takes sugar.

