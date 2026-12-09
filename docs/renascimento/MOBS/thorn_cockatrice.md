# Cocatriz dos Espinhos / Thorn Cockatrice (`thorn_cockatrice`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `gaze`; **movimento:** chão
- **Corpo:** 0.9 × 1.6 blocos, escala do modelo 0.87
- **Vida** 36, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-savanna.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 32 ossos, 32 cubos; caixa do modelo 33 × 29 × 74 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/thorn_cockatrice.png`, 128×64; ≈18 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 24 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: jab, bite (preparo 10 ticks, alcance 1.49, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:cinder_forest`, `minecraft:plains`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:windswept_savanna`

## Sons

- ambient: `ecology.thorn_cockatrice.ambient` (3 arquivos)
- hurt: `ecology.thorn_cockatrice.hurt` (3 arquivos)
- death: `ecology.thorn_cockatrice.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_thorn_cockatrice_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Ave-serpente que caça à noite na savana. O olhar deixa lento quem está no círculo e olha para ela: vire o rosto quando ela fixar você.
- en_us: A serpent-bird that hunts the savanna at night. Its gaze slows anyone in the circle who looks at it: turn your face away when it stares.

