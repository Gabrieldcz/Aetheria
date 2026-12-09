# Camarão-louva-a-deus / Mantis Shrimp (`mantis_shrimp`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `quake`; **movimento:** nado
- **Corpo:** 0.5 × 0.35 blocos, escala do modelo 0.21
- **Vida** 22, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-warm_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 16 ossos, 15 cubos; caixa do modelo 35 × 26 × 51 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/mantis_shrimp.png`, 128×128; ≈75 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 8 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: swim
- Golpes: jab (preparo 7 ticks, alcance 0.83, avanço 0.63, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Habitante do fundo; Atividade contínua; meio: water
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:beach`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.mantis_shrimp.ambient` (3 arquivos)
- hurt: `ecology.mantis_shrimp.hurt` (2 arquivos)
- death: `ecology.mantis_shrimp.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_mantis_shrimp_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Camarão de cores fortes do fundo do mar. Se provocado, dá socos rápidos. Aceita algas.
- en_us: A brightly coloured shrimp of the sea floor. Provoked, it throws quick punches. Takes kelp.

