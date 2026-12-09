# Louva-a-deus Esmeralda / Amber Sentinel (`amber_sentinel`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `leap`; **movimento:** chão
- **Corpo:** 1 × 2 blocos, escala do modelo 0.68
- **Vida** 38, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 37 ossos, 37 cubos; caixa do modelo 37 × 47 × 57 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/amber_sentinel.png`, 128×128; ≈12 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 32 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: sting, bite, paw_l (preparo 10 ticks, alcance 1.45, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Ativo à noite; meio: land
- Bando de 1 a 1, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`, `minecraft:sparse_jungle`, `minecraft:warped_forest`

## Sons

- ambient: `ecology.amber_sentinel.ambient` (3 arquivos)
- hurt: `ecology.amber_sentinel.hurt` (3 arquivos)
- death: `ecology.amber_sentinel.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:amethyst_shard` (só morto por jogador)
- `aetheria:eco_amber_sentinel_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Louva-a-deus verde que espera imóvel e caça à noite. Salta sobre a presa: saia do círculo antes do pulo.
- en_us: A green mantis that waits motionless and hunts at night. It leaps on its prey: leave the circle before the jump.

