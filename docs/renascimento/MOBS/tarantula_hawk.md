# Vespa-caçadora / Tarantula Hawk (`tarantula_hawk`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `sting`; **movimento:** voo
- **Corpo:** 0.75 × 0.8 blocos, escala do modelo 0.62
- **Vida** 16, **dano** 4, **velocidade** 0.22
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-desert.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 17 ossos, 16 cubos; caixa do modelo 44 × 21 × 38 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tarantula_hawk.png`, 128×128; ≈26 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 0 próprios, 10 gerados (`tools/generate_fantasy_gaits.py`); acionados por fly, walk
- Clipes: nenhum
- Poses de estado: fly, rest
- Golpes: sting, dive (preparo 7 ticks, alcance 0.83, avanço 0.47, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Caçador noturno; Ativo à noite; meio: air
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:desfiladeiro_rubro`, `aetheria:dunas_de_ossos`, `minecraft:badlands`, `minecraft:desert`, `minecraft:eroded_badlands`, `minecraft:wooded_badlands`

## Sons

- ambient: `ecology.tarantula_hawk.ambient` (3 arquivos)
- hurt: `ecology.tarantula_hawk.hurt` (2 arquivos)
- death: `ecology.tarantula_hawk.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_tarantula_hawk_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Vespa enorme que caça à noite. A ferroada envenena: afaste-se e deixe o veneno passar.
- en_us: A huge wasp that hunts at night. Its sting poisons: back off and let the venom wear off.

