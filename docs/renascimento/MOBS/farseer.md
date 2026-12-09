# Vigia do Vazio / Farseer (`farseer`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** elite; **habilidade:** `arcane`; **movimento:** voo
- **Corpo:** 1.7 × 3.0 blocos, escala do modelo 1.24
- **Vida** 180, **dano** 6, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-end.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 37 ossos, 32 cubos; caixa do modelo 55 × 39 × 18 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/farseer.png`, 128×128; ≈13 texels por bloco (vanilla: 16)

## Animações

- Movimento escrito no código (flutuar do vigia), não em ciclos do JSON
- Golpes: ram, jab, engulf (preparo 14 ticks, alcance 0.83, avanço 0.5, clipe `emerge`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião dos céus; Atividade contínua; meio: air
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:end_barrens`, `minecraft:end_highlands`, `minecraft:end_midlands`, `minecraft:small_end_islands`, `minecraft:soul_sand_valley`, `minecraft:the_end`, `minecraft:the_void`

## Sons

- ambient: `ecology.farseer.ambient` (4 arquivos)
- hurt: `ecology.farseer.hurt` (3 arquivos)
- death: `ecology.farseer.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_farseer_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Olho do vazio que vigia o End. É elite: dispara três faíscas arcanas em leque pelas linhas que risca. Fique fora das três.
- en_us: An eye of the void that watches over the End. An elite: it fires three arcane sparks in a fan along the lines it marks. Stay out of all three.

