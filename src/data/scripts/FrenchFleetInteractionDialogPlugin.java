/*
 * Starsector Language Pack - French
 * Copyright (c) Mipsou
 * Licensed under the EUPL v1.2 (see LICENSE).
 */
package data.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import org.apache.log4j.Logger;

import java.util.HashMap;
import java.util.Map;

/**
 * Wrapper autour du dialogue d'interaction de flotte vanilla.
 * Herite de FleetInteractionDialogPluginImpl et traduit les options
 * hardcodees apres que le code vanilla les a ajoutees (setOptionText).
 *
 * Points d'entree couverts (tout ce qui reconstruit la liste d'options) :
 * - init / optionSelected (#149 : echo FR de l'option choisie)
 * - backFromEngagement (retour de combat, aussi appele par la poursuite
 *   deleguee au second, #175)
 * - updateMainState / updateEngagementChoice / updatePreCombat /
 *   winningPath / losingPath / updateDialogState (appeles aussi depuis les
 *   callbacks de selection de vaisseaux, ex. recuperation -> winningPath)
 * - reinit / reinitPostContinue (appeles par EndConversation / ReinitDialog)
 *
 * Pour un OptionId dont le libelle vanilla depend du contexte, la condition
 * vanilla est reproduite a partir de l'etat herite (champs protected, API
 * publique), sans reflexion.
 */
public class FrenchFleetInteractionDialogPlugin extends FleetInteractionDialogPluginImpl {

    private static final Logger log = Global.getLogger(FrenchFleetInteractionDialogPlugin.class);

    /** Libelles vanilla variables (config FIDConfig) : EN -> FR. */
    private static final Map<String, String> VARIABLE_LABELS = new HashMap<String, String>();
    static {
        VARIABLE_LABELS.put("Leave", "Partir");
        VARIABLE_LABELS.put("Continue", "Continuer");
        VARIABLE_LABELS.put("Move in to engage", "Engager le combat");
        VARIABLE_LABELS.put("Maneuver to force a pitched battle", "Manœuvrer pour imposer une bataille rangée");
        VARIABLE_LABELS.put("Move in to re-engage", "Engager à nouveau le combat");
        VARIABLE_LABELS.put("Engage the automated defenses", "Engager les défenses automatisées");
        VARIABLE_LABELS.put("Re-engage the automated defenses", "Engager à nouveau les défenses automatisées");
        VARIABLE_LABELS.put("\"Battle stations!\"", "\"Aux postes de combat !\"");
    }

    /** Mapping prompt text EN -> FR */
    private static final Map<String, String> PROMPT_TRANSLATIONS = new HashMap<String, String>();
    static {
        PROMPT_TRANSLATIONS.put("You decide to...", "Vous décidez de...");
    }

    /**
     * Vrai si le dernier updateMainState a affiche "Accept the comm request"
     * (le vanilla efface $hailing juste apres avoir ajoute l'option : on lit
     * le drapeau AVANT l'appel a super).
     */
    private boolean commIsHailing = false;

    /** Libelle anglais courant de l'option LEAVE ("Leave" sauf cas config). */
    private String leaveLabelEn = "Leave";

    // ------------------------------------------------------------------
    // Points d'entree
    // ------------------------------------------------------------------

    /**
     * Mots anglais que getString vanilla insère dans nos textes strings.json :
     * $yourForcesWereOrYourSideWas (« Your forces were » / « Your side was ») et
     * $fleetOrShip / $playerFleetOrShip (« fleet », « ship », « fighter wing »).
     * Le texte FR garde ses variables ; seul le rendu est corrigé ici.
     */
    @Override
    protected String getString(String id) {
        String s = super.getString(id);
        return s == null ? null : FrenchFleetText.frenchSubstitutions(s);
    }

    @Override
    public void init(InteractionDialogAPI dialog) {
        super.init(dialog);
        translateAll();
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
        // Écho de l'option choisie (#149 public). Le vanilla l'affiche via
        // dialog.addOptionSelectedText(optionId), qui reprend le libellé ANGLAIS
        // d'origine même après setOptionText (constaté en jeu). Pour les options
        // que ce plugin traduit, on écrit l'écho FR nous-mêmes, dans la couleur
        // des boutons comme le vanilla, et on passe null au parent pour éviter
        // un doublon anglais. Les autres options gardent l'écho vanilla.
        // Le texte est calculé AVANT super : même état que lors de l'affichage,
        // donc même libellé que le bouton cliqué.
        String frText = (optionData instanceof OptionId && optionText != null)
                ? getFrenchTextForOption((OptionId) optionData) : null;
        if (frText != null) {
            this.dialog.getTextPanel().addPara(frText, Global.getSettings().getColor("buttonText"));
            super.optionSelected(null, optionData);
        } else {
            super.optionSelected(optionText, optionData);
        }

        // Apres super, le vanilla reconstruit les options suivantes
        translateAll();
    }

    @Override
    public void backFromEngagement(EngagementResultAPI result) {
        leaveLabelEn = "Leave";
        super.backFromEngagement(result);
        translateAll();
    }

    @Override
    public void reinit(boolean withContinueOnRuleFound) {
        super.reinit(withContinueOnRuleFound);
        translateAll();
    }

    @Override
    public void reinitPostContinue() {
        super.reinitPostContinue();
        translateAll();
    }

    @Override
    protected void updateMainState(boolean withText) {
        leaveLabelEn = "Leave";
        // Reproduit le choix vanilla "Accept the comm request" / "Open a comm link"
        commIsHailing = !ongoingBattle && config != null && config.showCommLinkOption
                && otherFleet != null
                && otherFleet.getMemoryWithoutUpdate().is("$hailing", true);
        super.updateMainState(withText);
        translateAll();
    }

    @Override
    protected void updateEngagementChoice(boolean withText) {
        leaveLabelEn = "Leave";
        // En bataille en cours, le vanilla ajoute toujours "Open a comm link"
        if (ongoingBattle) commIsHailing = false;
        super.updateEngagementChoice(withText);
        translateAll();
    }

    @Override
    protected void updatePreCombat() {
        super.updatePreCombat();
        translateAll();
    }

    @Override
    protected void winningPath() {
        super.winningPath();
        // Vanilla : leave = config.noSalvageLeaveOptionText si flotte valide et
        // aucun butin, sinon "Leave".
        String leave = "Leave";
        if (options != null && options.hasOption(OptionId.LEAVE)
                && config != null && config.noSalvageLeaveOptionText != null
                && playerFleet != null && playerFleet.isValidPlayerFleet()
                && context.getLoot() != null && context.getLoot().isEmpty()) {
            leave = config.noSalvageLeaveOptionText;
        }
        leaveLabelEn = leave;
        translateAll();
    }

    @Override
    protected void losingPath() {
        // Vanilla : "Continue" si straightToEngage, sinon "Leave"
        leaveLabelEn = (config != null && config.straightToEngage) ? "Continue" : "Leave";
        super.losingPath();
        translateAll();
    }

    @Override
    protected void updateDialogState() {
        super.updateDialogState();
        translateAll();
    }

    // ------------------------------------------------------------------
    // Table de traduction
    // ------------------------------------------------------------------

    /**
     * Retourne le texte FR pour un OptionId, ou null si pas de traduction
     * (libellé inconnu : le vanilla garde son texte et son écho).
     */
    private String getFrenchTextForOption(OptionId optionId) {
        switch (optionId) {
            case BEGIN_FLEET_ENCOUNTER_2:
            case REINIT_CONTINUE:
            case CONTINUE_LEAVE:
            case RECOVERY_CONTINUE:
            case CONTINUE_FROM_VICTORY_TRIGGERS:
            case CONTINUE_INTO_BOARDING:
                return "Continuer";
            case OPEN_COMM:
                return commIsHailing
                        ? "Accepter la demande de canal comm"
                        : "Ouvrir un canal comm";
            case CUT_COMM:
                return "Couper la comm";
            case ENGAGE:
                return VARIABLE_LABELS.get(getEngageLabelEn());
            case FORCE_ENGAGE:
                return "Manœuvrer pour imposer une bataille rangée";
            case ATTEMPT_TO_DISENGAGE:
                return "Tenter de rompre le combat";
            case DISENGAGE:
                return "Rompre le combat";
            case CLEAN_DISENGAGE:
                return "Rompre le combat par une série de manœuvres spéciales";
            case PURSUE:
                return "Les poursuivre";
            case AUTORESOLVE_PURSUE:
                return "Ordonner à votre second de s'en charger";
            case HARRY_PURSUE:
                return "Harceler leur retraite";
            case LET_THEM_GO:
                return "Les laisser partir";
            case LEAVE:
                return VARIABLE_LABELS.get(leaveLabelEn);
            case LOOT_THEN_LEAVE:
                return "Effectuer une opération de récupération, puis partir";
            case GO_TO_MAIN:
                return "Retour";
            case RECOVERY_SELECT:
                return "Envisager la récupération de vaisseaux";
            case CONTINUE_LOOT:
                return "Fouiller l'épave";
            case CONTINUE_INTO_BATTLE:
                if (playerGoal == FleetGoal.ATTACK && otherGoal == FleetGoal.ESCAPE) {
                    return "Prendre le commandement de l'opération";
                }
                if (config != null && config.straightToEngage) {
                    return "Continuer vers le combat";
                }
                return "Continuer";
            case SELECT_FLAGSHIP:
                return "Transférer le commandement pour cet engagement";
            case CRASH_MOTHBALL:
                return "Mettre d'urgence certains vaisseaux en réserve pour éviter les dysfonctionnements";
            case JOIN_ONGOING_BATTLE:
                return "Rejoindre la bataille";
            case CONTINUE_ONGOING_BATTLE:
                if (playerGoal == FleetGoal.ESCAPE) {
                    return "Se joindre à la tentative de désengagement";
                }
                if (otherGoal == FleetGoal.ESCAPE) {
                    return "Se joindre à la poursuite";
                }
                return "Se joindre à l'engagement";
            case EMERGENCY_REPAIRS:
                return "Effectuer des réparations d'urgence limitées";
            default:
                return null;
        }
    }

    /**
     * Reproduit le libellé anglais vanilla de l'option ENGAGE.
     * Cas particulier : quand l'ennemi fuit et que le joueur n'a aucun
     * vaisseau prêt, le vanilla ajoute "Maneuver to force a pitched battle"
     * sous l'id ENGAGE (seul cas où PURSUE coexiste avec ENGAGE).
     */
    private String getEngageLabelEn() {
        if (options != null && options.hasOption(OptionId.PURSUE)) {
            return "Maneuver to force a pitched battle";
        }
        String engageText = "Move in to engage";
        if (config != null) {
            boolean engaged = context.isEngagedInHostilities();
            if (config.firstTimeEngageOptionText != null && !engaged) {
                engageText = config.firstTimeEngageOptionText;
            }
            if (config.afterFirstTimeEngageOptionText != null && engaged) {
                engageText = config.afterFirstTimeEngageOptionText;
            }
        }
        return engageText;
    }

    // ------------------------------------------------------------------
    // Application
    // ------------------------------------------------------------------

    private void translateAll() {
        translateOptions();
        translatePrompt(this.dialog);
    }

    /**
     * Traduit toutes les options actuellement affichees (idempotent).
     * Utilise setOptionText() de l'API OptionPanelAPI.
     */
    private void translateOptions() {
        if (this.options == null) return;

        try {
            for (OptionId optionId : OptionId.values()) {
                if (!this.options.hasOption(optionId)) continue;
                String frText = getFrenchTextForOption(optionId);
                if (frText != null) {
                    this.options.setOptionText(frText, optionId);
                }
            }
        } catch (Exception e) {
            log.error("Error translating options: " + e.getMessage());
        }
    }

    /**
     * Traduit le prompt text ("You decide to...").
     */
    private void translatePrompt(InteractionDialogAPI dialog) {
        if (dialog == null) return;
        String prompt = dialog.getPromptText();
        if (prompt != null && PROMPT_TRANSLATIONS.containsKey(prompt)) {
            dialog.setPromptText(PROMPT_TRANSLATIONS.get(prompt));
        }
    }
}
