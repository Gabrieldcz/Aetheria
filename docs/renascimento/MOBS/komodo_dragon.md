# Dragão-de-komodo / Komodo Dragon (`komodo_dragon`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `venom`; **movimento:** chão
- **Corpo:** 0.85 × 0.7 blocos, escala do modelo 0.75
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 15 ossos, 14 cubos; caixa do modelo 20 × 15 × 82 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/komodo_dragon.png`, 128×128; ≈21 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 19 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: nenhum
- Poses de estado: rest
- Golpes: bite, paw_r (preparo 10 ticks, alcance 1.66, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.komodo_dragon.ambient` (2 arquivos)
- hurt: `ecology.komodo_dragon.hurt` (2 arquivos)
- death: `ecology.komodo_dragon.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_komodo_dragon_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Lagarto enorme que caça à noite. A mordida envenena: afaste-se e deixe o veneno passar antes de voltar.
- en_us: A huge lizard that hunts at night. Its bite poisons: back off and let the venom wear off before coming back.

