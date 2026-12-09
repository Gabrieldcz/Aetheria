# Água-viva-de-pente / Comb Jelly (`comb_jelly`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `glow`; **movimento:** nado
- **Corpo:** 0.55 × 0.7 blocos, escala do modelo 0.66
- **Vida** 10, **dano** 0, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 3 ossos, 2 cubos; caixa do modelo 10 × 17 × 10 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/comb_jelly.png`, 64×64; ≈24 texels por bloco (vanilla: 16)

## Animações

- Movimento escrito no código (pulsar de água-viva), não em ciclos do JSON
- Golpes: ram (preparo 7 ticks, alcance 0.83, avanço 0.8, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Medusa oceânica; Atividade contínua; meio: water
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:cold_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_ocean`, `minecraft:frozen_ocean`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:snowy_beach`, `minecraft:stony_shore`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.comb_jelly.ambient` (3 arquivos)
- hurt: `ecology.comb_jelly.hurt` (2 arquivos)
- death: `ecology.comb_jelly.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_comb_jelly_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Água-viva de luzes que correm pelo corpo. Inofensiva. Aceita algas.
- en_us: A jellyfish with lights running along its body. Harmless. Takes kelp.

