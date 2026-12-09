# Foca / Seal (`seal`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.9 × 0.7 blocos, escala do modelo 1.02
- **Vida** 10, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-cold_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 12 cubos; caixa do modelo 29 × 11 × 47 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/seal.png`, 128×128; ≈16 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 4 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite (preparo 7 ticks, alcance 1.08, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna aquática; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: sim; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:frozen_ocean`, `minecraft:frozen_river`, `minecraft:ice_spikes`, `minecraft:snowy_beach`, `minecraft:snowy_plains`, `minecraft:stony_shore`

## Sons

- ambient: `ecology.seal.ambient` (4 arquivos)
- hurt: `ecology.seal.hurt` (3 arquivos)
- death: `ecology.seal.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_seal_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Descansa nas pedras geladas e mergulha atrás de peixe. Mansa e curiosa. Aceita algas.
- en_us: Rests on icy rocks and dives after fish. Tame and curious. Takes kelp.

