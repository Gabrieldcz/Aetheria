# Serpe Emplumada / Feathered Wyrm (`feathered_wyrm`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `gust`; **movimento:** voo
- **Corpo:** 1.5 × 1.3 blocos, escala do modelo 2.06
- **Vida** 44, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 44 ossos, 44 cubos; caixa do modelo 45 × 10 × 61 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/feathered_wyrm.png`, 512×256; ≈16 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 29 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, dive (preparo 14 ticks, alcance 2.34, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Ativo de dia; meio: air
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`, `minecraft:sparse_jungle`, `minecraft:the_void`

## Sons

- ambient: `ecology.feathered_wyrm.ambient` (3 arquivos)
- hurt: `ecology.feathered_wyrm.hurt` (3 arquivos)
- death: `ecology.feathered_wyrm.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:feather` (só morto por jogador)
- `aetheria:eco_feathered_wyrm_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Serpente com penas que voa sobre a selva de dia. Se provocada, a rajada das asas empurra quem está no círculo. Aceita trigo.
- en_us: A feathered serpent that flies over the jungle by day. Provoked, the gust of its wings pushes anyone in the circle. Takes wheat.

