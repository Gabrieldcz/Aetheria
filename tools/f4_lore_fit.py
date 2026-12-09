#!/usr/bin/env python3
"""Confere se o texto de cada criatura cabe na página do bestiário: 4 linhas de 296 px na fonte do jogo.

    python tools/f4_lore_fit.py [entrada.json ...]

Sem argumentos lê as chaves bestiary.aetheria.lore.* dos dois idiomas. Com arquivos, lê o formato de entrada do
tools/lang_merge.py ({"chave": ["pt", "en"]}) ou o de rascunho por bioma ({"bioma": {"id": ["pt", "en"]}}).
A largura de cada letra é a da fonte padrão do Minecraft (ascii.png): a maioria 5 px mais 1 de espaço.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WIDTH, LINES = 296, 4
NARROW = {'i': 2, 'l': 3, '!': 2, '.': 2, ',': 2, ':': 2, ';': 2, "'": 2, '|': 2, 't': 4, 'I': 4, '[': 4, ']': 4,
          '(': 5, ')': 5, '{': 5, '}': 5, ' ': 4, 'f': 5, 'k': 5, '"': 4, '`': 3, 'í': 3, 'ì': 3, '<': 5, '>': 5, '*': 5}


def px(text):
    return sum(NARROW.get(ch, 6) for ch in text)


def lines(text):
    out, cur = 0, ''
    for word in text.split(' '):
        trial = word if not cur else cur + ' ' + word
        if px(trial) <= WIDTH:
            cur = trial
        else:
            out += 1
            cur = word
    return out + (1 if cur else 0)


def entries(paths):
    if not paths:
        for lang in ('pt_br', 'en_us'):
            data = json.loads((ROOT / f'src/main/resources/assets/aetheria/lang/{lang}.json').read_text(encoding='utf-8'))
            for k, v in data.items():
                if k.startswith('bestiary.aetheria.lore.'):
                    yield f'{lang}:{k[23:]}', v
        return
    for path in paths:
        data = json.loads(Path(path).read_text(encoding='utf-8'))
        for k, v in data.items():
            if isinstance(v, dict):
                for sid, pair in v.items():
                    yield f'pt:{sid}', pair[0]
                    yield f'en:{sid}', pair[1]
            elif k.startswith('bestiary.aetheria.lore.'):
                yield f'pt:{k[23:]}', v[0]
                yield f'en:{k[23:]}', v[1]


def main():
    bad, n = [], 0
    for key, text in entries(sys.argv[1:]):
        n += 1
        count = lines(text)
        if count > LINES:
            bad.append((key, count, text))
    for key, count, text in bad:
        print(f'{key}: {count} linhas — {text}')
    print(f'{n} textos, {len(bad)} passam de {LINES} linhas')
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
