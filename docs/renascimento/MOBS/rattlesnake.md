# Cascavel / Rattlesnake (`rattlesnake`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `venom`; **movimento:** chão
- **Corpo:** 0.6 × 0.4 blocos, escala do modelo 2.13
- **Vida** 42, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-badlands.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 7 ossos, 7 cubos; caixa do modelo 4 × 3 × 36 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/rattlesnake.png`, 64×64; ≈8 texels por bloco (vanilla: 16)

## Animações

- Movimento escrito no código (ondular de cobra), não em ciclos do JSON
- Golpes: bite (preparo 7 ticks, alcance 1.74, avanço 0.1, clipe `bite`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo de dia; meio: land
- Bando de 1 a 3, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:salmon`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.rattlesnake.ambient` (3 arquivos)
- hurt: `ecology.rattlesnake.hurt` (2 arquivos)
- death: `ecology.rattlesnake.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_rattlesnake_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Toma sol nas pedras quentes e só morde quem chega perto demais. O veneno corre por alguns segundos: afaste-se ao ouvir o chocalho. Aceita salmão.
- en_us: Basks on hot stones and only bites those who come too close. The venom lingers for a few seconds: back off when you hear the rattle. Takes salmon.

