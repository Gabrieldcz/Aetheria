# Lula-gigante / Giant Squid (`giant_squid`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `mist`; **movimento:** nado
- **Corpo:** 1.9 × 0.65 blocos, escala do modelo 0.87
- **Vida** 22, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-deep_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 39 ossos, 36 cubos; caixa do modelo 34 × 12 × 194 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/giant_squid.png`, 128×128; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 66 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: engulf (preparo 16 ticks, alcance 2.48, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador aquático; Atividade contínua; meio: water
- Bando de 1 a 1, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`

## Sons

- ambient: `ecology.giant_squid.ambient` (3 arquivos)
- hurt: `ecology.giant_squid.hurt` (3 arquivos)
- death: `ecology.giant_squid.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_giant_squid_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça no escuro do mar profundo. Se provocada, agarra e aperta com os tentáculos. Aceita salmão.
- en_us: Hunts in the dark of the deep sea. Provoked, it grabs and squeezes with its tentacles. Takes salmon.

