# Senhor do Vendaval / Lord of the Gale (`gale_lord`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `gust`; **movimento:** voo
- **Corpo:** 1.6 × 3.4 blocos, escala do modelo 0.92
- **Vida** 200, **dano** 4, **velocidade** 0.22
- **Origem:** Aetheria (MIT)

## Nota visual

- Ainda sem nota: precisa da folha de fotos da família.

## Modelo e textura

- 22 ossos, 48 cubos; caixa do modelo 31 × 59 × 28 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/gale_lord.png`, 256×256; ≈17 texels por bloco (vanilla: 16)

## Animações

- Corpo inteiro animado à mão por `ChampionAnimations` (os ciclos do JSON não são lidos)
- Golpes: slash_r, slash_l (preparo 16 ticks, alcance 0.83, avanço 0.69, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Criatura mágica; Atividade contínua; meio: air
- Bando de 1 a 1, peso de nascimento 1
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- **nenhum bioma** lista esta espécie

## Sons

- ambient: `ecology.gale_lord.ambient` (3 arquivos)
- hurt: `ecology.gale_lord.hurt` (3 arquivos)
- death: `ecology.gale_lord.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- tabela vazia

## Bestiário

- pt_br: **sem texto próprio** (só os rótulos de ecologia e atividade)
- en_us: **sem texto próprio**

