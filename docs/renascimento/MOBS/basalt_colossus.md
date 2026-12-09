# Colosso de Basalto / Basalt Colossus (`basalt_colossus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `quake`; **movimento:** chão
- **Corpo:** 1.9 × 3.8 blocos, escala do modelo 1.03
- **Vida** 260, **dano** 4, **velocidade** 0.28
- **Origem:** Aetheria (MIT)

## Nota visual

- Ainda sem nota: precisa da folha de fotos da família.

## Modelo e textura

- 12 ossos, 34 cubos; caixa do modelo 49 × 59 × 21 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/basalt_colossus.png`, 256×256; ≈15 texels por bloco (vanilla: 16)

## Animações

- Corpo inteiro animado à mão por `ChampionAnimations` (os ciclos do JSON não são lidos)
- Golpes: slam, slash_r (preparo 16 ticks, alcance 0.83, avanço 0.31, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Guardião territorial; Atividade contínua; meio: land
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- **nenhum bioma** lista esta espécie

## Sons

- ambient: `ecology.basalt_colossus.ambient` (3 arquivos)
- hurt: `ecology.basalt_colossus.hurt` (3 arquivos)
- death: `ecology.basalt_colossus.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- tabela vazia

## Bestiário

- pt_br: **sem texto próprio** (só os rótulos de ecologia e atividade)
- en_us: **sem texto próprio**

