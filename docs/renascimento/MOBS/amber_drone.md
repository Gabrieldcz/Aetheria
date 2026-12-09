# Zangão de Âmbar / Amber Drone (`amber_drone`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `venom`; **movimento:** voo
- **Corpo:** 1.1 × 1.2 blocos, escala do modelo 0.73
- **Vida** 30, **dano** 4, **velocidade** 0.28
- **Origem:** Ice and Fire (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 37 ossos, 37 cubos; caixa do modelo 45 × 26 × 69 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/amber_drone.png`, 128×128; ≈11 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 22 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, time, walk
- Clipes: nenhum
- Poses de estado: nenhuma
- Golpes: dive, bite, sting (preparo 10 ticks, alcance 1.29, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Ativo de dia; meio: air
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:dunas_de_ossos`, `minecraft:desert`

## Sons

- ambient: `ecology.amber_drone.ambient` (3 arquivos)
- hurt: `ecology.amber_drone.hurt` (3 arquivos)
- death: `ecology.amber_drone.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `minecraft:feather` (só morto por jogador)
- `aetheria:eco_amber_drone_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Voa entre as colmeias de âmbar de dia. Só ataca se mexerem na colmeia, e a ferroada envenena. Aceita trigo.
- en_us: Flies between the amber hives by day. It only attacks if the hive is disturbed, and its sting poisons. Takes wheat.

