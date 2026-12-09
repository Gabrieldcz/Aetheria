# Jacaré / Caiman (`caiman`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `bite`; **movimento:** chão
- **Corpo:** 0.9 × 0.65 blocos, escala do modelo 1.04
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 16 ossos, 21 cubos; caixa do modelo 16 × 10 × 62 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/caiman.png`, 128×128; ≈15 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 3 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: rest
- Golpes: bite (preparo 10 ticks, alcance 1.5, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna anfíbia; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: sim; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `minecraft:mangrove_swamp`, `minecraft:river`, `minecraft:swamp`

## Sons

- ambient: `ecology.caiman.ambient` (4 arquivos)
- hurt: `ecology.caiman.hurt` (2 arquivos)
- death: `ecology.caiman.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_caiman_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Jacaré da beira dos pântanos, ativo de dia. Só morde quem o provoca. Aceita trigo.
- en_us: A caiman of the swamp banks, active by day. It only bites those who provoke it. Takes wheat.

