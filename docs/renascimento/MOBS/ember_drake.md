# Draco de Brasa / Ember Drake (`ember_drake`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `fire`; **movimento:** chão
- **Corpo:** 2 × 2.7 blocos, escala do modelo 2.28
- **Vida** 200, **dano** 8, **velocidade** 0.25
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-badlands.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 104 ossos, 104 cubos; caixa do modelo 51 × 19 × 55 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/ember_drake.png`, 512×256; ≈14 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 26 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, paw_r, paw_l (preparo 16 ticks, alcance 2.5, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo à noite; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `aetheria:cinder_forest`, `aetheria:desfiladeiro_rubro`, `minecraft:badlands`, `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:eroded_badlands`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:stony_peaks`, `minecraft:windswept_forest`, `minecraft:windswept_gravelly_hills`, `minecraft:windswept_hills`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.ember_drake.ambient` (3 arquivos)
- hurt: `ecology.ember_drake.hurt` (3 arquivos)
- death: `ecology.ember_drake.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:aetherite_ingot` (só morto por jogador)
- `aetheria:eco_ember_drake_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Dorme nas mesetas de terracota e acorda à noite. É elite: cospe três bolas de fogo em leque pelas linhas que risca no chão. Fique fora das três.
- en_us: Sleeps on the terracotta mesas and wakes at night. An elite: it spits three fireballs in a fan down the lines it marks. Stay out of all three.

