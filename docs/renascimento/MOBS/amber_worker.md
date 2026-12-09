# Operário de Âmbar / Amber Worker (`amber_worker`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** pacífico; **habilidade:** `forage`; **movimento:** chão
- **Corpo:** 0.9 × 0.8 blocos, escala do modelo 0.62
- **Vida** 22, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 32 ossos, 32 cubos; caixa do modelo 53 × 21 × 38 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/amber_worker.png`, 128×128; ≈26 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 18 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, sting (preparo 10 ticks, alcance 0.83, avanço 0.44, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:crimson_forest`, `minecraft:deep_dark`, `minecraft:desert`, `minecraft:dripstone_caves`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.amber_worker.ambient` (3 arquivos)
- hurt: `ecology.amber_worker.hurt` (3 arquivos)
- death: `ecology.amber_worker.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:glow_berries` (só morto por jogador)
- `aetheria:eco_amber_worker_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Carrega âmbar e folhas de um lado para o outro. Inofensiva. Aceita sementes.
- en_us: Carries amber and leaves back and forth. Harmless. Takes seeds.

