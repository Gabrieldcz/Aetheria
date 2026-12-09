# Moscardo Distorcido / Warped Mosco (`warped_mosco`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `venom`; **movimento:** voo
- **Corpo:** 1.7 × 2.8 blocos, escala do modelo 0.67
- **Vida** 180, **dano** 6, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 3/5
- **Visto nas fotos:** nos socos o corpo afunda no alvo (folha de golpes da F3)
- **Falta:** avanço do soco reduzido para 0,3 (F4); conferir em foto
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 31 ossos, 27 cubos; caixa do modelo 69 × 67 × 43 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/warped_mosco.png`, 128×128; ≈24 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 38 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: punch_l, punch_r, slam, spit
- Poses de estado: fly
- Golpes: clip:punch_r@15, clip:punch_l@15, clip:slam@20 (preparo 14 ticks, alcance 0.83, avanço 0.73, clipe `slam`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: air
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.warped_mosco.ambient` (3 arquivos)
- hurt: `ecology.warped_mosco.hurt` (3 arquivos)
- death: `ecology.warped_mosco.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_warped_mosco_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Moscardo gigante das florestas distorcidas. É elite: soca com os dois braços e esmaga com os dois juntos. Recue quando ele erguer os punhos.
- en_us: A giant mosquito of the warped forests. An elite: it punches with both arms and slams with both together. Back off when it raises its fists.

