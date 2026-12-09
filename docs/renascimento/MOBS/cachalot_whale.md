# Cachalote / Cachalot Whale (`cachalot_whale`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `tide`; **movimento:** nado
- **Corpo:** 3.8 × 2.6 blocos, escala do modelo 0.61
- **Vida** 34, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-deep_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 11 ossos, 10 cubos; caixa do modelo 114 × 68 × 365 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/cachalot_whale.png`, 512×512; ≈26 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 10 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 16 ticks, alcance 2.6, avanço 0.1, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Grande fauna marinha; Atividade contínua; meio: water
- Bando de 1 a 1, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.cachalot_whale.ambient` (3 arquivos)
- hurt: `ecology.cachalot_whale.hurt` (3 arquivos)
- death: `ecology.cachalot_whale.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_cachalot_whale_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: O maior animal do mar profundo. Calmo, mas se provocado dá cabeçadas pesadas. Aceita salmão.
- en_us: The largest animal of the deep sea. Calm, but provoked it rams hard with its head. Takes salmon.

