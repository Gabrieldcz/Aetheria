# Tigre / Tiger (`tiger`)

> Gerado por `tools/f4_mob_cards.py`. O que vem de olhar o jogo está em `notas.json`.

## Visão geral

- **Papel:** hostil; **habilidade:** `claw`; **movimento:** chão
- **Corpo:** 1.1 × 1.1 blocos, escala do modelo 0.73
- **Vida** 42, **dano** 4, **velocidade** 0.26
- **Origem:** Alex’s Mobs (LGPL-3.0-only)

## Nota visual

- **Nota:** 4/5
- **Visto nas fotos:** galope com as patas alternando e o corpo quase sem rolar; a forma lê bem a passo cheio; a mordida recua e lança a cabeça até o alvo
- **Evidência:** docs/qa-attempts/f12/view-f4fix1-s10102026 (rodada f4fix1, depois das correções); mordida: docs/renascimento/f4/golpes-tigre-moscardo-1.png (f4strike1)

## Modelo e textura

- 12 ossos, 13 cubos; caixa do modelo 11 × 24 × 36 px
- Textura `src/main/resources/assets/aetheria/textures/entity/fantasy/tiger.png`, 64×64; ≈22 texels por bloco (vanilla: 16)

## Animações

- Ciclos: 18 próprios, 0 gerados (`tools/generate_fantasy_gaits.py`); acionados por idle, walk
- Clipes: leap, paw_l, paw_r, tail_flick
- Poses de estado: rest
- Golpes: clip:paw_r@8, clip:paw_l@8, bite (preparo 10 ticks, alcance 0.86, avanço 0.35, clipe `—`)
- Dano sofrido e morte: o tranco e a queda comuns de `FantasyRenderers`.

## Ecologia

- Predador; Ativo à noite; meio: land
- Bando de 1 a 2, peso de nascimento 5
- Não aceita comida
- Anfíbio: não; imune a fogo: não

## Onde nasce

- `aetheria:bosque_da_serpente`, `aetheria:selva_esmeralda`, `minecraft:bamboo_jungle`, `minecraft:jungle`, `minecraft:sparse_jungle`

## Sons

- ambient: `ecology.tiger.ambient` (4 arquivos)
- hurt: `ecology.tiger.hurt` (3 arquivos)
- death: `ecology.tiger.death` (3 arquivos)
- Golpe: sons comuns de golpe da F3 (`creature_*`); passos: os do bloco pisado.

## Loot

- `aetheria:eco_tiger_reagent` 1–2 (só morto por jogador)

## Bestiário

- pt_br: Caça à noite na selva, rápido e silencioso. Golpeia com as duas patas e morde. Andar de lado não escapa dele: só correndo você foge de parte dos golpes.
- en_us: Hunts the jungle at night, fast and silent. It strikes with both paws and bites. Stepping sideways won't save you: only sprinting dodges some of its blows.

