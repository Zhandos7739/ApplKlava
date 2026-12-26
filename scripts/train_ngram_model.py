#!/usr/bin/env python3
"""Train compact JSON unigram/bigram/trigram models from public-domain text."""
from __future__ import annotations

import json
import re
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path("/workspace")
ASSETS = ROOT / "android/app/src/main/assets"
EN_CORPUS = Path("/tmp/pd-en/corpus/gutenberg-four-books-running-text.txt")
EN_ENABLE = Path("/tmp/pd-en/wordlists/enable2k.txt")
EN_12DICTS = Path("/tmp/pd-en/wordlists/12dicts/American/2of12.txt")
RU_ACCEPTED = Path("/tmp/pd-ru/accepted")

WORD_RE = re.compile(r"[A-Za-zА-Яа-яЁё]+(?:['’-][A-Za-zА-Яа-яЁё]+)*")
PG_START = re.compile(r"\*\*\*\s*START OF (THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*", re.I)
PG_END = re.compile(r"\*\*\*\s*END OF (THE|THIS) PROJECT GUTENBERG EBOOK.*", re.I | re.S)

# Keep the APK small. Counts are stored only in memory; the asset keeps ranked words.
UNIGRAM_CAP = 7000
BIGRAM_CONTEXT_CAP = 5000
TRIGRAM_CONTEXT_CAP = 4000
NEXT_PER_CONTEXT = 5
MIN_BIGRAM = 2
MIN_TRIGRAM = 2


def fold(word: str) -> str:
    return word.replace("ё", "е").replace("Ё", "е")


def load_list(path: Path) -> set[str]:
    words = set()
    if not path.exists():
        return words
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        w = line.strip().lower()
        if not w or w.startswith("#"):
            continue
        # 12dicts marks some entries with a trailing marker.
        w = w.split()[0]
        words.add(w)
        words.add(fold(w))
    return words


def strip_gutenberg(text: str) -> str:
    m = PG_START.search(text)
    if m:
        text = text[m.end():]
    m = PG_END.search(text)
    if m:
        text = text[: m.start()]
    return text


def strip_wikisource_header(text: str) -> str:
    if text.startswith("SOURCE:"):
        parts = text.split("\n\n", 1)
        if len(parts) == 2:
            return parts[1]
    return text


def tokenize(text: str) -> list[str]:
    out = []
    for raw in WORD_RE.findall(text):
        w = raw.lower().replace("’", "'")
        if w:
            out.append(w)
    return out


def known_token(word: str, allowed: set[str]) -> bool:
    return word in allowed or fold(word) in allowed


def collect_english_allowed() -> set[str]:
    allowed = set()
    allowed |= load_list(ASSETS / "forms_en.txt")
    allowed |= load_list(ASSETS / "lexicon_en.txt")
    # Confirmed public-domain spelling lists. Used only to recognise a token
    # as a real word. Suggestions still have to be in the app lists.
    enable = load_list(EN_ENABLE)
    twelve = load_list(EN_12DICTS)
    allowed |= enable
    allowed |= twelve
    return allowed


def collect_russian_allowed() -> set[str]:
    allowed = set()
    allowed |= load_list(ASSETS / "forms_ru.txt")
    allowed |= load_list(ASSETS / "lexicon_ru.txt")
    return allowed


def app_suggestable(word: str, forms: set[str], lexicon: set[str]) -> bool:
    return word in forms or fold(word) in forms or word in lexicon or fold(word) in lexicon


def train(tokens: list[str], allowed: set[str], forms: set[str], lexicon: set[str]):
    uni = Counter()
    bi = defaultdict(Counter)
    tri = defaultdict(Counter)
    kept = []
    for tok in tokens:
        if known_token(tok, allowed):
            kept.append(tok)
        else:
            kept.append(None)
    prev2 = prev1 = None
    for tok in kept:
        if tok is None:
            prev2 = prev1 = None
            continue
        uni[tok] += 1
        if prev1 is not None:
            bi[prev1][tok] += 1
        if prev2 is not None and prev1 is not None:
            tri[prev2 + " " + prev1][tok] += 1
        prev2, prev1 = prev1, tok
    return uni, bi, tri


def rank_next(counter: Counter, min_count: int, forms: set[str], lexicon: set[str]) -> list[list]:
    rows = []
    for word, count in counter.most_common():
        if count < min_count:
            break
        if not app_suggestable(word, forms, lexicon):
            continue
        rows.append([word, int(count)])
        if len(rows) >= NEXT_PER_CONTEXT:
            break
    return rows


def pack(lang: str, uni: Counter, bi, tri, forms: set[str], lexicon: set[str]) -> dict:
    unigrams = []
    for word, count in uni.most_common():
        if not app_suggestable(word, forms, lexicon):
            continue
        unigrams.append([word, int(count)])
        if len(unigrams) >= UNIGRAM_CAP:
            break

    def context_rank(item):
        counter = item[1]
        return (max(counter.values()) if counter else 0, sum(counter.values()))

    bigrams = {}
    ranked_bi = sorted(bi.items(), key=context_rank, reverse=True)
    for ctx, counter in ranked_bi:
        if not app_suggestable(ctx, forms, lexicon):
            continue
        rows = rank_next(counter, MIN_BIGRAM, forms, lexicon)
        if rows:
            bigrams[ctx] = rows
        if len(bigrams) >= BIGRAM_CONTEXT_CAP:
            break

    trigrams = {}
    ranked_tri = sorted(tri.items(), key=context_rank, reverse=True)
    for ctx, counter in ranked_tri:
        left, _, right = ctx.partition(" ")
        if not app_suggestable(left, forms, lexicon) or not app_suggestable(right, forms, lexicon):
            continue
        rows = rank_next(counter, MIN_TRIGRAM, forms, lexicon)
        if rows:
            trigrams[ctx] = rows
        if len(trigrams) >= TRIGRAM_CONTEXT_CAP:
            break

    return {
        "version": 1,
        "lang": lang,
        "unigrams": unigrams,
        "bigrams": bigrams,
        "trigrams": trigrams,
    }


def strip_rachinsky_preface(text: str) -> str:
    """Drop the 2003 editorial note; keep the 1899 problem text."""
    marker = "1. В течение февраля"
    idx = text.find(marker)
    return text[idx:] if idx >= 0 else text


def russian_texts() -> list[tuple[str, str]]:
    texts = []
    wiki = RU_ACCEPTED / "wikisource"
    guten = RU_ACCEPTED / "gutenberg"
    if wiki.exists():
        for path in sorted(wiki.glob("*.txt")):
            texts.append((str(path), path.read_text(encoding="utf-8", errors="replace")))
    if guten.exists():
        for path in sorted(guten.glob("*.txt")):
            raw = path.read_text(encoding="utf-8", errors="replace")
            raw = strip_gutenberg(raw)
            if "rachinsky" in path.name:
                raw = strip_rachinsky_preface(raw)
            texts.append((str(path), raw))
    return texts


def write_model(path: Path, model: dict) -> None:
    path.write_text(json.dumps(model, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"wrote {path} bytes={path.stat().st_size} "
          f"unigrams={len(model['unigrams'])} bigrams={len(model['bigrams'])} trigrams={len(model['trigrams'])}")


def main() -> None:
    if not EN_CORPUS.exists():
        raise SystemExit(f"missing English corpus {EN_CORPUS}")
    ru_sources = russian_texts()
    if not ru_sources:
        raise SystemExit("no Russian public-domain running text found")

    en_forms = load_list(ASSETS / "forms_en.txt")
    en_lex = load_list(ASSETS / "lexicon_en.txt")
    ru_forms = load_list(ASSETS / "forms_ru.txt")
    ru_lex = load_list(ASSETS / "lexicon_ru.txt")

    en_allowed = collect_english_allowed()
    ru_allowed = collect_russian_allowed()

    en_tokens = tokenize(EN_CORPUS.read_text(encoding="utf-8", errors="replace"))
    ru_tokens = []
    for src, text in ru_sources:
        toks = tokenize(text)
        ru_tokens.extend(toks)
        print(f"RU source {src} tokens={len(toks)}")

    print(f"EN tokens={len(en_tokens)} RU tokens={len(ru_tokens)} RU sources={len(ru_sources)}")
    en_uni, en_bi, en_tri = train(en_tokens, en_allowed, en_forms, en_lex)
    ru_uni, ru_bi, ru_tri = train(ru_tokens, ru_allowed, ru_forms, ru_lex)
    en_model = pack("en", en_uni, en_bi, en_tri, en_forms, en_lex)
    ru_model = pack("ru", ru_uni, ru_bi, ru_tri, ru_forms, ru_lex)
    write_model(ASSETS / "ngram_en.json", en_model)
    write_model(ASSETS / "ngram_ru.json", ru_model)

    def show(model, ctx):
        bi = model["bigrams"].get(ctx, [])
        print(f"  {model['lang']} after {ctx!r}: {bi[:5]}")

    print("examples:")
    show(en_model, "how")
    show(en_model, "thank")
    print("  en after 'how are':", en_model["trigrams"].get("how are", [])[:5])
    show(ru_model, "как")
    show(ru_model, "я")
    print("  ru after 'я не':", ru_model["trigrams"].get("я не", [])[:5])


if __name__ == "__main__":
    main()
