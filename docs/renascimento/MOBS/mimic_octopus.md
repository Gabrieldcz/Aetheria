# Polvo-mímico / Mimic Octopus (`mimic_octopus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `mist`; **movimento:** nado
- **Corpo:** 0.9 × 0.7 blocos, escala do modelo 1.12
- **Vida** 22, **dano** 3, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-warm_ocean.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 19 ossos, 22 cubos; caixa do modelo 34 × 10 × 25 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/mimic_octopus.png`, 64×64; ≈14 texels por bloco (vanilla: 16)

## Animações

- Movimento escrito no código (tentáculos do polvo), não em ciclos do JSON
- Golpes: engulf (preparo 10 ticks, alcance 0.94, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Habitante do fundo; Atividade contínua; meio: water
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:kelp`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `minecraft:beach`, `minecraft:lukewarm_ocean`, `minecraft:ocean`, `minecraft:warm_ocean`

## Sons

- ambient: `ecology.mimic_octopus.ambient` (3 arquivos)
- hurt: `ecology.mimic_octopus.hurt` (2 arquivos)
- death: `ecology.mimic_octopus.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_mimic_octopus_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Muda de cor para se esconder no fundo. Se provocado, agarra com os tentáculos. Aceita algas.
- en_us: Changes colour to hide on the sea floor. Provoked, it grabs with its tentacles. Takes kelp.

