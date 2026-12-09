# Orca / Orca (`orca`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `bite`; **movimento:** nado
- **Corpo:** 2.6 × 1.7 blocos, escala do modelo 0.70
- **Vida** 34, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cold_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 11 cubos; caixa do modelo 43 × 39 × 93 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/orca.png`, 256×256; ≈23 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 6 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: bite, tailswing
- Poses de estado: nenhuma
- Golpes: bite, ram (preparo 16 ticks, alcance 0.83, avanço 0.54, clipe `bite`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador aquático; Atividade contínua; meio: water
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`

## Sons

- ambient: `ecology.orca.ambient` (3 arquivos)
- hurt: `ecology.orca.hurt` (2 arquivos)
- death: `ecology.orca.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_orca_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça sozinha ou em dupla nos mares frios. Só ataca quem a provoca, mas a mordida é pesada. Aceita salmão.
- en_us: Hunts alone or in pairs in cold seas. It only attacks those who provoke it, but the bite is heavy. Takes salmon.

