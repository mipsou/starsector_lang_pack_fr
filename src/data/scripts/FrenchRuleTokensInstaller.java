/*
 * Starsector Language Pack - French
 * Copyright (c) Mipsou
 * Licensed under the EUPL v1.2 (see LICENSE).
 */
package data.scripts;

import java.util.Set;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;

/**
 * Ajoute FrenchRuleTokens à la première image de campagne (#55).
 *
 * CampaignEngine fusionne les générateurs de variables dans l'ordre d'ajout (putAll) :
 * le dernier ajouté gagne. Le jeu ajoute le sien dans CoreLifecyclePluginImpl.onGameLoad,
 * appelé APRÈS le onGameLoad du pack (QA du 29/11 : « Un man aux vêtements voyants »).
 * Ajouté à la première image, après tous les onGameLoad, le générateur FR passe en dernier.
 * Les générateurs ne sont pas sauvegardés : le script est transitoire et refait à chaque chargement.
 */
public class FrenchRuleTokensInstaller implements EveryFrameScript {

    private static final Logger log = Global.getLogger(FrenchRuleTokensInstaller.class);
    private final Set<String> ruleIds;
    private boolean done = false;

    public FrenchRuleTokensInstaller(Set<String> ruleIds) {
        this.ruleIds = ruleIds;
    }

    @Override
    public boolean isDone() {
        return done;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    @Override
    public void advance(float amount) {
        if (done) return;
        Global.getSector().getRules().addTokenReplacementGenerator(new FrenchRuleTokens(ruleIds));
        log.info("[FR] FrenchRuleTokens registered (" + ruleIds.size() + " rules)");
        done = true;
    }
}