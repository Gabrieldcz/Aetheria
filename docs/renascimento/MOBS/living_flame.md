# Chama Viva / Living Flame (`living_flame`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `fire`; **movimento:** chão
- **Corpo:** 1.5 × 3.2 blocos, escala do modelo 0.97
- **Vida** 240, **dano** 4, **velocidade** 0.26
- **Origem:** Aetheria (MIT)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-nether.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 18 ossos, 44 cubos; caixa do modelo 26 × 53 × 14 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/living_flame.png`, 256×256; ≈17 texels por bloco (vanilla: 16)

## Animações

- Corpo inteiro animado à mão por `ChampionAnimations` (os ciclos do JSON não são lidos)
- Golpes: slash_r, slash_l (preparo 16 ticks, alcance 0.83, avanço 0.45, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: sim

## Onde nasce

- No santuário do campeão (evento do mundo), não em bioma

## Sons

- ambient: `ecology.living_flame.ambient` (3 arquivos)
- hurt: `ecology.living_flame.hurt` (3 arquivos)
- death: `ecology.living_flame.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- tabela vazia

## Bestiário

- pt_br: Fogo que aprendeu a andar. Quando afunda nas próprias brasas, o chão sob você vai entrar em erupção. Quando se inclina para trás e incha, saia da frente: a labareda corre em linha reta.
- en_us: Fire that learned to walk. When it sinks into its own embers, the ground under you is about to erupt. When it leans back and swells, step aside: the blaze runs in a straight line.

