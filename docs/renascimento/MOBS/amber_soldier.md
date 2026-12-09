# Soldado de Âmbar / Amber Soldier (`amber_soldier`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `guard`; **movimento:** chão
- **Corpo:** 1.3 × 1.3 blocos, escala do modelo 1.01
- **Vida** 42, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 32 ossos, 32 cubos; caixa do modelo 54 × 21 × 52 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/amber_soldier.png`, 128×128; ≈8 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 18 gerados (`tools/generate_fantasy_gaits.py`); acionados por time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: bite, sting (preparo 10 ticks, alcance 1.54, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:basalt_deltas`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:nether_wastes`, `minecraft:soul_sand_valley`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.amber_soldier.ambient` (3 arquivos)
- hurt: `ecology.amber_soldier.hurt` (3 arquivos)
- death: `ecology.amber_soldier.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:glow_berries` (só morto por jogador)
- `aetheria:eco_amber_soldier_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Guarda a entrada da colmeia de âmbar. Não persegue longe, mas defende as operárias. Aceita sementes.
- en_us: Guards the entrance of the amber hive. It does not chase far, but it defends the workers. Takes seeds.

