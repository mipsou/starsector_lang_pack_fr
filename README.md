# Jouez à Starsector en français

> 40 000+ dialogues, missions, Codex, compétences traduits, conclusion de la crise du Diktat comprise.
> Compatible **Starsector 0.98.5a (hotfix RC9)**

[![⬇ Télécharger⬇](https://img.shields.io/github/v/release/mipsou/starsector_lang_pack_fr?style=for-the-badge&label=⬇%20Télécharger⬇&color=brightgreen)](https://github.com/mipsou/starsector_lang_pack_fr/releases/latest)
![Téléchargements](https://img.shields.io/github/downloads/mipsou/starsector_lang_pack_fr/total?style=for-the-badge&label=Téléchargements&color=blue)
![Starsector](https://img.shields.io/badge/Starsector-0.98.5a%20hotfix%20RC9-orange?style=for-the-badge)
![License](https://img.shields.io/badge/License-EUPL%201.2-blue?style=for-the-badge)

---

## Installation

1. Télécharger le [ZIP de la dernière version](https://github.com/mipsou/starsector_lang_pack_fr/releases/latest)
2. Extraire dans le dossier `mods/` de Starsector
3. Activer dans le launcher
4. **Nouvelle partie recommandée**

## Ce qui est traduit

| Contenu | Fichiers | État |
|---------|----------|------|
| Dialogues de campagne | rules.csv (40 000+ lignes) | ✅ |
| Conclusion de la crise du Diktat (0.98.5a) | rules/askoniaCrisis2.csv (4 800 dialogues) | ✅ |
| Interface, tooltips, tips | strings.json, tooltips.json, tips.json | ✅ |
| Codex (descriptions, armes, vaisseaux) | descriptions.csv | ✅ |
| Compétences (40 skills) | skill_data.csv | ✅ |
| Modifications de coque (120) | hull_mods.csv | ✅ |
| Armes (182) | weapon_data.csv | ✅ |
| Systèmes de vaisseaux | ship_systems.csv | ✅ |
| Missions de combat (14) | mission_text.txt | ✅ |
| Factions et grades | .faction, default_ranks.json | ✅ |
| Planètes, marchandises, industries | planets.json, commodities.csv, etc. | ✅ |
| Codex manuel (combat, techno, UI) | spacers_manual_*.txt | ✅ |
| Noms de vaisseaux (27 listes, toutes les factions) | ship_names.json | ✅ |
| Désignations des coques (Frégate, Croiseur lourd…) et rôles d'escadrille | ship_data.csv, wing_data.csv | ✅ |
| Pronoms et accords (« il/elle », « sa tête », « Vos forces ont été écrasées ») | plugin Java | ✅ |

## Limitations connues

Certains textes restent en anglais car ils sont codés en dur dans le moteur Java :
- Panneau de déploiement ("Your forces", "Held in reserve")
- Labels du Codex ("Ships", "Logistical data")
- Labels combat (FLUX, HULL, CR)
- Écran de création de personnage ("Name", "Sector Age")
- Effets détaillés des compétences et renseignements de campagne ("System Bounty", "days remaining")

## Signaler un bug

[Ouvrir une issue](https://github.com/mipsou/starsector_lang_pack_fr/issues/new)

## Licence

[EUPL 1.2](LICENSE). Le code source du plugin Java est dans [`src/`](src/).
