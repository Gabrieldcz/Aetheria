# Javali Cinéreo / Tusklin (`tusklin`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** neutro; **habilidade:** `ram`; **movimento:** chão
- **Corpo:** 1.2 × 1.35 blocos, escala do modelo 0.64
- **Vida** 22, **dano** 3, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 14 ossos, 16 cubos; caixa do modelo 20 × 34 × 57 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tusklin.png`, 128×128; ≈25 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 11 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: buck, fling, gore_l, gore_r, rut
- Poses de estado: nenhuma
- Golpes: ram (preparo 10 ticks, alcance 1.42, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Herbívoro; Atividade contínua; meio: land
- Bando de 1 a 2, peso de nascimento 8 (um quarto disso para não hostis)
- Comida: `minecraft:warped_fungus`
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- `minecraft:basalt_deltas`, `minecraft:crimson_forest`, `minecraft:nether_wastes`

## Sons

- ambient: `ecology.tusklin.ambient` (4 arquivos)
- hurt: `ecology.tusklin.hurt` (2 arquivos)
- death: `ecology.tusklin.death` (2 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_tusklin_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Javali de presas grandes do Nether. Se provocado, dá cabeçadas fortes. Aceita fungos distorcidos.
- en_us: A big-tusked boar of the Nether. Provoked, it rams hard. Takes warped fungus.

