#!/usr/bin/env python3
"""Contrôle d'intégrité des traductions : le texte traduit ne casse rien en jeu.

Complète check_zero_vanilla.py (qui vérifie qu'on ne recopie pas le jeu) :
ici, on vérifie que chaque texte traduit garde ce que le moteur attend.

1. Fichiers de règles (data/campaign/rules.csv, data/campaign/rules/*.csv) :
   - options : chaque ligne est « id:texte » ou « ordre:id:texte ». Le moteur
     découpe sur « : » ; un « : » de trop dans le texte fait lire l'id comme
     un ordre (NumberFormatException au chargement). Chaque option garde
     l'id et le nombre de « : » de la vanilla, et aucune option ne disparaît ;
   - text et options : aucune $variable inventée (ex. $hate devenu $hâte, #127).
2. data/i18n/*.csv : chaque cellule traduite garde le nombre de %s et de {{…}}
   de la cellule vanilla (les descriptions de hullmods sont des formats).
3. data/strings/strings.json et tooltips.json : idem, valeur par valeur.

Erreurs (code 1) : ce qui casse en jeu. Option mal découpée (crash au
chargement), variable inconnue du jeu (affichée telle quelle), nombre de %s
changé (format faux), nombre de {{…}} changé (surlignage décalé).
Avertissements : ce qui appauvrit le texte sans le casser. Variable de la
vanilla absente de la traduction (nom de planète, montant…), variable du jeu
absente de la ligne anglaise.

Les variables se comparent sans tenir compte de la majuscule initiale
($Market = $market). Les pronoms et accords gérés par FrenchRuleTokens
($heOrShe, $hisOrHer, $shipOrFleet…) sont libres : le français peut en
ajouter ou en retirer.

Usage : python tools/check_translation_integrity.py --vanilla D:/.../starsector-core
Code de sortie : 0 si aucune erreur, 1 sinon.
"""
from __future__ import annotations

import glob
import os
import re
import sys

from check_zero_vanilla import I18N_CLE_COMPOSITE, I18N_KEYS, I18N_SOURCE, feuilles, json_starsector, lignes_csv, lire

# $var, $var.champ, $global.var… ; le point final d'une phrase n'en fait pas partie.
# \w accepte les accents : « $hâte » est signalé en entier, pas comme « $h ».
VARIABLE = re.compile(r"\$[^\W\d]\w*(?:\.[^\W\d]\w*)*")
# Variables remplacées par FrenchRuleTokens : leur nombre et leur place dépendent de la grammaire.
PRONOMS = {
    "$hisorher", "$himorher", "$heorshe", "$himorherself", "$manorwoman", "$brotherorsister",
    "$sirormadam", "$playerhisorher", "$playerhimorher", "$playerheorshe", "$playersirormadam",
    "$playerbrotherorsister", "$shiporfleet", "$fleetorship", "$othershiporfleet",
}
# Pas d'espace parmi les drapeaux : « 100 % de » n'est pas un format.
FORMAT = re.compile(r"%(?:\d+\$)?[-#+0,(]*\d*(?:\.\d+)?[sdf]")
SURLIGNAGE = re.compile(r"\{\{.*?\}\}", re.S)
ORDRE = re.compile(r"-?\d+(?:\.\d+)?")


def norm(v: str) -> str:
    return "$" + v[1].lower() + v[2:]


def variables(texte: str) -> set[str]:
    return {norm(v) for v in VARIABLE.findall(texte or "") if v.lower() not in PRONOMS}


def variables_du_jeu(vanilla: str) -> set[str]:
    """Toutes les $variables écrites dans les fichiers vanilla contrôlés (scripts compris)."""
    chemins = (glob.glob(os.path.join(vanilla, "data", "campaign", "rules.csv"))
               + glob.glob(os.path.join(vanilla, "data", "campaign", "rules", "*.csv"))
               + [os.path.join(vanilla, s) for s in I18N_SOURCE.values()]
               + [os.path.join(vanilla, "data", "strings", f) for f in ("strings.json", "tooltips.json")])
    return {norm(v) for c in chemins if os.path.exists(c) for v in VARIABLE.findall(lire(c))}


class Rapport:
    def __init__(self, connues: set[str]):
        self.connues = connues
        self.erreurs: list[str] = []
        self.avertissements: list[str] = []

    def comparer(self, lieu: str, fr: str, en: str, formats: bool) -> None:
        a, b = variables(en), variables(fr)
        for v in sorted(b - a):
            if v in self.connues:
                self.avertissements.append(f"{lieu} : variable {v} absente de l'anglais")
            else:
                self.erreurs.append(f"{lieu} : variable {v} inconnue du jeu (affichée telle quelle)")
        for v in sorted(a - b):
            self.avertissements.append(f"{lieu} : variable {v} perdue")
        if formats:
            for nom, motif in (("%s", FORMAT), ("{{…}}", SURLIGNAGE)):
                n_en, n_fr = len(motif.findall(en or "")), len(motif.findall(fr or ""))
                if n_en != n_fr:
                    self.erreurs.append(f"{lieu} : {n_fr} {nom} au lieu de {n_en}")


def options(texte: str) -> dict[str, str]:
    """id d'option -> ligne. Lignes vides et #commentaires ignorées."""
    res = {}
    for ligne in (texte or "").replace("\r\n", "\n").split("\n"):
        ligne = ligne.strip()
        if not ligne or ligne.startswith("#"):
            continue
        parties = ligne.split(":")
        oid = parties[1] if len(parties) >= 3 and ORDRE.fullmatch(parties[0].strip()) else parties[0]
        res[oid.strip()] = ligne
    return res


def verifier_regles(racine: str, vanilla: str, rapport: Rapport) -> None:
    fichiers = sorted(glob.glob(os.path.join(racine, "data", "campaign", "rules.csv"))
                      + glob.glob(os.path.join(racine, "data", "campaign", "rules", "*.csv")))
    for chemin in fichiers:
        rel = os.path.relpath(chemin, racine).replace("\\", "/")
        vp = os.path.join(vanilla, os.path.relpath(chemin, racine))
        if not os.path.exists(vp):
            continue
        van = {r["id"]: r for r in lignes_csv(vp)[1] if (r.get("id") or "").strip()}
        for r in lignes_csv(chemin)[1]:
            k = (r.get("id") or "").strip()
            v = van.get(k)
            if not k or k.startswith("#") or v is None:
                continue
            if (r.get("options") or "").strip():
                fr_opt, en_opt = options(r["options"]), options(v.get("options"))
                for oid, ligne in fr_opt.items():
                    parties = ligne.split(":")
                    if len(parties) >= 3 and not ORDRE.fullmatch(parties[0].strip()):
                        rapport.erreurs.append(f"{rel} : {k} option « {ligne[:60]} » : « : » dans le texte (crash au chargement)")
                    elif oid not in en_opt:
                        rapport.erreurs.append(f"{rel} : {k} option {oid} absente de la vanilla")
                    elif ligne.count(":") != en_opt[oid].count(":"):
                        rapport.erreurs.append(f"{rel} : {k} option {oid} : {ligne.count(':')} « : » au lieu de {en_opt[oid].count(':')}")
                for oid in sorted(en_opt.keys() - fr_opt.keys()):
                    rapport.erreurs.append(f"{rel} : {k} option {oid} disparue")
            for c in ("text", "options"):
                if (r.get(c) or "").strip():
                    rapport.comparer(f"{rel} : {k}.{c}", r[c], v.get(c) or "", formats=False)


def verifier_i18n(racine: str, vanilla: str, rapport: Rapport) -> None:
    for chemin in sorted(glob.glob(os.path.join(racine, "data", "i18n", "*.csv"))):
        base = os.path.basename(chemin)
        source = I18N_SOURCE.get(base)
        if source is None:
            continue
        colonnes, lignes = lignes_csv(chemin)
        cles = I18N_CLE_COMPOSITE.get(base) or tuple(c for c in colonnes if c in I18N_KEYS)[:1]

        def cle_de(r):
            return tuple((r.get(c) or "").strip() for c in cles)

        van = {cle_de(r): r for r in lignes_csv(os.path.join(vanilla, source))[1]}
        for r in lignes:
            v = van.get(cle_de(r))
            if v is None:
                continue
            for c in colonnes:
                if c not in cles and (r.get(c) or "").strip():
                    rapport.comparer(f"data/i18n/{base} : {'|'.join(cle_de(r))}.{c}", r[c], v.get(c) or "", formats=True)


def verifier_chaines(racine: str, vanilla: str, rapport: Rapport) -> None:
    for rel in ("data/strings/strings.json", "data/strings/tooltips.json"):
        chemin, vp = os.path.join(racine, rel), os.path.join(vanilla, rel)
        if not (os.path.exists(chemin) and os.path.exists(vp)):
            continue
        van = dict(feuilles(json_starsector(lire(vp))))
        for cle, val in feuilles(json_starsector(lire(chemin))):
            en = van.get(cle)
            if isinstance(val, str) and isinstance(en, str) and val != en:
                rapport.comparer(f"{rel} : {cle}", val, en, formats=True)


def main() -> int:
    args = sys.argv[1:]
    if "--vanilla" not in args:
        print("Usage : python tools/check_translation_integrity.py --vanilla CHEMIN_STARSECTOR_CORE")
        return 2
    vanilla = args[args.index("--vanilla") + 1]
    racine = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    rapport = Rapport(variables_du_jeu(vanilla))
    verifier_regles(racine, vanilla, rapport)
    verifier_i18n(racine, vanilla, rapport)
    verifier_chaines(racine, vanilla, rapport)
    for a in rapport.avertissements:
        print(f"⚠️  {a}")
    for e in rapport.erreurs:
        print(f"❌ {e}")
    if rapport.erreurs:
        print(f"\nÉCHEC intégrité : {len(rapport.erreurs)} erreur(s), {len(rapport.avertissements)} avertissement(s).")
        return 1
    print(f"✅ Intégrité : conforme ({len(rapport.avertissements)} avertissement(s)).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
