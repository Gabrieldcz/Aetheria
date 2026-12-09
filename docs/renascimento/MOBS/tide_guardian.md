# Guardião da Maré / Warden of the Tide (`tide_guardian`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `bite`; **movimento:** chão
- **Corpo:** 1.9 × 2.7 blocos, escala do modelo 0.81
- **Vida** 240, **dano** 4, **velocidade** 0.26
- **Origem:** Aetheria (MIT)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-beach.png (rodada f4fam1, retrato do bestiário a passo cheio)

## Modelo e textura

- 21 ossos, 53 cubos; caixa do modelo 39 × 53 × 40 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tide_guardian.png`, 256×256; ≈20 texels por bloco (vanilla: 16)

## Animações

- Corpo inteiro animado à mão por `ChampionAnimations` (os ciclos do JSON não são lidos)
- Golpes: slash_r, bite (preparo 16 ticks, alcance 0.83, avanço 0.81, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador de emboscada; Atividade contínua; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- No santuário do campeão (evento do mundo), não em bioma

## Sons

- ambient: `ecology.tide_guardian.ambient` (3 arquivos)
- hurt: `ecology.tide_guardian.hurt` (3 arquivos)
- death: `ecology.tide_guardian.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- tabela vazia

## Bestiário

- pt_br: Casco, coral e uma pinça que não solta. De lado, com as barbatanas abertas: a onda vem em linha e arrasta. Erguido, com os braços no ar: gêiseres sob os seus pés. Não fique parado.
- en_us: Shell, coral and a claw that does not let go. Side on, fins spread: the wave comes down a lane and drags. Reared up, both arms raised: geysers under your feet. Do not stand still.

