#!/usr/bin/env python3
"""
Builds app/src/main/assets/english.db — everything the Fluency app
needs, bundled so the app works fully offline.

Sources (download into a data dir, then pass it as the first argument):
  wn.xml        Open English WordNet 2025 (CC BY 4.0)
                https://github.com/globalwordnet/english-wordnet/releases/download/2025-edition/english-wordnet-2025.xml.gz
  cmudict.dict  CMU Pronouncing Dictionary (BSD)
                https://raw.githubusercontent.com/cmusphinx/cmudict/master/cmudict.dict
  freq.txt      FrequencyWords en_50k, OpenSubtitles 2018 (CC BY-SA 4.0)
                https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_50k.txt
  eng.tsv       Tatoeba English sentences (CC BY 2.0 FR)
                https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences.tsv.bz2

  WordNet 3.0 via NLTK (sense frequency counts, used to pick each word's most common meaning)
                pip install nltk && python -m nltk.downloader -d <data-dir>/nltk_data wordnet

Hand-written lessons (idioms, phrasal verbs, grammar, confusables) live in ./content.

Usage: python -I build_english_db.py <data-dir> [<out.db>]   (with nltk installed)
"""
import json
import os
import random
import re
import sqlite3
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = sys.argv[1]
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, "..", "app", "src", "main", "assets", "english.db")

DB_VERSION = 1

# Learning levels by spoken-frequency rank.
LEVELS = [(1, 800, 3000), (2, 3000, 7000), (3, 7000, 14000), (4, 14000, 40000)]

BAD_DEF = re.compile(
    r"\b(obscene|vulgar|offensive|derogatory|disparaging|slur|slang|sexual|genital|"
    r"copulat|intercourse|prostitut|feces|faeces|excrement|urinat|masturbat|penis|vagina|"
    r"breast|buttocks|testicle|semen|orgasm|erotic|porn|homosexual|racist|nigger)\w*", re.I)
BLOCK = set("""
fuck fucking shit bitch bastard damn crap ass arse piss dick cock pussy cunt slut whore
fag faggot retard bloody bugger wank wanker twat prick boob boobs tit tits nude naked sex sexy
horny kinky rape raped rapist drug drugs cocaine heroin kill killer murder suicide
""".split())

# ---------------------------------------------------------------- pronunciation
ARPA = {
    "AA": "ɑ", "AE": "æ", "AH": "ʌ", "AO": "ɔ", "AW": "aʊ", "AY": "aɪ", "B": "b", "CH": "tʃ",
    "D": "d", "DH": "ð", "EH": "ɛ", "ER": "ɝ", "EY": "eɪ", "F": "f", "G": "ɡ", "HH": "h",
    "IH": "ɪ", "IY": "i", "JH": "dʒ", "K": "k", "L": "l", "M": "m", "N": "n", "NG": "ŋ",
    "OW": "oʊ", "OY": "ɔɪ", "P": "p", "R": "ɹ", "S": "s", "SH": "ʃ", "T": "t", "TH": "θ",
    "UH": "ʊ", "UW": "u", "V": "v", "W": "w", "Y": "j", "Z": "z", "ZH": "ʒ",
}


ONSETS = {"pl", "pɹ", "bl", "bɹ", "tɹ", "dɹ", "kl", "kɹ", "ɡl", "ɡɹ", "fl", "fɹ", "θɹ", "ʃɹ",
          "st", "sp", "sk", "sl", "sm", "sn", "sw", "tw", "kw", "pj", "bj", "kj", "fj", "mj", "hj", "nj", "vj"}
VOWELS = set("ɑæʌɔaɛɝeɪioʊuəɚ")


def arpa_to_ipa(phones):
    out = []
    for p in phones:
        m = re.match(r"([A-Z]+)([012])?", p)
        base, stress = m.group(1), m.group(2)
        sym = ARPA.get(base, "")
        if base == "AH" and stress == "0":
            sym = "ə"
        if base == "ER" and stress == "0":
            sym = "ɚ"
        if stress == "1":
            # The stress mark goes before the syllable's onset: the consonants right before
            # the vowel, keeping only a legal onset cluster (so "flap" → ˈflæp, "extra" → ˈɛkstɹə).
            i = len(out)
            while i > 0 and out[i - 1] and out[i - 1][0] not in VOWELS:
                i -= 1
            cons = out[i:]
            if i > 0 and len(cons) >= 2:
                keep = 2 if (cons[-2] + cons[-1]) in ONSETS else 1
                if keep == 2 and len(cons) >= 3 and cons[-3] == "s" and (cons[-2] + cons[-1]) in ONSETS - {"st", "sp", "sk"}:
                    keep = 3 if cons[-2] in "ptk" else 2
                i = len(out) - keep
            if i < len(out):
                out[i] = "ˈ" + out[i]
            else:
                sym = "ˈ" + sym
        out.append(sym)
    return "".join(out)


def load_cmu():
    d = {}
    with open(os.path.join(DATA, "cmudict.dict"), encoding="utf-8") as f:
        for line in f:
            parts = line.split("#")[0].split()
            if not parts:
                continue
            w = parts[0]
            if "(" in w:
                continue
            d[w.lower()] = arpa_to_ipa(parts[1:])
    return d


# ---------------------------------------------------------------- wordnet
POS_NAME = {"n": "noun", "v": "verb", "a": "adjective", "s": "adjective", "r": "adverb"}


def load_wordnet():
    print("parsing wordnet…")
    tree = ET.parse(os.path.join(DATA, "wn.xml"))
    lex = tree.getroot().find("Lexicon")
    entries = []   # dicts: word, pos, ipa_us, ipa_gb, forms, senses[(sense_id, synset_id)]
    synsets = {}
    sense_owner = {}  # sense id -> entry index
    antonym_pairs = []  # (sense id, target sense id)
    for el in lex:
        if el.tag == "LexicalEntry":
            lemma = el.find("Lemma")
            e = {
                "word": lemma.get("writtenForm"),
                "pos": lemma.get("partOfSpeech"),
                "ipa_us": None, "ipa_gb": None, "ipa": None,
                "forms": [f.get("writtenForm") for f in el.findall("Form")],
                "senses": [],
            }
            for p in lemma.findall("Pronunciation"):
                v = p.get("variety")
                if v == "US":
                    e["ipa_us"] = p.text
                elif v == "GB":
                    e["ipa_gb"] = p.text
                elif e["ipa"] is None:
                    e["ipa"] = p.text
            idx = len(entries)
            for s in el.findall("Sense"):
                e["senses"].append((s.get("id"), s.get("synset")))
                sense_owner[s.get("id")] = idx
                for r in s.findall("SenseRelation"):
                    if r.get("relType") == "antonym":
                        antonym_pairs.append((s.get("id"), r.get("target")))
            entries.append(e)
        elif el.tag == "Synset":
            synsets[el.get("id")] = {
                "pos": el.get("partOfSpeech"),
                "def": (el.findtext("Definition") or "").strip(),
                "examples": [x.text.strip() for x in el.findall("Example") if x.text],
                "members": el.get("members", "").split(),
                "lexfile": el.get("lexfile"),
            }
    return entries, synsets, sense_owner, antonym_pairs


# ---------------------------------------------------------------- sense frequency
def load_wn30():
    import nltk
    nltk.data.path.insert(0, os.path.join(DATA, "nltk_data"))
    from nltk.corpus import wordnet as wn30
    wn30.ensure_loaded()
    return wn30


def primary_sense(wn30, word):
    """(pos, definition, examples) of the word's most frequent meaning in WordNet 3.0."""
    lemmas = [l for l in wn30.lemmas(word) if l.name().lower() == word]
    if not lemmas:
        return None
    ok = [l for l in lemmas
          if len(l.synset().definition().split()) >= 3 and word not in l.synset().definition().lower().split()]
    if not ok:
        return None
    best = max(ok, key=lambda l: l.count())
    if best.count() < 2:
        best = ok[0]  # WordNet's own order: nouns, verbs, adjectives, adverbs, most common first
    syn = best.synset()
    return syn.pos(), syn.definition(), syn.examples(), best.count()


def pos_weight(wn30, word):
    w = defaultdict(int)
    for l in wn30.lemmas(word):
        w[l.synset().pos().replace("s", "a")] += l.count() + 1
    return w


# ---------------------------------------------------------------- tatoeba
SENT_OK = re.compile(r"^[A-Za-z0-9 ,.'?!\-\"]+$")
TOKEN = re.compile(r"[A-Za-z']+")


def load_sentences():
    out = []
    seen = set()
    with open(os.path.join(DATA, "eng.tsv"), encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) < 3:
                continue
            s = parts[2].strip().replace("’", "'")
            if not SENT_OK.match(s) or s in seen:
                continue
            words = s.split()
            if not (4 <= len(words) <= 16):
                continue
            if s[0].islower() or s[-1] not in ".?!":
                continue
            low = {t.lower() for t in TOKEN.findall(s)}
            if low & BLOCK:
                continue
            seen.add(s)
            out.append(s)
    return out


# ---------------------------------------------------------------- build
def main():
    random.seed(42)
    cmu = load_cmu()
    wn30 = load_wn30()
    entries, synsets, sense_owner, antonym_pairs = load_wordnet()

    freq = {}
    with open(os.path.join(DATA, "freq.txt"), encoding="utf-8") as f:
        for i, line in enumerate(f, 1):
            w = line.split()[0]
            freq.setdefault(w, i)

    # Merge entries by written form: one dictionary entry per word, senses grouped by pos.
    by_word = {}
    for e in entries:
        key = e["word"]
        w = by_word.setdefault(key, {"word": key, "ipa_us": None, "ipa_gb": None, "ipa": None,
                                     "groups": [], "forms": set()})
        for k in ("ipa_us", "ipa_gb", "ipa"):
            w[k] = w[k] or e[k]
        w["groups"].append(e)
        w["forms"].update(e["forms"])

    words = sorted(by_word.values(), key=lambda w: (w["word"].lower(), w["word"]))
    word_id = {}
    for i, w in enumerate(words, 1):
        w["id"] = i
        word_id[w["word"]] = i

    # Antonyms at word level, per synset.
    ant = defaultdict(set)  # (word, synset) -> antonym words
    sense_synset = {}
    for e in entries:
        for sid, syn in e["senses"]:
            sense_synset[sid] = (e["word"], syn)
    for a, b in antonym_pairs:
        if a in sense_synset and b in sense_synset:
            ant[sense_synset[a]].add(sense_synset[b][0])

    member_word = {}
    for e in entries:
        member_word[f"oewn-{e['word']}-{e['pos']}"] = e["word"]

    if os.path.exists(OUT):
        os.remove(OUT)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    db = sqlite3.connect(OUT)
    c = db.cursor()
    c.executescript("""
        CREATE TABLE meta (k TEXT PRIMARY KEY, v TEXT);
        CREATE TABLE word (id INTEGER PRIMARY KEY, word TEXT NOT NULL, lower TEXT NOT NULL,
                           ipa TEXT, ipa_gb TEXT, rank INTEGER, level INTEGER);
        CREATE TABLE sense (word_id INTEGER, ord INTEGER, pos TEXT, def TEXT, examples TEXT,
                            synonyms TEXT, antonyms TEXT);
        CREATE TABLE form (form TEXT, word_id INTEGER);
        CREATE TABLE learn (word_id INTEGER PRIMARY KEY, level INTEGER, rank INTEGER,
                            pos TEXT, def TEXT, example TEXT, sentences TEXT);
        CREATE TABLE sentence (id INTEGER PRIMARY KEY, text TEXT, words INTEGER, difficulty INTEGER);
        CREATE TABLE idiom (id INTEGER PRIMARY KEY, kind TEXT, phrase TEXT, meaning TEXT, example TEXT);
        CREATE TABLE grammar (id INTEGER PRIMARY KEY, topic TEXT, prompt TEXT, answer TEXT,
                              options TEXT, explain TEXT);
        CREATE TABLE tip (id INTEGER PRIMARY KEY, title TEXT, body TEXT);
    """)

    print("writing dictionary…")
    for w in words:
        word = w["word"]
        low = word.lower()
        ipa_us = (cmu.get(low) if " " not in word else None) or w["ipa_us"] or w["ipa"]
        ipa_gb = w["ipa_gb"]
        rank = freq.get(low) if word == low else None
        c.execute("INSERT INTO word VALUES (?,?,?,?,?,?,NULL)", (w["id"], word, low, ipa_us, ipa_gb, rank))
        ord_ = 0
        weights = pos_weight(wn30, low) if word == low else {}
        w["groups"].sort(key=lambda g: -weights.get(g["pos"].replace("s", "a"), 0))
        for g in w["groups"]:
            for sid, syn in g["senses"]:
                s = synsets.get(syn)
                if not s:
                    continue
                syns = [member_word.get(m) for m in s["members"]]
                syns = [x for x in syns if x and x != word][:6]
                ants = sorted(ant.get((word, syn), ()))[:4]
                c.execute("INSERT INTO sense VALUES (?,?,?,?,?,?,?)", (
                    w["id"], ord_, POS_NAME.get(g["pos"], g["pos"]), s["def"],
                    "\n".join(s["examples"][:3]), ", ".join(syns), ", ".join(ants)))
                ord_ += 1
        for f in w["forms"]:
            c.execute("INSERT INTO form VALUES (?,?)", (f.lower(), w["id"]))
    c.execute("CREATE INDEX word_lower ON word(lower)")
    c.execute("CREATE INDEX sense_word ON sense(word_id, ord)")
    c.execute("CREATE INDEX form_form ON form(form)")

    # ------------------------------------------------ learning list
    print("choosing learning words…")
    lemma_lower = {w["word"]: w for w in words if w["word"] == w["word"].lower()}
    irregular = {}
    for w in words:
        for f in w["forms"]:
            irregular.setdefault(f.lower(), w["word"])

    def base_of(t):
        if t in irregular and irregular[t] != t:
            return irregular[t]
        cands = []
        if t.endswith("ies"):
            cands.append(t[:-3] + "y")
        if t.endswith("es"):
            cands.append(t[:-2])
        if t.endswith("s") and not t.endswith("ss"):
            cands.append(t[:-1])
        if t.endswith("ied"):
            cands.append(t[:-3] + "y")
        if t.endswith("ed"):
            cands += [t[:-2], t[:-1], t[:-3] if len(t) > 4 and t[-3] == t[-4] else None]
        if t.endswith("ing"):
            cands += [t[:-3], t[:-3] + "e", t[:-4] if len(t) > 5 and t[-4] == t[-5] else None]
        for b in cands:
            if b and b in lemma_lower and b != t:
                return b
        return None

    sentences = load_sentences()
    print(f"{len(sentences)} clean sentences")

    learn = []
    for t, r in sorted(freq.items(), key=lambda kv: kv[1]):
        if r < LEVELS[0][1] or r >= LEVELS[-1][2]:
            continue
        if not t.isalpha() or len(t) < 3 or t in BLOCK or t not in lemma_lower:
            continue
        w = lemma_lower[t]
        has_adj = any(g["pos"] in ("a", "s") for g in w["groups"])
        b = base_of(t)
        if b and not has_adj and freq.get(b, 10 ** 9) < r:
            continue
        prim = primary_sense(wn30, t)
        if not prim or prim[3] == 0:
            # No usage data (often a British spelling such as "centre"): fall back to Open
            # English WordNet's first sense of the word's main part of speech.
            prim = None
            for g in w["groups"]:
                for _, syn in g["senses"][:3]:
                    d = synsets[syn]["def"]
                    if len(d.split()) >= 3 and t not in d.lower().split() and not re.search(r"\b[A-Z][a-z]", d):
                        prim = (g["pos"], d, synsets[syn]["examples"], 0)
                        break
                if prim:
                    break
        if not prim:
            continue
        pos, definition, examples, _ = prim
        if BAD_DEF.search(definition) or any(
                BAD_DEF.search(synsets[syn]["def"]) for gg in w["groups"] for _, syn in gg["senses"][:2]):
            continue
        level = next(l for l, lo, hi in LEVELS if lo <= r < hi)
        ex = next((x for x in examples if re.search(rf"\b{re.escape(t)}", x, re.I)), "")
        learn.append({"id": w["id"], "word": t, "level": level, "rank": r,
                      "pos": POS_NAME.get(pos, pos), "def": definition, "example": ex})

    # Natural example sentences from Tatoeba for every learning word.
    by_token = defaultdict(list)
    lw = {l["word"] for l in learn}
    for s in sentences:
        toks = {x.lower() for x in TOKEN.findall(s)}
        for x in toks & lw:
            if len(by_token[x]) < 40:
                by_token[x].append(s)
    for l in learn:
        cands = sorted(by_token.get(l["word"], []), key=lambda s: (abs(len(s.split()) - 8), s))[:3]
        l["sentences"] = "\n".join(cands)
        c.execute("INSERT INTO learn VALUES (?,?,?,?,?,?,?)",
                  (l["id"], l["level"], l["rank"], l["pos"], l["def"], l["example"], l["sentences"]))
        c.execute("UPDATE word SET level=? WHERE id=?", (l["level"], l["id"]))
    counts = defaultdict(int)
    for l in learn:
        counts[l["level"]] += 1
    print("learning words per level:", dict(counts))

    # ------------------------------------------------ practice sentences
    def difficulty(s):
        toks = [x.lower() for x in TOKEN.findall(s)]
        ranks = sorted(freq.get(x, 60000) for x in toks)
        hardest = ranks[-1] if ranks else 0
        n = len(toks)
        if n <= 6 and hardest < 2000:
            return 1
        if n <= 9 and hardest < 5000:
            return 2
        if n <= 12 and hardest < 12000:
            return 3
        return 4

    pool = [s for s in sentences if 4 <= len(s.split()) <= 13]
    random.shuffle(pool)
    buckets = defaultdict(list)
    for s in pool:
        d = difficulty(s)
        if len(buckets[d]) < 3000:
            buckets[d].append(s)
    sid = 0
    for d in sorted(buckets):
        for s in buckets[d]:
            sid += 1
            c.execute("INSERT INTO sentence VALUES (?,?,?,?)", (sid, s, len(s.split()), d))
    print("sentences per difficulty:", {d: len(v) for d, v in buckets.items()})

    # ------------------------------------------------ hand-written lessons
    content = os.path.join(HERE, "content")
    n = 0
    for kind in ("idioms", "phrasal_verbs"):
        with open(os.path.join(content, f"{kind}.json"), encoding="utf-8") as f:
            for item in json.load(f):
                n += 1
                c.execute("INSERT INTO idiom VALUES (?,?,?,?,?)",
                          (n, "idiom" if kind == "idioms" else "phrasal", item["phrase"], item["meaning"], item["example"]))
    n = 0
    for name in ("grammar", "confusables"):
        with open(os.path.join(content, f"{name}.json"), encoding="utf-8") as f:
            for item in json.load(f):
                n += 1
                assert item["answer"] in item["options"], item
                assert "___" in item["prompt"], item
                c.execute("INSERT INTO grammar VALUES (?,?,?,?,?,?)",
                          (n, item.get("topic", "Confusing words" if name == "confusables" else "Grammar"),
                           item["prompt"], item["answer"], json.dumps(item["options"]), item["explain"]))
    with open(os.path.join(content, "tips.json"), encoding="utf-8") as f:
        for i, item in enumerate(json.load(f), 1):
            c.execute("INSERT INTO tip VALUES (?,?,?)", (i, item["title"], item["body"]))

    c.execute("INSERT INTO meta VALUES ('version', ?)", (str(DB_VERSION),))
    db.commit()
    c.execute("VACUUM")
    db.close()
    print("wrote", OUT, os.path.getsize(OUT) // 1024, "KB")


if __name__ == "__main__":
    main()
