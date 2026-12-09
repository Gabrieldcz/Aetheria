# Ave de Bronze / Bronze Raptor (`bronze_raptor`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `feathers`; **movimento:** voo
- **Corpo:** 0.8 × 1.2 blocos, escala do modelo 0.53
- **Vida** 28, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-swamp.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 46 ossos, 44 cubos; caixa do modelo 13 × 36 × 48 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/bronze_raptor.png`, 128×128; ≈30 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 26 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive, bite (preparo 7 ticks, alcance 0.83, avanço 0.41, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador de pequenos animais; Ativo à noite; meio: air
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:charco_profundo`, `minecraft:mangrove_swamp`, `minecraft:swamp`

## Sons

- ambient: `ecology.bronze_raptor.ambient` (3 arquivos)
- hurt: `ecology.bronze_raptor.hurt` (3 arquivos)
- death: `ecology.bronze_raptor.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:feather` (só morto por jogador)
- `aetheria:eco_bronze_raptor_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ave de penas de metal que caça à noite. Atira penas afiadas pela linha que risca: saia dela para o lado.
- en_us: A bird with metal feathers that hunts at night. It fires sharp feathers down the line it marks: step out of it sideways.

