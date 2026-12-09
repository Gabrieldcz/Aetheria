# Mandíbula das Dunas / Dune Maw (`dune_maw`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `burrow`; **movimento:** chão
- **Corpo:** 1.1 × 1.8 blocos, escala do modelo 2.50
- **Vida** 48, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 38 ossos, 38 cubos; caixa do modelo 11 × 12 × 53 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/dune_maw.png`, 128×64; ≈6 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 9 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, engulf (preparo 10 ticks, alcance 0.83, avanço 0.55, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador de emboscada; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.dune_maw.ambient` (3 arquivos)
- hurt: `ecology.dune_maw.hurt` (3 arquivos)
- death: `ecology.dune_maw.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_dune_maw_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Espera enterrada na areia e salta de baixo dela à noite. Areia se mexendo é aviso: saia do círculo antes que a boca suba.
- en_us: Waits buried in the sand and bursts out at night. Shifting sand is a warning: leave the circle before the jaws rise.

