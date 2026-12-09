# Colosso de Basalto / Basalt Colossus (`basalt_colossus`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `quake`; **movimento:** chão
- **Corpo:** 1.9 × 3.8 blocos, escala do modelo 1.03
- **Vida** 260, **dano** 4, **velocidade** 0.28
- **Origem:** Aetheria (MIT)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** silhueta clara, textura coerente, modelo inteiro no retrato
- **Evidência:** docs/renascimento/f4/familia-mountain.png (rodada f4fam1, retrato do bestiário a passo cheio)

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

- No santuário do campeão (evento do mundo), não em bioma

## Sons

- ambient: `ecology.basalt_colossus.ambient` (3 arquivos)
- hurt: `ecology.basalt_colossus.hurt` (3 arquivos)
- death: `ecology.basalt_colossus.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- tabela vazia

## Bestiário

- pt_br: Um monte de basalto que se levantou. Os dois punhos no alto: o chão em volta dele vai saltar, saia do círculo. A mão aberta para você: pedra sobe aos seus pés; ande antes que ela feche.
- en_us: A hill of basalt that stood up. Both fists raised: the ground around it will heave, leave the circle. An open hand toward you: stone rises at your feet; move before it closes.

