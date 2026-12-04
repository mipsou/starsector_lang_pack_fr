/*
 * Starsector Language Pack - French
 * Copyright (c) Mipsou
 * Licensed under the EUPL v1.2 (see LICENSE).
 */
package data.scripts;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.campaign.rules.RuleTokenReplacementGeneratorPlugin;
import com.fs.starfarer.api.characters.PersonAPI;

/**
 * Variables de genre et de flotte en français (#55).
 *
 * Le moteur remplace $heOrShe, $manOrWoman, $sirOrMadam, $shipOrFleet... par des mots
 * anglais (CoreRuleTokenReplacementGeneratorImpl), d'où « Un woman » ou « He semble »
 * dans les dialogues traduits. Ce générateur, ajouté après celui du jeu (ses valeurs
 * écrasent les siennes), donne les mots français, sauf pour les règles des autres mods
 * (leurs dialogues anglais gardent l'anglais). On ne peut pas filtrer sur les ids du pack :
 * FireAll passe l'id de la règle APPELANTE, souvent une règle vanilla non livrée.
 *
 * $hisOrHer : le possessif s'accorde avec le nom qui suit (lexique, #173) ; seule la forme
 * nue (nom absent du lexique) suit le genre de la personne.
 */
public class FrenchRuleTokens implements RuleTokenReplacementGeneratorPlugin {

    private final Set<String> foreignRuleIds;

    public FrenchRuleTokens(Set<String> foreignRuleIds) {
        this.foreignRuleIds = foreignRuleIds;
    }

    @Override
    public Map<String, String> getTokenReplacements(String ruleId, Object entity, Map<String, MemoryAPI> memoryMap) {
        if (ruleId != null && foreignRuleIds.contains(ruleId)) return new HashMap<String, String>();

        PersonAPI person = null;
        if (entity instanceof SectorEntityToken) person = ((SectorEntityToken) entity).getActivePerson();
        if (person == null && entity instanceof CampaignFleetAPI) person = ((CampaignFleetAPI) entity).getCommander();
        if (person == null && entity instanceof PersonAPI) person = (PersonAPI) entity;

        PersonAPI player = Global.getSector().getPlayerPerson();
        boolean playerMale = player == null || player.isMale();
        String honorific = Global.getSector().getCharacterData().getHonorific();

        String shipOrFleet = "fleet";
        CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
        if (fleet != null && fleet.getFleetData().getMembersListCopy().size() == 1) {
            shipOrFleet = fleet.getFleetData().getMembersListCopy().get(0).isFighterWing() ? "fighter wing" : "ship";
        }
        Map<String, String> m = tokens(person == null ? null : Boolean.valueOf(person.isMale()), playerMale, honorific, shipOrFleet);
        // Variables préfixées posées en mémoire par les missions ($seco_manOrWoman = "man"...).
        if (memoryMap != null) {
            for (MemoryAPI mem : memoryMap.values()) {
                if (mem == null) continue;
                for (String key : mem.getKeys()) {
                    Object v = mem.get(key);
                    if (!(v instanceof String)) continue;
                    String k = key.startsWith("$") ? key : "$" + key;
                    String fr = translateMemoryValue(k, (String) v);
                    if (fr != null && !m.containsKey(k)) m.put(k, fr);
                }
            }
        }
        return m;
    }

    private static final String[][] GENDERED = {
        // suffixe de clé, valeur anglaise, français
        {"heorshe", "he", "il"}, {"heorshe", "she", "elle"},
        {"hisorher", "his", "son"}, {"hisorher", "her", "sa"},
        {"himorherself", "himself", "lui-même"}, {"himorherself", "herself", "elle-même"},
        {"himorher", "him", "lui"}, {"himorher", "her", "elle"},
        {"manorwoman", "man", "homme"}, {"manorwoman", "woman", "femme"},
        {"brotherorsister", "brother", "frère"}, {"brotherorsister", "sister", "sœur"},
        {"sirormadam", "sir", "monsieur"}, {"sirormadam", "ma'am", "madame"},
    };

    /** Valeur anglaise d'une variable de genre posée en mémoire -> français, ou null. */
    public static String translateMemoryValue(String key, String value) {
        if (key == null || value == null || value.isEmpty()) return null;
        String k = key.toLowerCase();
        String v = value.toLowerCase();
        for (String[] g : GENDERED) {
            if (k.endsWith(g[0]) && v.equals(g[1])) {
                return Character.isUpperCase(value.charAt(0))
                        ? Character.toUpperCase(g[2].charAt(0)) + g[2].substring(1) : g[2];
            }
        }
        return null;
    }

    /** Table pure (testable sans le jeu). personMale null : pas de personne active. */
    public static Map<String, String> tokens(Boolean personMale, boolean playerMale, String honorific, String shipOrFleetEn) {
        Map<String, String> m = new HashMap<String, String>();
        if (personMale != null) {
            boolean h = personMale.booleanValue();
            both(m, "$hisOrHer", h ? "son" : "sa");
            both(m, "$himOrHer", h ? "lui" : "elle");
            both(m, "$heOrShe", h ? "il" : "elle");
            both(m, "$himOrHerself", h ? "lui-même" : "elle-même");
            both(m, "$manOrWoman", h ? "homme" : "femme");
            both(m, "$brotherOrSister", h ? "frère" : "sœur");
            both(m, "$sirOrMadam", h ? "monsieur" : "madame");
        }
        both(m, "$playerHisOrHer", playerMale ? "son" : "sa");
        both(m, "$playerHimOrHer", playerMale ? "lui" : "elle");
        both(m, "$playerHeOrShe", playerMale ? "il" : "elle");
        boolean custom = honorific != null && !honorific.isEmpty();
        boolean sir = custom && honorific.equalsIgnoreCase("sir");
        boolean maam = custom && honorific.equalsIgnoreCase("ma'am");
        if (!custom || sir || maam) {
            boolean male = custom ? sir : playerMale;
            both(m, "$playerSirOrMadam", male ? "monsieur" : "madame");
            both(m, "$playerBrotherOrSister", male ? "frère" : "sœur");
        }
        String fr = "fighter wing".equals(shipOrFleetEn) ? "escadrille" : "ship".equals(shipOrFleetEn) ? "vaisseau" : "flotte";
        both(m, "$shipOrFleet", fr);
        both(m, "$fleetOrShip", fr);
        both(m, "$otherShipOrFleet", "flotte");
        possessives(m, "$hisOrHer");
        possessives(m, "$playerHisOrHer");
        return m;
    }

    /*
     * Possessif accordé au nom qui suit (#173). En français, son/sa/ses dépend du nom possédé,
     * pas du genre de la personne : « $hisOrHer tête » doit donner « sa tête » pour tous.
     * Le moteur applique les clés de la plus longue à la plus courte (performTokenReplacement),
     * donc « $hisOrHer tête » passe avant « $hisOrHer ». Les noms absents gardent la valeur générique.
     * m : masculin, v : féminin à initiale vocalique (son), f : féminin (sa), p : pluriel (ses).
     * « _ » relie un adjectif à son nom (« propre_console » : sa propre console).
     */
    private static final String LEXIQUE =
        "m:visage regard ton datapad tripad menton front verre charme officier écran air silence"
        + " communicateur statut coeur côté uniforme bouton manteau talon fauteuil sentiment sourcil"
        + " dieu espace conseiller chevalier cri discours propos entourage bracelet-comm profil grade"
        + " défi troupeau rire volume carnet accès calibre œil oeil doigt corps abri instinct identifiant"
        + " sort rival prospect contrat supérieur rôle livre siège souffle système réseau talent"
        + " problème soulagement groupe harnais dos bureau équipage bras sourire TriPad Chevalier"
        + " faux_rire dernier tout_premier plus_beau noble_Chevalier propre_piège propre_vaisseau propre_verre"
        + "|f:voix console main tête tablette gorge poitrine mâchoire contenance bouche colère"
        + " déception lèvre manchette ceinture tentative passerelle foi tirade mission salutation"
        + " famille démonstration robe dévotion déloyauté décision façade supervision perte révélation"
        + " combinaison rage vie boisson visiere visière façon transgression posture manche chaleur"
        + " tasse paume tempe flotte phrase vieille propre_console propre_passerelle propre_quête"
        + "|v:expression épaule attention attitude oreille annihilation ambition ascendance arrogance"
        + " intention assurance équipe excitation opinion hostilité affectation interface"
        + " propre_interface propre_offre"
        + "|p:yeux mains dents lèvres sourcils mots conditions paroles compétences robes doigts efforts"
        + " camarades supérieurs disciples projets ordres fidèles airs épaules semblables chagrins"
        + " problèmes gardes poings intentions bagages rodomontades canines officiers invectives"
        + " propres prochains prochaines";

    private static void possessives(Map<String, String> m, String var) {
        for (String groupe : LEXIQUE.split("\\|")) {
            char g = groupe.charAt(0);
            String poss = g == 'p' ? "ses" : g == 'f' ? "sa" : "son";
            for (String nom : groupe.substring(2).split(" ")) {
                if (nom.isEmpty()) continue;
                nom = nom.replace('_', ' ');
                both(m, var + " " + nom, poss + " " + nom);
            }
        }
    }

    /** "$heOrShe" -> il, et "$HeOrShe" -> Il. */
    private static void both(Map<String, String> m, String key, String value) {
        m.put(key, value);
        String upKey = "$" + Character.toUpperCase(key.charAt(1)) + key.substring(2);
        m.put(upKey, Character.toUpperCase(value.charAt(0)) + value.substring(1));
    }
}