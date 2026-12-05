/*
 * Starsector Language Pack - French
 * Copyright (c) Mipsou
 * Licensed under the EUPL v1.2 (see LICENSE).
 */
package data.scripts;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketSpecAPI;
import com.fs.starfarer.api.characters.MarketConditionSpecAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.AbilitySpecAPI;
import com.fs.starfarer.api.loading.Description;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Plugin principal du mod de traduction FR — v2.1.2.
 *
 * Approche : traduction runtime (pas de replace sur les CSVs specs).
 * Les dictionnaires ship_data, hull_mods, ship_systems, special_items,
 * skins, weapon_data, skill_data, descriptions, market_conditions,
 * commodities et industries vivent dans data/i18n/ : chemin que le moteur
 * ne charge pas,
 * donc aucune fusion ligne entière avec la vanilla (#148, #153). Ils ne
 * contiennent que id + cellules affichées traduites (zéro vanilla, P1), et
 * sont appliqués via l'API publique dans onApplicationLoad().
 *
 * Noms de planètes : PlanetSpecAPI n'a pas de setName et la réflexion est
 * bloquée par le bac à sable ; ils passent par la fusion moteur d'un
 * data/config/planets.json réduit aux seules clés "name".
 *
 * Avantage : les mods de contenu peuvent ajouter leurs entrées sans conflit.
 * Seuls les IDs vanilla présents dans notre dictionnaire sont patchés.
 */
public class FrenchLangModPlugin extends BaseModPlugin {

    private static final Logger log = Global.getLogger(FrenchLangModPlugin.class);
    private static final String PLUGIN_CLASS = "data.scripts.FrenchLangModPlugin";
    private static final String[] RULE_FILES = {"data/campaign/rules.csv", "data/campaign/rules/askoniaCrisis2.csv"};
    /** Ids des règles des AUTRES mods : elles gardent les variables anglaises (#55). */
    private static final java.util.Set<String> RULE_IDS = new java.util.HashSet<String>();

    @Override
    public void onApplicationLoad() throws Exception {
        log.info("=== French Language Pack v2.1.2 ===");
        log.info("Mode : runtime translation (no replace)");

        String modId = findOurModId();
        if (modId == null) {
            log.error("[FR] Could not find own mod ID — runtime translation skipped");
            return;
        }
        log.info("[FR] Mod ID : " + modId);

        patchShipData(modId);
        patchSkins(modId);
        patchWeaponData(modId);
        patchHullMods(modId);
        patchShipSystems(modId);
        patchWings(modId);
        patchSpecialItems(modId);
        patchMarketConditions(modId);
        patchCommodities(modId);
        patchIndustries(modId);
        patchSkills(modId);
        patchDescriptions(modId);
        patchAbilities(modId);
        patchSubmarkets(modId);
        patchAptitudes(modId);
        loadRuleIds(modId);

        log.info("=== French Language Pack loaded ===");
    }

    @Override
    public void onGameLoad(boolean newGame) {
        Global.getSector().registerPlugin(new FrenchCampaignPlugin());
        log.info("FrenchCampaignPlugin registered");
        Global.getSector().addTransientScript(new FrenchPromptTranslator());
        log.info("FrenchPromptTranslator registered");
        // Générateur FR ajouté à la première image, après celui du jeu (#55) : voir FrenchRuleTokensInstaller.
        Global.getSector().addTransientScript(new FrenchRuleTokensInstaller(RULE_IDS));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utility
    // ─────────────────────────────────────────────────────────────────────────

    private void loadRuleIds(String modId) {
        RULE_IDS.clear();
        Set<String> ours = new HashSet<String>();
        for (String path : RULE_FILES) ours.addAll(ruleIdsOf(path, modId));
        for (ModSpecAPI mod : Global.getSettings().getModManager().getEnabledModsCopy()) {
            if (mod.getId().equals(modId)) continue;
            for (String path : RULE_FILES) RULE_IDS.addAll(ruleIdsOf(path, mod.getId()));
        }
        log.info("[FR] Rule ids : " + ours.size() + " in pack, " + RULE_IDS.size() + " from other mods (kept English)");
    }

    /** Ids d'un fichier de règles d'un mod ; vide si le mod n'a pas ce fichier. */
    private Set<String> ruleIdsOf(String path, String modId) {
        Set<String> ids = new HashSet<String>();
        try {
            JSONArray rows = Global.getSettings().loadCSV(path, modId);
            for (int i = 0; i < rows.length(); i++) {
                String id = rows.getJSONObject(i).optString("id", "").trim();
                if (!id.isEmpty() && !id.startsWith("#")) ids.add(id);
            }
        } catch (Exception e) {
            log.debug("[FR] " + modId + " : pas de " + path + " (" + e.getMessage() + ")");
        }
        return ids;
    }

    /**
     * Trouve l'ID de notre mod en cherchant le mod dont le plugin class correspond.
     * Fonctionne pour le dev (starsector_lang_pack_fr_dev) et le public
     * (starsector_lang_pack_fr) sans hardcoding.
     */
    private String findOurModId() {
        List<ModSpecAPI> mods = Global.getSettings().getModManager().getEnabledModsCopy();
        for (ModSpecAPI mod : mods) {
            if (PLUGIN_CLASS.equals(mod.getModPluginClassName())) {
                return mod.getId();
            }
        }
        return null;
    }

    /**
     * Charge un CSV depuis notre dossier mod et retourne un dictionnaire
     * indexé par idColumn. Lignes vides et commentaires (# en tête) ignorés.
     */
    private Map<String, JSONObject> loadTranslationMap(String csvPath, String modId, String idColumn) {
        Map<String, JSONObject> dict = new HashMap<String, JSONObject>();
        try {
            JSONArray rows = Global.getSettings().loadCSV(csvPath, modId);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String id = row.optString(idColumn, "").trim();
                if (id.isEmpty() || id.startsWith("#")) continue;
                dict.put(id, row);
            }
        } catch (Exception e) {
            log.warn("[FR] Could not load " + csvPath + " : " + e.getMessage());
        }
        return dict;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Patch methods
    //
    // Compteurs (#167) : « patched » = nombre de CHAMPS réellement modifiés
    // (setter public appelé avec une valeur non vide, ou écriture par réflexion
    // ayant abouti). Une ligne de dictionnaire sans cellule traduite, ou dont
    // aucun champ n'a pu être écrit, ne compte pas.
    // ─────────────────────────────────────────────────────────────────────────

    private void patchShipData(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/ship_data.csv", modId, "id");
        log.info("[FR] ship_data dict size : " + dict.size());
        int patched = 0;
        for (ShipHullSpecAPI spec : Global.getSettings().getAllShipHullSpecs()) {
            JSONObject row = dict.get(spec.getHullId());
            if (row == null) continue;
            if (setIfPresent(row, "name",        v -> spec.setHullName(v)))    patched++;
            if (setIfPresent(row, "designation", v -> spec.setDesignation(v))) patched++;
        }
        log.info("[FR] ship_data patched : " + patched + " fields");
    }

    /**
     * Variantes (.skin) : le mod ne livre plus de .skin (fusion moteur qui imposait
     * des stats périmées, #154). Seul le texte affiché est patché, via l'API publique.
     */
    private void patchSkins(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/skins.csv", modId, "skinHullId");
        log.info("[FR] skins dict size : " + dict.size());
        int patched = 0;
        for (ShipHullSpecAPI spec : Global.getSettings().getAllShipHullSpecs()) {
            JSONObject row = dict.get(spec.getHullId());
            if (row == null) continue;
            if (setIfPresent(row, "descriptionPrefix", v -> spec.setDescriptionPrefix(v))) patched++;
        }
        log.info("[FR] skins patched : " + patched + " fields");
    }

    private void patchWeaponData(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/weapon_data.csv", modId, "id");
        log.info("[FR] weapon_data dict size : " + dict.size());
        int patched = 0;
        // Parcours par id du dictionnaire : getAllWeaponSpecs() omet les armes cachées
        // (variantes de chasseurs, charges utiles, lumières…), que getWeaponSpec(id) renvoie.
        java.util.Set<String> unseen = new java.util.TreeSet<String>();
        for (Map.Entry<String, JSONObject> e : dict.entrySet()) {
            final WeaponSpecAPI spec;
            try { spec = Global.getSettings().getWeaponSpec(e.getKey()); }
            catch (Exception ex) { unseen.add(e.getKey()); continue; }
            if (spec == null) { unseen.add(e.getKey()); continue; }
            JSONObject row = e.getValue();
            if (setIfPresent(row, "name",              v -> spec.setWeaponName(v)))        patched++;
            if (setIfPresent(row, "primaryRoleStr",    v -> spec.setPrimaryRoleStr(v)))    patched++;
            if (setIfPresent(row, "speedStr",          v -> spec.setSpeedStr(v)))          patched++;
            if (setIfPresent(row, "trackingStr",       v -> spec.setTrackingStr(v)))       patched++;
            if (setIfPresent(row, "turnRateStr",       v -> spec.setTurnRateStr(v)))       patched++;
            if (setIfPresent(row, "accuracyStr",       v -> spec.setAccuracyStr(v)))       patched++;
            if (setIfPresent(row, "customPrimary",     v -> spec.setCustomPrimary(v)))     patched++;
            if (setIfPresent(row, "customPrimaryHL",   v -> spec.setCustomPrimaryHL(v)))   patched++;
            if (setIfPresent(row, "customAncillary",   v -> spec.setCustomAncillary(v)))   patched++;
            if (setIfPresent(row, "customAncillaryHL", v -> spec.setCustomAncillaryHL(v))) patched++;
        }
        if (!unseen.isEmpty()) log.warn("[FR] weapon_data : " + unseen.size() + " id(s) du dictionnaire absents du jeu : " + unseen);
        log.info("[FR] weapon_data patched : " + patched + " fields");
    }

    private void patchHullMods(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/hull_mods.csv", modId, "id");
        log.info("[FR] hull_mods dict size : " + dict.size());
        int patched = 0;
        // Parcours par id : getAllHullModSpecs() peut omettre des modifs cachées.
        java.util.Set<String> unseen = new java.util.TreeSet<String>();
        for (Map.Entry<String, JSONObject> e : dict.entrySet()) {
            final HullModSpecAPI spec;
            try { spec = Global.getSettings().getHullModSpec(e.getKey()); }
            catch (Exception ex) { unseen.add(e.getKey()); continue; }
            if (spec == null) { unseen.add(e.getKey()); continue; }
            JSONObject row = e.getValue();
            if (setIfPresent(row, "name",     v -> spec.setDisplayName(v)))       patched++;
            if (setIfPresent(row, "desc",     v -> spec.setDescriptionFormat(v))) patched++;
            if (setIfPresent(row, "sModDesc", v -> spec.setSModEffectFormat(v)))  patched++;
        }
        if (!unseen.isEmpty()) log.warn("[FR] hull_mods : " + unseen.size() + " id(s) du dictionnaire absents du jeu : " + unseen);
        log.info("[FR] hull_mods patched : " + patched + " fields");
    }

    private void patchShipSystems(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/ship_systems.csv", modId, "id");
        log.info("[FR] ship_systems dict size : " + dict.size());
        int patched = 0;
        for (ShipSystemSpecAPI spec : Global.getSettings().getAllShipSystemSpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            if (setIfPresent(row, "name", v -> spec.setName(v))) patched++;
        }
        log.info("[FR] ship_systems patched : " + patched + " fields");
    }

    /** Rôle des escadrilles (« role desc » de wing_data.csv), apport de la PR publique #152. */
    private void patchWings(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/wing_data.csv", modId, "id");
        log.info("[FR] wing_data dict size : " + dict.size());
        int patched = 0;
        for (FighterWingSpecAPI spec : Global.getSettings().getAllFighterWingSpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            if (setIfPresent(row, "role desc", v -> spec.setRoleDesc(v))) patched++;
        }
        log.info("[FR] wing_data patched : " + patched + " fields");
    }

    private void patchSpecialItems(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/special_items.csv", modId, "id");
        log.info("[FR] special_items dict size : " + dict.size());
        int patched = 0;
        for (SpecialItemSpecAPI spec : Global.getSettings().getAllSpecialItemSpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            if (setIfPresent(row, "name", v -> spec.setName(v))) patched++;
            if (setIfPresent(row, "desc", v -> spec.setDesc(v))) patched++;
        }
        log.info("[FR] special_items patched : " + patched + " fields");
    }

    private void patchMarketConditions(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/market_conditions.csv", modId, "id");
        log.info("[FR] market_conditions dict size : " + dict.size());
        int patched = 0;
        for (MarketConditionSpecAPI spec : Global.getSettings().getAllMarketConditionSpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            if (setIfPresent(row, "name", v -> spec.setName(v))) patched++;
            if (setIfPresent(row, "desc", v -> spec.setDesc(v))) patched++;
        }
        log.info("[FR] market_conditions patched : " + patched + " fields");
    }

    private void patchCommodities(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/commodities.csv", modId, "id");
        log.info("[FR] commodities dict size : " + dict.size());
        int patched = 0;
        for (CommoditySpecAPI spec : Global.getSettings().getAllCommoditySpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            if (setIfPresent(row, "name", v -> spec.setName(v))) patched++;
        }
        log.info("[FR] commodities patched : " + patched + " fields");
    }

    private void patchIndustries(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/industries.csv", modId, "id");
        log.info("[FR] industries dict size : " + dict.size());
        int patched = 0;
        for (IndustrySpecAPI spec : Global.getSettings().getAllIndustrySpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            if (setIfPresent(row, "name", v -> spec.setName(v))) patched++;
            if (setIfPresent(row, "desc", v -> spec.setDesc(v))) patched++;
        }
        log.info("[FR] industries patched : " + patched + " fields");
    }

    private void patchSkills(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/i18n/skill_data.csv", modId, "id");
        log.info("[FR] skill_data dict size : " + dict.size());
        int patched = 0;
        for (String id : Global.getSettings().getSkillIds()) {
            JSONObject row = dict.get(id);
            if (row == null) continue;
            SkillSpecAPI spec = Global.getSettings().getSkillSpec(id);
            if (spec == null) continue;
            if (setIfPresent(row, "name",        v -> spec.setName(v)))        patched++;
            if (setIfPresent(row, "description", v -> spec.setDescription(v))) patched++;
            if (setIfPresent(row, "author",      v -> spec.setAuthor(v)))      patched++;
        }
        log.info("[FR] skill_data patched : " + patched + " fields");
    }

    /**
     * Descriptions : un même id peut exister sous plusieurs types (guardian WEAPON/SHIP,
     * nebula TERRAIN/SHIP, paires CUSTOM/GALLERY…). Le dictionnaire est donc indexé
     * par la clé composite « id|type », jamais par l'id seul (sinon une ligne écrase
     * l'autre et une traduction est perdue).
     */
    private void patchDescriptions(String modId) {
        Map<String, JSONObject> dict = new HashMap<String, JSONObject>();
        try {
            JSONArray rows = Global.getSettings().loadCSV("data/i18n/descriptions.csv", modId);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String id = row.optString("id", "").trim();
                String typeStr = row.optString("type", "").trim().toUpperCase();
                if (id.isEmpty() || id.startsWith("#") || typeStr.isEmpty()) continue;
                dict.put(id + "|" + typeStr, row);
            }
        } catch (Exception e) {
            log.warn("[FR] Could not load data/i18n/descriptions.csv : " + e.getMessage());
        }
        log.info("[FR] descriptions dict size : " + dict.size());
        int patched = 0;
        for (Map.Entry<String, JSONObject> entry : dict.entrySet()) {
            String key = entry.getKey();
            int sep = key.lastIndexOf('|');
            String id = key.substring(0, sep);
            String typeStr = key.substring(sep + 1);
            JSONObject row = entry.getValue();
            Description.Type type;
            try {
                type = Description.Type.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                log.warn("[FR] Unknown description type '" + typeStr + "' for id '" + id + "'");
                continue;
            }
            Description desc = Global.getSettings().getDescription(id, type);
            if (desc == null) continue;
            if (setIfPresent(row, "text1", v -> desc.setText1(v))) patched++;
            if (setIfPresent(row, "text2", v -> desc.setText2(v))) patched++;
            if (setIfPresent(row, "text3", v -> desc.setText3(v))) patched++;
            if (setIfPresent(row, "text4", v -> desc.setText4(v))) patched++;
            if (setIfPresent(row, "text5", v -> desc.setText5(v))) patched++;
        }
        log.info("[FR] descriptions patched : " + patched + " fields");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Specs sans setter public (#167)
    //
    // L'API publique (starfarer.api.jar) n'expose aucun setter de texte :
    //   - SubmarketSpecAPI : getId, getName, getDesc, getIcon, getFactionId ;
    //     aucun setName / setDesc.
    //   - AbilitySpecAPI : getName, aucun getDesc public ; aucun setName / setDesc.
    // Il n'existe donc AUCUN chemin API pour traduire ces textes à l'exécution.
    // La seule voie est la fusion moteur des CSV data/campaign/submarkets.csv et
    // data/campaign/abilities.csv livrés par le mod (comme planets.json pour
    // PlanetSpecAPI). La réflexion (setFieldByValue) est bloquée par le bac à
    // sable : elle n'est jamais contournée, et ses échecs sont comptés comme tels.
    // ─────────────────────────────────────────────────────────────────────────

    private void patchAbilities(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/campaign/abilities.csv", modId, "id");
        log.info("[FR] abilities dict size : " + dict.size());
        // Load vanilla English values for desc (no public getDesc() in AbilitySpecAPI)
        Map<String, JSONObject> enDict = loadVanillaCSV("data/campaign/abilities.csv", "id");
        int[] stats = new int[3];
        for (Map.Entry<String, JSONObject> entry : dict.entrySet()) {
            String id = entry.getKey();
            JSONObject row = entry.getValue();
            AbilitySpecAPI spec = Global.getSettings().getAbilitySpec(id);
            if (spec == null) continue;
            String frName = row.optString("name", "").trim();
            String frDesc = row.optString("desc", "").trim();
            if (!frName.isEmpty()) {
                stats[setFieldByValue(spec, spec.getName(), frName, "abilityName:" + id)]++;
            }
            if (!frDesc.isEmpty() && enDict.containsKey(id)) {
                String enDesc = enDict.get(id).optString("desc", "").trim();
                if (!enDesc.isEmpty()) {
                    stats[setFieldByValue(spec, enDesc, frDesc, "abilityDesc:" + id)]++;
                }
            }
        }
        logReflectionStats("abilities", stats);
    }

    private void patchSubmarkets(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap("data/campaign/submarkets.csv", modId, "id");
        log.info("[FR] submarkets dict size : " + dict.size());
        int[] stats = new int[3];
        for (SubmarketSpecAPI spec : Global.getSettings().getAllSubmarketSpecs()) {
            JSONObject row = dict.get(spec.getId());
            if (row == null) continue;
            String frName = row.optString("name", "").trim();
            String frDesc = row.optString("desc", "").trim();
            if (!frName.isEmpty()) {
                stats[setFieldByValue(spec, spec.getName(), frName, "submarketName:" + spec.getId())]++;
            }
            if (!frDesc.isEmpty()) {
                stats[setFieldByValue(spec, spec.getDesc(), frDesc, "submarketDesc:" + spec.getId())]++;
            }
        }
        logReflectionStats("submarkets", stats);
    }

    private void patchAptitudes(String modId) {
        Map<String, JSONObject> dict = loadTranslationMap(
                "data/characters/skills/aptitude_data.csv", modId, "id");
        log.info("[FR] aptitude_data dict size : " + dict.size());
        // Load vanilla English aptitude descriptions (no public getter on SkillSpecAPI)
        Map<String, JSONObject> enDict = loadVanillaCSV("data/characters/skills/aptitude_data.csv", "id");
        // Une aptitude est « traitée » dès que son champ est déjà en français ou vient
        // d'être écrit ; seules les écritures effectives (FIELD_SET) sont comptées.
        Set<String> doneNames = new HashSet<String>();
        Set<String> doneDescs = new HashSet<String>();
        int[] stats = new int[3];
        int skillsScanned = 0;
        for (String skillId : Global.getSettings().getSkillIds()) {
            SkillSpecAPI skill = Global.getSettings().getSkillSpec(skillId);
            if (skill == null) continue;
            skillsScanned++;
            String aptId = skill.getGoverningAptitudeId();
            JSONObject row = dict.get(aptId);
            if (row == null) continue;
            // Patch aptitude name (readable via interface)
            String enName = skill.getGoverningAptitudeName();
            String frName = row.optString("name", "").trim();
            if (!frName.isEmpty() && enName != null && !doneNames.contains(aptId)) {
                int r = setFieldByValue(skill, enName, frName, "aptitudeName:" + aptId);
                stats[r]++;
                if (r != FIELD_NOT_FOUND) doneNames.add(aptId);
            }
            // Patch aptitude description (not in SkillSpecAPI interface — use vanilla lookup)
            if (!doneDescs.contains(aptId) && enDict.containsKey(aptId)) {
                String enDesc = enDict.get(aptId).optString("description", "").trim();
                String frDesc = row.optString("description", "").trim();
                if (!enDesc.isEmpty() && !frDesc.isEmpty()) {
                    int r = setFieldByValue(skill, enDesc, frDesc, "aptitudeDesc:" + aptId);
                    stats[r]++;
                    if (r != FIELD_NOT_FOUND) doneDescs.add(aptId);
                }
            }
        }
        log.info("[FR] aptitudes scanned " + skillsScanned + " skills");
        logReflectionStats("aptitudes", stats);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helper
    // ─────────────────────────────────────────────────────────────────────────

    /** Résultats de setFieldByValue (indices du tableau de statistiques). */
    private static final int FIELD_SET = 0;
    private static final int FIELD_ALREADY = 1;
    private static final int FIELD_NOT_FOUND = 2;

    private void logReflectionStats(String family, int[] stats) {
        log.info("[FR] " + family + " patched : " + stats[FIELD_SET] + " fields"
                + " (already FR via CSV merge: " + stats[FIELD_ALREADY]
                + ", not patchable: " + stats[FIELD_NOT_FOUND] + ")");
    }

    /**
     * Loads a CSV from the vanilla game path (no modId) and returns it indexed by idColumn.
     * Used to obtain English values for specs that have no public getDesc() accessor.
     */
    private Map<String, JSONObject> loadVanillaCSV(String csvPath, String idColumn) {
        Map<String, JSONObject> dict = new HashMap<String, JSONObject>();
        try {
            JSONArray rows = Global.getSettings().loadCSV(csvPath);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String id = row.optString(idColumn, "").trim();
                if (id.isEmpty() || id.startsWith("#")) continue;
                dict.put(id, row);
            }
        } catch (Exception e) {
            log.warn("[FR] Could not load vanilla " + csvPath + " : " + e.getMessage());
        }
        return dict;
    }

    /**
     * Finds the first String field (scanning the object's class hierarchy) whose current
     * value equals {@code currentValue} and sets it to {@code newValue}.
     *
     * <p>Réflexion : bloquée par le bac à sable Starsector (SecurityException avalée
     * champ par champ). Aucune tentative de contournement. Le résultat distingue
     * l'écriture effective, le champ déjà traduit (fusion CSV moteur) et l'échec,
     * pour que les compteurs du log ne mentent pas (#167).
     *
     * @return FIELD_SET si un champ a été écrit, FIELD_ALREADY si la valeur actuelle
     *         est déjà la traduction, FIELD_NOT_FOUND sinon (y compris valeur vide).
     */
    private int setFieldByValue(Object obj, String currentValue, String newValue, String hint) {
        if (newValue == null || newValue.isEmpty()) return FIELD_NOT_FOUND;
        if (newValue.equals(currentValue)) return FIELD_ALREADY; // already correct, nothing to do
        if (currentValue == null || currentValue.isEmpty()) {
            log.warn("[FR] Field not found [" + hint + "] (current value empty)");
            return FIELD_NOT_FOUND;
        }
        Class<?> cls = obj.getClass();
        while (cls != null && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                try {
                    if (f.getType() != String.class) continue;
                    f.setAccessible(true);
                    Object val = f.get(obj);
                    if (currentValue.equals(val)) {
                        f.set(obj, newValue);
                        log.debug("[FR] Patched field '" + f.getName()
                                + "' on " + cls.getSimpleName() + " [" + hint + "]");
                        return FIELD_SET;
                    }
                } catch (Exception ignored) {
                    // getType/setAccessible/get may throw SecurityException; skip silently
                }
            }
            cls = cls.getSuperclass();
        }
        log.warn("[FR] Field not found [" + hint + "] (searching: '"
                + currentValue.replace("\n", "\\n") + "')");
        return FIELD_NOT_FOUND;
    }

    @FunctionalInterface
    private interface StringSetter {
        void set(String value);
    }

    /** Appelle le setter si la cellule est non vide ; renvoie true si un champ a été écrit. */
    private boolean setIfPresent(JSONObject row, String key, StringSetter setter) {
        String v = row.optString(key, "").trim();
        if (v.isEmpty()) return false;
        setter.set(v);
        return true;
    }
}
