# Fada da Clareira / Glade Pixie (`glade_pixie`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `heal`; **movimento:** voo
- **Corpo:** 0.35 × 0.65 blocos, escala do modelo 0.66
- **Vida** 12, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-forest.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 12 ossos, 12 cubos; caixa do modelo 22 × 16 × 10 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/glade_pixie.png`, 64×64; ≈24 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive, slash_r, slash_l (preparo 7 ticks, alcance 0.83, avanço 0.82, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Ativo de dia; meio: air
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:mata_fechada`, `aetheria:prism_forest`, `minecraft:cherry_grove`, `minecraft:end_barrens`, `minecraft:end_midlands`, `minecraft:flower_forest`, `minecraft:forest`, `minecraft:lush_caves`, `minecraft:meadow`, `minecraft:mushroom_fields`, `minecraft:small_end_islands`, `minecraft:sunflower_plains`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.glade_pixie.ambient` (3 arquivos)
- hurt: `ecology.glade_pixie.hurt` (3 arquivos)
- death: `ecology.glade_pixie.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:glowstone_dust` (só morto por jogador)
- `aetheria:eco_glade_pixie_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Voa pelas clareiras de dia. Quem estiver ferido perto dela vai se curando devagar. Inofensiva. Aceita trigo.
- en_us: Flies through the glades by day. Anyone hurt near it slowly heals. Harmless. Takes wheat.

