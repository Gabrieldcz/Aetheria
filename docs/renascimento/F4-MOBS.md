# F4 — Todos os mobs, um por um

Frente 4 da Rodada Renascimento. Queixa do dono: "mob por mob", "modelo por modelo", "aparência de tudo".

## Fichas

Uma ficha por criatura do catálogo em `docs/renascimento/MOBS/<id>.md`, com o índice em `MOBS/README.md`. Gerador: `tools/f4_mob_cards.py`. Tudo o que vem dos dados é lido dos dados; a nota visual e o que se viu nas fotos ficam em `MOBS/notas.json`, escrito à mão depois de olhar as folhas.

O que as fichas mostraram logo de cara:

- **Nenhuma das 114 criaturas comuns tinha texto próprio no bestiário**, só os rótulos de ecologia e atividade. Os 4 campeões já tinham.
- 107 andam com ciclos dirigidos pelo passo ou pelo voo (depois da parte 1); 11 se mexem por código próprio (4 campeões e 7 corpos especiais: água-viva, vigia, polvo, cascavel, saltador, flor alada, serpente).
- Os 4 campeões não aparecem em nenhum bioma: nascem nos santuários deles.

## Pendências herdadas da F3

### Mímico Gelatinoso contra quem anda

Na F3 ele foi "nunca" na fase andando (0 de 3 feitiços). Rodei a mesma fase 4 vezes só com ele, e 2 vezes com o Enderiófago (outro conjurador arcano) para comparar (`f4-mimico-1`, números em `dados/f4-mimico.txt`):

| Rodada | Feitiços | Feriu |
|---|---|---|
| Mímico 1 | 3 | 2 vezes |
| Mímico 2 | 3 | 2 vezes |
| Mímico 3 | 3 | **0** |
| Mímico 4 | 3 | 2 vezes |
| Enderiófago 1 | 3 | 1 vez |
| Enderiófago 2 | 3 | 1 vez |

O Mímico acerta quem anda tanto quanto os outros conjuradores (6 de 12 contra 2 de 6). A rodada sem acerto depende de como o vai-e-vem do jogador cai em relação ao tempo dos feitiços, e é exatamente a variação que o teste quer: andando, às vezes pega, às vezes não. **Resolvido sem mudar o mob.**

### Tigre contra quem anda: decisão

Na F3 o Tigre acertou 10 de 10 golpes em quem anda de lado, e ficou para decidir se é o que se quer. A arena ganhou a fase **sprint** (o mesmo vai-e-vem na velocidade de corrida, 5,5 blocos por segundo) e rodei o Tigre duas vezes ao lado de outros caçadores (`f4-tigre-1`, números em `dados/f4-tigre.txt`):

| Mob | Andando: golpes que pegaram | Correndo: golpes que pegaram |
|---|---|---|
| Tigre (2 rodadas iguais) | 10 de 10 | **7 de 14** |
| Leopardo-das-neves | 7 de 9 | 3 de 11 |
| Dragão-de-komodo | 10 de 14 | 13 de 14 |
| Carniçal das Criptas | 5 de 7 | 3 de 10 |
| Fera da Geada (feitiço) | 3 feridas | 1 ferida |

**Decisão: o Tigre fica como está.** Andar não escapa dele, correr escapa de metade dos golpes. A velocidade dele é a mesma do Leopardo (0,26); a diferença provável é o corpo mais largo (1,1 contra 0,9 bloco), que encurta a distância até o alcance e alonga o avanço do golpe (`Tactics.lunge` cresce com a largura). É a regra que a F3 fixou para os feitiços ("andando é pego, correndo ainda escapa") aplicada a um bicho de corpo. O texto do bestiário diz isso ao jogador.

Achado de passagem: o **Dragão-de-komodo pega quem corre quase sempre** (13 de 14), mais do que quem anda. O alcance dele, medido no modelo, é 1,66 bloco, o dobro do Tigre (0,86). Fica anotado para a revisão de alcance da F16; não mexi, porque é o que o modelo mostra.

## Fechamento (09/12)

Os três que ainda estavam abaixo de 4 e a mordida do Tigre, todos conferidos em foto:

- **Troll Musgoso:** o duotone agora estica o contraste da textura licenciada (faixa de 5% a 95% do brilho) e usa uma paleta mais clara. O brilho médio foi de 56 para 113 e a forma passou a ler no retrato.
- **Vrontossauro:** o alargamento tinha levado as pernas para fora do corpo. Elas voltaram para baixo dele, a cabeça vai erguida e o passo é curto (lista `HEAVY`). O gerador de passo balançava a primeira perna da raiz como se fosse o corpo; corrigido.
- **Moscardo Distorcido:** alcance 1,4 e avanço 0,1. O punho chega ao boneco e o corpo fica fora (`golpes-moscardo-2.png`).
- **Tigre:** sem pescoço, a mordida recua a cabeça e depois a lança até o alvo (`golpes-tigre-moscardo-1.png`).

Resultado: 118 de 118 criaturas com nota 4. O tubarão-cobra passou duas vezes seguidas no tanque à noite.
