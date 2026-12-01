#!/usr/bin/env python3
"""Builds the shipped word and site lists from downloaded public sources (run: tools/build_lists.py SRC_DIR).

Fetch SRC_DIR first with tools/fetch_lists.sh. Hand-written cores live in tools/lists/*.hand.txt.
Every output file starts with its sources and licences.
"""
import re, sys, pathlib

SRC = pathlib.Path(sys.argv[1]); ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / 'app/src/main/assets'; HAND = ROOT / 'tools/lists'

def lines(p): return [l.strip().lstrip('﻿') for l in (SRC / p).read_text(encoding='utf-8').splitlines()]
def write(rel, header, sections):
    seen, body = set(), []
    for title, items in sections:
        items = [i for i in items if i and i not in seen]; seen.update(items)
        if items: body += ['', f'# --- {title} ({len(items)})'] + items
    (OUT / rel).parent.mkdir(parents=True, exist_ok=True)
    (OUT / rel).write_text('\n'.join(header + body) + '\n', encoding='utf-8')
    print(f'{rel}: {len(seen)} entries')
def hand(name): return [l for l in (HAND / f'{name}.hand.txt').read_text(encoding='utf-8').splitlines() if l.strip() and not l.startswith('#')]

# ---------- words ----------
# LDNOOBW lists are general profanity. Odysseus blocks sexual content only, so insults, slurs, violence and
# words with common innocent meanings are left out (they would block ordinary pages).
EN_DROP = set('''apeshit arsehole ass asshole bastard bastardo bastinado beaner beaners bitch bitches bollocks bullshit butt cialis
clusterfuck coon coons darkie domination fag faggot fecal fuck fuckin fucking fucktards goodpoop goregasm honkey jigaboo jiggaboo
jiggerboo kike mong motherfucker negro neonazi nigga nigger paki pikey poof raghead santorum shit shitblimp shitty slanteye spastic
spic suck sucks swastika towelhead tosser viagra wetback xx eunuch escort dick tit snatch scat rape raping rapist sadism sexuality
sexually mound'''.split()) | {'god damn', 'how to kill', 'how to murder', 'piece of shit', 'nig nog', 'white power', 'huge fat',
 'hot chick', 'tight white', 'tongue in a', 'taste my', 'girl on', 'big black', 'tied up', 'date rape', '🖕', 'fuck buttons'}
en = [w for w in lines('ldnoobw-en.txt') if w and w not in EN_DROP]
write('lists/en_core.txt', [
    '# English. Syntax: word | prefix* | *substring* | two words | !exception',
    '# Sources: Odysseus hand list; LDNOOBW "List of Dirty, Naughty, Obscene and Otherwise Bad Words" (en),',
    '#   https://github.com/LDNOOBW/List-of-Dirty-Naughty-Obscene-and-Otherwise-Bad-Words, CC BY 4.0,',
    f'#   sexual terms only ({len(EN_DROP)} general insults/slurs/ambiguous words removed, see tools/build_lists.py).',
], [('Odysseus hand list', hand('en_core')), ('LDNOOBW en', en)])

# Arabic: drop words that are medical, religious-jurisprudence or everyday terms (they appear on fiqh, health and news pages).
AR_DROP = set('''ثدي شهوة شهوه اغتصاب احتلام خنثي لعق لحس شاذ مبادل جماع لوطي لواط سحاق سحاقية سحاقيه شرج فرج مص تمص بيضان'''.split())
ar = [w for w in lines('ldnoobw-ar.txt') if w and w not in AR_DROP]
write('lists/ar_core.txt', [
    '# Arabic. Syntax as en_core. Matching folds hamza/alef/ta marbuta forms.',
    '# Sources: Odysseus hand list (tools/lists/ar_core.hand.txt); LDNOOBW (ar), CC BY 4.0,',
    f'#   without {len(AR_DROP)} medical, religious or everyday words (see tools/build_lists.py).',
], [('Odysseus hand list', hand('ar_core')), ('LDNOOBW ar', ar)])

# Franco-Arab (Arabizi): no freely licensed lexicon exists, so this list is written by hand.
write('lists/ar_dialect.txt', [
    '# Franco-Arab (Arabizi), stored as written; the tokenizer keeps digits inside words (3, 7, 9...).',
    '# Source: Odysseus hand list (tools/lists/ar_dialect.hand.txt).',
], [('Odysseus hand list', hand('ar_dialect'))])

# ---------- sites ----------
def hosts(p):
    out = []
    for l in lines(p):
        parts = l.split('#')[0].split()
        d = parts[1] if len(parts) >= 2 and parts[0] in ('0.0.0.0', '127.0.0.1') else (parts[0] if len(parts) == 1 else None)
        if d and '.' in d and not re.fullmatch(r'[\d.]+', d): out.append(d.lower().rstrip('.').removeprefix('www.'))
    return sorted(set(out))
SB = 'StevenBlack/hosts, https://github.com/StevenBlack/hosts, MIT licence'
write('sites/adult.txt', ['# Adult websites, one domain per line (covers subdomains).', f'# Source: {SB} (porn extension).'],
      [('StevenBlack porn', hosts('sb-porn.hosts'))])
write('sites/gambling.txt', ['# Gambling websites, one domain per line (covers subdomains).', f'# Source: {SB} (gambling extension).'],
      [('StevenBlack gambling', hosts('sb-gambling.hosts'))])
# Official domains of services the list does not carry.
SOCIAL_ADD = ['quora.com', 'qr.ae', 't.me', 'telegram.me', 'telegram.org', 'telegra.ph', 'threads.com', 'threads.net', 'x.com', 'reddit.com', 'redd.it']
write('sites/social.txt', ['# Social media websites, one domain per line (covers subdomains).', f'# Source: {SB} (social extension),',
       '#   plus official domains of Quora, Telegram and Threads, which that list does not carry.'],
      [('StevenBlack social', hosts('sb-social.hosts')), ('Odysseus additions', SOCIAL_ADD)])
