# Matriarca de Âmbar / Amber Queen (`amber_queen`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `venom`; **movimento:** chão
- **Corpo:** 1.8 × 2.1 blocos, escala do modelo 1.32
- **Vida** 160, **dano** 8, **velocidade** 0.25
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cave.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 36 ossos, 36 cubos; caixa do modelo 42 × 26 × 95 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/amber_queen.png`, 128×128; ≈6 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 20 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, jab, paw_r (preparo 14 ticks, alcance 2.5, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:crimson_forest`, `minecraft:deep_dark`, `minecraft:dripstone_caves`

## Sons

- ambient: `ecology.amber_queen.ambient` (3 arquivos)
- hurt: `ecology.amber_queen.hurt` (3 arquivos)
- death: `ecology.amber_queen.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:aetherite_ingot` (só morto por jogador)
- `aetheria:eco_amber_queen_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Reina sobre a colmeia de âmbar no fundo da caverna. Espalha veneno num círculo à sua volta: lute fora da marca. É elite: aguenta muito.
- en_us: Rules the amber hive deep in the cave. It spreads venom in a circle around it: fight outside the mark. An elite: very tough.

