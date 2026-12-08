#!/usr/bin/env python3
"""Inventaire des textes que le jeu affiche encore en anglais avec le pack.

Compare la vanilla et le pack, fichier par fichier, sur ce que le pack sait
traduire :
- règles (data/campaign/rules.csv, rules/*.csv) : lignes vanilla avec du
  texte (text ou options) et absentes du fichier du pack ;
- data/i18n/*.csv : cellules vanilla des colonnes traduites par le pack,
  sans traduction (ligne absente ou cellule vide) ;
- data/world/factions/*.faction : noms, articles, grades, postes et noms de
  flottes de la vanilla absents du pack ;
- data/config/planets.json et custom_entities.json : noms absents du pack ;
- data/strings/strings.json et tooltips.json : valeurs absentes du pack ou
  identiques à la vanilla ;
- data/missions/*/descriptor.json : titres (le pack ne les traduit pas encore).

Ignorés : les textes sans mot à traduire (variables, nombres, ponctuation),
les marqueurs internes (« <Tooltip created in script> », lignes en #, mot seul
en minuscules comme « unlocked ») et les menus de développement des règles
(id ou trigger en DEV/dev, conditions en DevMode), que le joueur ne voit pas.

Les noms gardés en anglais selon le glossaire (classes de vaisseaux, armes…)
et les mots identiques en français (« Population », « Pause ») apparaissent
aussi : le zéro vanilla interdit de les livrer à l'identique, l'inventaire ne
peut pas les distinguer d'un oubli.

Usage : python tools/find_untranslated.py --vanilla D:/.../starsector-core
          [--details] [--csv FICHIER]
  --details : liste les clés concernées sous chaque fichier ;
  --csv     : écrit fichier,cle,champ,anglais pour préparer les traductions.
Code de sortie : toujours 0 (inventaire, pas contrôle).
"""
from __future__ import annotations

import csv
import glob
import os
import re
import sys

from check_zero_vanilla import (ENTITE_CHAMPS, I18N_CLE_COMPOSITE, I18N_KEYS, I18N_SOURCE, feuilles,
                                json_starsector, lignes_csv, lire, valeurs_nues)

MOT = re.compile(r"[A-Za-z]{3,}")
BALISES = re.compile(r"\$[A-Za-z_][\w.]*|%[-#+0,(]*\d*(?:\.\d+)?[sdf]|\{\{|\}\}")
ORDRE = re.compile(r"-?\d+(?:\.\d+)?")
MARQUEUR = re.compile(r"\s*(?:#.*|<[^<>]*>|[a-z]+)\s*", re.S)
# Menus de développement : DEV, dev, test… mais pas develop, devastate, devout, device, Eventide Visit…
DEV = re.compile(r"(?-i:DEV)|dev(?!elop|ast|out|il|ice|ot|our|iat|is)|test(?:menu|setting)", re.I)
LIBELLES_FACTION = ("displayName", "displayNameWithArticle", "displayNameLong", "displayNameLongWithArticle",
                    "personNamePrefix", "entityNamePrefix")


def a_traduire(texte) -> bool:
    return isinstance(texte, str) and not MARQUEUR.fullmatch(texte) and bool(MOT.search(BALISES.sub(" ", texte)))


def ligne_dev(r: dict) -> bool:
    return bool(DEV.search(f"{r.get('id') or ''} {r.get('trigger') or ''}")
                or re.search("devmode", r.get("conditions") or "", re.I))


def textes_options(options: str) -> str:
    """Les textes affichés des options, sans ordre ni id."""
    res = []
    for ligne in (options or "").replace("\r\n", "\n").split("\n"):
        ligne = ligne.strip()
        if not ligne or ligne.startswith("#"):
            continue
        parties = ligne.split(":")
        debut = 2 if len(parties) >= 3 and ORDRE.fullmatch(parties[0].strip()) else 1
        res.append(":".join(parties[debut:]))
    return "\n".join(res)


def lire_json(chemin: str, nues: bool = False):
    if not os.path.exists(chemin):
        return {}
    t = lire(chemin)
    return json_starsector(valeurs_nues(t) if nues else t)


def regles(racine: str, vanilla: str):
    for vp in sorted(glob.glob(os.path.join(vanilla, "data", "campaign", "rules.csv"))
                     + glob.glob(os.path.join(vanilla, "data", "campaign", "rules", "*.csv"))):
        rel = os.path.relpath(vp, vanilla).replace("\\", "/")
        pp = os.path.join(racine, rel)
        pack = {(r.get("id") or "").strip() for r in lignes_csv(pp)[1]} if os.path.exists(pp) else set()
        for r in lignes_csv(vp)[1]:
            k = (r.get("id") or "").strip()
            if not k or k.startswith("#") or k in pack or ligne_dev(r):
                continue
            texte = "\n".join(t for t in (r.get("text") or "", textes_options(r.get("options"))) if t.strip())
            if a_traduire(texte):
                yield rel, k, "text/options", texte


def i18n(racine: str, vanilla: str):
    for base, source in sorted(I18N_SOURCE.items()):
        pp = os.path.join(racine, "data", "i18n", base)
        if not os.path.exists(pp):
            continue
        colonnes, lignes = lignes_csv(pp)
        cles = I18N_CLE_COMPOSITE.get(base) or tuple(c for c in colonnes if c in I18N_KEYS)[:1]
        textes = [c for c in colonnes if c not in cles]

        def cle_de(r):
            return tuple((r.get(c) or "").strip() for c in cles)

        pack = {cle_de(r): r for r in lignes}
        for r in lignes_csv(os.path.join(vanilla, source))[1]:
            k = cle_de(r)
            if not k[0] or k[0].startswith("#"):
                continue
            for c in textes:
                if a_traduire(r.get(c)) and not (pack.get(k, {}).get(c) or "").strip():
                    yield f"data/i18n/{base}", "|".join(k), c, r[c]


def factions(racine: str, vanilla: str):
    for vp in sorted(glob.glob(os.path.join(vanilla, "data", "world", "factions", "*.faction"))):
        rel = os.path.relpath(vp, vanilla).replace("\\", "/")
        try:
            van, pack = lire_json(vp, nues=True), lire_json(os.path.join(racine, rel))
        except ValueError:
            continue
        pack = dict(feuilles(pack))
        affiches = {k: van[k] for k in LIBELLES_FACTION if k in van}
        affiches["fleetTypeNames"] = van.get("fleetTypeNames") or {}
        affiches["ranks"] = {g: {r: {"name": v["name"]} for r, v in (van.get("ranks", {}).get(g) or {}).items()
                                 if isinstance(v, dict) and "name" in v} for g in ("ranks", "posts")}
        for cle, val in feuilles(affiches):
            if a_traduire(val) and cle not in pack:
                yield rel, cle, "", val


def noms_config(racine: str, vanilla: str):
    rel = "data/config/planets.json"
    van, pack = lire_json(os.path.join(vanilla, rel)), lire_json(os.path.join(racine, rel))
    for k, v in van.items():
        if isinstance(v, dict) and a_traduire(v.get("name")) and k not in pack:
            yield rel, k, "name", v["name"]
    rel = "data/config/custom_entities.json"
    van, pack = lire_json(os.path.join(vanilla, rel), nues=True), lire_json(os.path.join(racine, rel), nues=True)
    for k, v in van.items():
        for champ in sorted(ENTITE_CHAMPS & set(v if isinstance(v, dict) else ())):
            if champ in ("aOrAn", "isOrAre"):
                continue
            if a_traduire(v[champ]) and champ not in (pack.get(k) or {}):
                yield rel, k, champ, v[champ]


def chaines(racine: str, vanilla: str):
    for rel in ("data/strings/strings.json", "data/strings/tooltips.json"):
        van, pack = lire_json(os.path.join(vanilla, rel)), dict(feuilles(lire_json(os.path.join(racine, rel))))
        for cle, val in feuilles(van):
            if a_traduire(val) and pack.get(cle, val) == val:
                yield rel, cle, "", val


def missions(racine: str, vanilla: str):
    for vp in sorted(glob.glob(os.path.join(vanilla, "data", "missions", "*", "descriptor.json"))):
        rel = os.path.relpath(vp, vanilla).replace("\\", "/")
        titre = lire_json(vp).get("title")
        if a_traduire(titre) and not os.path.exists(os.path.join(racine, rel)):
            yield rel, os.path.basename(os.path.dirname(vp)), "title", titre


def main() -> int:
    args = sys.argv[1:]
    if "--vanilla" not in args:
        print("Usage : python tools/find_untranslated.py --vanilla CHEMIN_STARSECTOR_CORE [--details] [--csv FICHIER]")
        return 2
    vanilla = args[args.index("--vanilla") + 1]
    details = "--details" in args
    sortie = args[args.index("--csv") + 1] if "--csv" in args else None
    racine = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

    trouves = [t for f in (regles, i18n, factions, noms_config, chaines, missions) for t in f(racine, vanilla)]
    par_fichier: dict[str, list] = {}
    for fichier, cle, champ, texte in trouves:
        par_fichier.setdefault(fichier, []).append((cle, champ, texte))

    print(f"Textes encore en anglais avec le pack ({len(trouves)}) :\n")
    for fichier, liste in par_fichier.items():
        champs = {}
        for _, champ, _ in liste:
            champs[champ] = champs.get(champ, 0) + 1
        detail = ", ".join(f"{c} {n}" for c, n in champs.items() if c) if len(champs) > 1 else ""
        print(f"  {len(liste):6}  {fichier}" + (f"  ({detail})" if detail else ""))
        if details:
            for cle, champ, _ in liste:
                print(f"            {cle}" + (f".{champ}" if champ else ""))
    if sortie:
        with open(sortie, "w", encoding="utf-8", newline="") as f:
            w = csv.writer(f)
            w.writerow(["fichier", "cle", "champ", "anglais"])
            w.writerows(trouves)
        print(f"\nDétail écrit dans {sortie}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
