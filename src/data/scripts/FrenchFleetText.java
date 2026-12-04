/*
 * Starsector Language Pack - French
 * Copyright (c) Mipsou
 * Licensed under the EUPL v1.2 (see LICENSE).
 */
package data.scripts;

/**
 * Rendu FR des mots anglais insérés par FleetInteractionDialogPluginImpl.getString
 * dans les textes strings.json (voir FrenchFleetInteractionDialogPlugin.getString).
 * Classe séparée : testable sans le jeu.
 */
public final class FrenchFleetText {
    private FrenchFleetText() {}

    private static final String[][] FORCES = {
        // forme FR (rédigée pour « Vos forces » au pluriel), forme « Votre camp » au singulier
        {"Your forces were défaite", "Vos forces ont été défaites", "Votre camp a été défait"},
        {"Your forces were écrasée", "Vos forces ont été écrasées", "Votre camp a été écrasé"},
        {"Your forces were victorieuse", "Vos forces ont été victorieuses", "Votre camp a été victorieux"},
        {"Your forces were en mesure", "Vos forces ont été en mesure", "Votre camp a été en mesure"},
        {"Your forces were a ", "Vos forces ont ", "Votre camp a "},
    };

    private static final String[][] FLEET_WORDS = {
        {"La fighter wing ", "L'escadrille "}, {"La ship ", "Le vaisseau "}, {"La fleet ", "La flotte "},
        {"la fighter wing ", "l'escadrille "}, {"la ship ", "le vaisseau "}, {"la fleet ", "la flotte "},
        {"otre fighter wing", "otre escadrille"}, {"otre ship", "otre vaisseau"}, {"otre fleet", "otre flotte"},
    };

    /** Table pure (testable sans le jeu). */
    public static String frenchSubstitutions(String s) {
        for (String[] f : FORCES) {
            String side = f[0].replace("Your forces were", "Your side was");
            s = s.replace(f[0], f[1]).replace(side, f[2]);
        }
        for (String[] w : FLEET_WORDS) s = s.replace(w[0], w[1]);
        return s;
    }
}
