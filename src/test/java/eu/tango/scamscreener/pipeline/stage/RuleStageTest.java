package eu.tango.scamscreener.pipeline.stage;

import eu.tango.scamscreener.config.data.RulesConfig;
import eu.tango.scamscreener.pipeline.core.Stage;
import eu.tango.scamscreener.pipeline.data.ChatEvent;
import eu.tango.scamscreener.pipeline.data.ChatSourceType;
import eu.tango.scamscreener.pipeline.data.StageResult;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleStageTest {
    @Test
    void scoresObviousRiskPatterns() {
        ChatEvent event = ChatEvent.messageOnly(
            "Add me on Discord test#1234 and pay first for free rank right now",
            ChatSourceType.PLAYER
        );

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(105, result.getScoreDelta());
        assertTrue(result.getReason().contains("External platform push"));
        assertTrue(result.getReason().contains("Upfront payment wording"));
        assertTrue(result.getReason().contains("Too-good-to-be-true wording"));
        assertTrue(result.getReason().contains("Urgency wording"));
        assertTrue(result.getReason().contains("Discord handle with platform mention"));
    }

    @Test
    void aBrokenCustomPatternOnlyDisablesItsOwnRule() {
        RulesConfig rulesConfig = new RulesConfig();
        rulesConfig.ruleStage().setMiddlemanPattern("(middleman");
        rulesConfig.ruleStage().setSuspiciousLinkPattern("[");

        StageResult result = new RuleStage(rulesConfig).apply(ChatEvent.messageOnly("pay first then i give you the item", ChatSourceType.PLAYER));

        assertTrue(result.getReason().contains("Upfront payment"), result.getReason());
    }

    @Test
    void ignoresPlainUrgencyWithoutOtherRiskSignals() {
        ChatEvent event = ChatEvent.messageOnly("I need this right now please", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(0, result.getScoreDelta());
        assertFalse(result.hasReason());
    }

    @Test
    void ignoresBareCallAndUrgencyWithoutOtherRiskSignals() {
        ChatEvent event = ChatEvent.messageOnly("can you call me right now", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(0, result.getScoreDelta());
        assertFalse(result.hasReason());
    }

    @Test
    void ignoresCasualStandaloneVcMentions() {
        StageResult result = new RuleStage().apply(ChatEvent.messageOnly(
            "its scarily quiet bc my gf left call and my friend got off vc",
            ChatSourceType.PLAYER
        ));

        assertEquals(0, result.getScoreDelta());
        assertFalse(result.hasReason());
    }

    @Test
    void keepsDirectedVcRedirects() {
        StageResult result = new RuleStage().apply(ChatEvent.messageOnly(
            "join vc",
            ChatSourceType.PLAYER
        ));

        assertEquals(8, result.getScoreDelta());
        assertTrue(result.getReason().contains("External platform push"));
    }

    @Test
    void suppressesTradeUrgencyWithoutSuspiciousContext() {
        ChatEvent event = ChatEvent.messageOnly("quick payment please", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(0, result.getScoreDelta());
        assertFalse(result.hasReason());
    }

    @Test
    void keepsUrgencyWhenTradeContextAlsoHasSuspiciousSignals() {
        ChatEvent event = ChatEvent.messageOnly("add me on discord for quick payment", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(18, result.getScoreDelta());
        assertTrue(result.getReason().contains("External platform push"));
        assertTrue(result.getReason().contains("Urgency wording"));
    }

    @Test
    void scoresTrustWithoutOtherSuspiciousContext() {
        ChatEvent event = ChatEvent.messageOnly("trust me i am legit", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(4, result.getScoreDelta());
        assertTrue(result.getReason().contains("Trust manipulation wording"));
    }

    @Test
    void scoresCoercionThreats() {
        ChatEvent event = ChatEvent.messageOnly("you will not get your stuff back", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(20, result.getScoreDelta());
        assertTrue(result.getReason().contains("Coercion or extortion wording"));
    }

    @Test
    void scoresLinkRedirectCombo() {
        ChatEvent event = ChatEvent.messageOnly(
            "join my discord https://discord.gg/test",
            ChatSourceType.PLAYER
        );

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(38, result.getScoreDelta());
        assertTrue(result.getReason().contains("Suspicious link"));
        assertTrue(result.getReason().contains("External platform push"));
        assertTrue(result.getReason().contains("Link plus off-platform redirect"));
    }

    @Test
    void ignoresDiscordLinkScoresInSecurityWarnings() {
        StageResult result = new RuleStage().apply(ChatEvent.messageOnly(
            "Please be mindful of Discord links as they may pose a security risk: https://discord.gg/example",
            ChatSourceType.PLAYER
        ));

        assertEquals(0, result.getScoreDelta());
        assertFalse(result.hasReason());
    }

    @Test
    void scoresTrustPaymentCombo() {
        ChatEvent event = ChatEvent.messageOnly("trust me and pay first", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(44, result.getScoreDelta());
        assertTrue(result.getReason().contains("Trust manipulation wording"));
        assertTrue(result.getReason().contains("Upfront payment wording"));
        assertTrue(result.getReason().contains("Trust framing plus upfront payment"));
    }

    @Test
    void scoresUrgencyAccountCombo() {
        ChatEvent event = ChatEvent.messageOnly(
            "need it right now send your verification code",
            ChatSourceType.PLAYER
        );

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(60, result.getScoreDelta());
        assertTrue(result.getReason().contains("Urgency wording"));
        assertTrue(result.getReason().contains("Sensitive account wording"));
        assertTrue(result.getReason().contains("Urgency paired with sensitive account request"));
    }

    @Test
    void scoresConcreteAccountRequestsStrongly() {
        StageResult result = new RuleStage().apply(ChatEvent.messageOnly(
            "send me your verification code",
            ChatSourceType.PLAYER
        ));

        assertEquals(35, result.getScoreDelta());
        assertTrue(result.getReason().contains("Sensitive account wording"));
    }

    @Test
    void scoresAccountMentionsLow() {
        StageResult result = new RuleStage().apply(ChatEvent.messageOnly(
            "what is otp?",
            ChatSourceType.PLAYER
        ));

        assertEquals(3, result.getScoreDelta());
        assertTrue(result.getReason().contains("Sensitive account mention"));
    }

    @Test
    void scoresMiddlemanProofCombo() {
        ChatEvent event = ChatEvent.messageOnly("middleman here i have proof", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(35, result.getScoreDelta());
        assertTrue(result.getReason().contains("Middleman claim"));
        assertTrue(result.getReason().contains("Proof or vouch bait"));
        assertTrue(result.getReason().contains("Middleman claim plus proof bait"));
    }

    @Test
    void ignoresBenignPlayerChat() {
        ChatEvent event = ChatEvent.messageOnly("Ich spiele Hypixel Skyblock", ChatSourceType.PLAYER);

        StageResult result = new RuleStage().apply(event);

        assertEquals(Stage.Decision.PASS, result.getDecision());
        assertEquals(0, result.getScoreDelta());
        assertFalse(result.hasReason());
    }

    @Test
    void keepsStandaloneTooGoodWordingBelowReviewThreshold() {
        StageResult guaranteed = new RuleStage().apply(ChatEvent.messageOnly("310 until guaranteed diamond slug", ChatSourceType.PLAYER));
        StageResult dupe = new RuleStage().apply(ChatEvent.messageOnly("= no dupe", ChatSourceType.PLAYER));

        assertEquals(12, guaranteed.getScoreDelta());
        assertTrue(guaranteed.getReason().contains("Too-good-to-be-true wording"));
        assertEquals(12, dupe.getScoreDelta());
    }

    @Test
    void scoresCoercionThreatsWithContractions() {
        for (String message : List.of(
            "you won't get your stuff back",
            "you won\u2019t get your stuff back",
            "you wont get your stuff back",
            "if you don't join vc i sell it"
        )) {
            StageResult result = new RuleStage().apply(ChatEvent.messageOnly(message, ChatSourceType.PLAYER));

            assertTrue(result.getReason().contains("Coercion or extortion wording"), message);
        }
    }

    @Test
    void phrasesMatchWithApostrophesAndUmlauts() {
        RulesConfig rulesConfig = new RulesConfig();
        rulesConfig.ruleStage().trustPhrases().add("vertrau mir f\u00fcr immer");
        RuleStage stage = new RuleStage(rulesConfig);

        for (String message : List.of("it's legit", "it\u2019s legit", "vertrau mir f\u00fcr immer")) {
            StageResult result = stage.apply(ChatEvent.messageOnly(message, ChatSourceType.PLAYER));

            assertTrue(result.getReason().contains("Trust manipulation wording"), message);
        }
        assertTrue(stage.apply(ChatEvent.messageOnly("don't wait, send your verification code", ChatSourceType.PLAYER))
            .getReason().contains("Urgency wording"));
    }

    @Test
    void disabledCombosLeaveNoReason() {
        RulesConfig rulesConfig = new RulesConfig();
        rulesConfig.ruleStage().setLinkRedirectComboEnabled(false);
        rulesConfig.ruleStage().setTrustPaymentComboEnabled(false);
        rulesConfig.ruleStage().setUrgencyAccountComboEnabled(false);
        rulesConfig.ruleStage().setMiddlemanProofComboEnabled(false);

        StageResult result = new RuleStage(rulesConfig).apply(ChatEvent.messageOnly(
            "trust me pay first, join my discord https://discord.gg/test right now, send your password, trusted middleman i have proof",
            ChatSourceType.PLAYER
        ));

        assertTrue(result.getScoreDelta() > 0);
        assertTrue(result.getReasonIds().stream().noneMatch(id -> id.endsWith("_combo")), result.getReasonIds().toString());
    }

    @Test
    void customPatternsIgnoreCase() {
        RulesConfig rulesConfig = new RulesConfig();
        rulesConfig.ruleStage().setExternalPlatformPattern("\\b(?:Signal|PayPal)\\b");

        StageResult result = new RuleStage(rulesConfig).apply(ChatEvent.messageOnly("send via PayPal", ChatSourceType.PLAYER));

        assertTrue(result.getReason().contains("External platform push"), result.getReason());
    }
}
