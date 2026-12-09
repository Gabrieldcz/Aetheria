# Diabo-da-tasmânia / Tasmanian Devil (`tasmanian_devil`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `bite`; **movimento:** chão
- **Corpo:** 0.6 × 0.55 blocos, escala do modelo 0.73
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-taiga.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 10 cubos; caixa do modelo 10 × 12 × 23 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tasmanian_devil.png`, 64×64; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 18 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: attack, howl
- Poses de estado: rest
- Golpes: bite (preparo 7 ticks, alcance 0.83, avanço 0.48, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Coletor oportunista; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:old_growth_pine_taiga`, `minecraft:snowy_taiga`, `minecraft:taiga`

## Sons

- ambient: `ecology.tasmanian_devil.ambient` (3 arquivos)
- hurt: `ecology.tasmanian_devil.hurt` (2 arquivos)
- death: `ecology.tasmanian_devil.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_tasmanian_devil_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Pequeno e brigão, vive de restos. Só morde quem o provoca. Aceita sementes.
- en_us: Small and quarrelsome, it lives on scraps. It only bites those who provoke it. Takes seeds.

