# Gorila / Gorilla (`gorilla`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `guard`; **movimento:** chão
- **Corpo:** 1.25 × 1.8 blocos, escala do modelo 0.96
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-jungle.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 10 ossos, 11 cubos; caixa do modelo 18 × 30 × 25 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/gorilla.png`, 128×128; ≈17 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 5 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por walk
- Clipes: attack, breakblock_l, breakblock_r, poundchest
- Poses de estado: nenhuma
- Golpes: slam, slash_r (preparo 10 ticks, alcance 0.84, avanço 0.35, clipe `attack`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Forrageador; Ativo de dia; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:wheat_seeds`
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`

## Sons

- ambient: `ecology.gorilla.ambient` (4 arquivos)
- hurt: `ecology.gorilla.hurt` (3 arquivos)
- death: `ecology.gorilla.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_gorilla_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Grande e calmo, protege o seu bando. Se provocado, bate com os dois braços. Aceita sementes.
- en_us: Big and calm, it protects its troop. Provoked, it pounds with both arms. Takes seeds.

