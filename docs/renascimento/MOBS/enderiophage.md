# Enderiófago / Enderiophage (`enderiophage`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `arcane`; **movimento:** voo
- **Corpo:** 1.0 × 1.2 blocos, escala do modelo 0.45
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-end.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 19 ossos, 12 cubos; caixa do modelo 32 × 43 × 24 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/enderiophage.png`, 128×128; ≈36 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 20 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: jab, engulf (preparo 7 ticks, alcance 0.83, avanço 0.9, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador noturno; Atividade contínua; meio: air
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:small_end_islands`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.enderiophage.ambient` (3 arquivos)
- hurt: `ecology.enderiophage.hurt` (2 arquivos)
- death: `ecology.enderiophage.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_enderiophage_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Parasita do vazio que voa atrás de presas. Atira faíscas arcanas pela linha que risca: saia dela para o lado.
- en_us: A void parasite that flies after prey. It fires arcane sparks down the line it marks: step out of it sideways.

