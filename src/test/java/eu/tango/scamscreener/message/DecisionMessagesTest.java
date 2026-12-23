package eu.tango.scamscreener.message;

import eu.tango.scamscreener.lists.BlacklistEntry;
import eu.tango.scamscreener.lists.BlacklistSource;
import eu.tango.scamscreener.pipeline.data.ChatEvent;
import eu.tango.scamscreener.pipeline.data.ChatSourceType;
import eu.tango.scamscreener.pipeline.data.PipelineDecision;
import net.minecraft.network.chat.MutableComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DecisionMessagesTest {
    @AfterEach
    void tearDown() {
        AlertContextRegistry.clear();
    }

    @Test
    void riskWarningShowsReviewActionLabel() {
        MutableComponent message = DecisionMessages.riskWarning(
            ChatEvent.messageOnly("visit my island"),
            new PipelineDecision(PipelineDecision.Outcome.REVIEW, 42, "RuleStage", List.of(), List.of("Matched heuristic"))
        );

        String rendered = message.getString();
        assertTrue(rendered.contains("[review] [info]"));
        assertFalse(rendered.contains("[manage]"));
    }

    @Test
    void blacklistWarningShowsTheStoredScoreAndReason() {
        ChatEvent event = new ChatEvent("hello", null, "Sam", 1_000L, ChatSourceType.PLAYER);

        String rendered = DecisionMessages.blacklistWarning(
            event,
            new BlacklistEntry(null, "Sam", 80, "scammed me for a hyperion", BlacklistSource.PLAYER)
        ).getString();
        assertTrue(rendered.contains("Sam | 80"));
        assertTrue(rendered.contains("scammed me for a hyperion"));

        String withoutReason = DecisionMessages.blacklistWarning(
            event,
            new BlacklistEntry(null, "Sam", 50, "", BlacklistSource.PLAYER)
        ).getString();
        assertTrue(withoutReason.contains("Matched a blacklist entry."));
    }
}
