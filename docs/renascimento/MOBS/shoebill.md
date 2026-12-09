# Bico-de-sapato / Shoebill (`shoebill`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `peck`; **movimento:** chão
- **Corpo:** 0.65 × 1.4 blocos, escala do modelo 0.71
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 18 ossos, 17 cubos; caixa do modelo 10 × 32 × 23 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/shoebill.png`, 128×128; ≈23 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 8 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: attack, beakshake, fish
- Poses de estado: fly
- Golpes: jab (preparo 7 ticks, alcance 0.83, avanço 0.63, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador de pequenos animais; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `minecraft:mangrove_swamp`, `minecraft:swamp`

## Sons

- ambient: `ecology.shoebill.ambient` (3 arquivos)
- hurt: `ecology.shoebill.hurt` (3 arquivos)
- death: `ecology.shoebill.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_shoebill_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ave alta e imóvel da beira do pântano. Se provocada, bica com força. Aceita salmão.
- en_us: A tall, motionless bird of the swamp's edge. Provoked, it pecks hard. Takes salmon.

