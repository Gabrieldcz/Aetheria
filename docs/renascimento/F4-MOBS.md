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
