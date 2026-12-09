# Laviatã / Laviathan (`laviathan`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `fire`; **movimento:** chão
- **Corpo:** 2.0 × 1.65 blocos, escala do modelo 0.64
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 17 ossos, 34 cubos; caixa do modelo 94 × 41 × 216 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/laviathan.png`, 256×256; ≈25 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 1 próprios, 8 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: ram (preparo 16 ticks, alcance 2.6, avanço 0.1, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Fauna vulcânica; Atividade contínua; meio: lava
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:warped_fungus`
- Anfíbio: sim; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.laviathan.ambient` (3 arquivos)
- hurt: `ecology.laviathan.hurt` (2 arquivos)
- death: `ecology.laviathan.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_laviathan_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Gigante que nada nos mares de lava. Só reage se provocado, e o golpe queima. Aceita fungos distorcidos.
- en_us: A giant that swims the lava seas. It only reacts when provoked, and its blow burns. Takes warped fungus.

