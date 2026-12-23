package eu.tango.scamscreener.pipeline.stage;

import eu.tango.scamscreener.chat.RecentChatCache;
import eu.tango.scamscreener.config.data.RulesConfig;
import eu.tango.scamscreener.pipeline.data.ChatEvent;
import eu.tango.scamscreener.pipeline.data.ChatSourceType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class ContextStageTest {
    @Test
    void aHugeMessageLimitMeansAllCachedMessages() {
        RulesConfig rulesConfig = new RulesConfig();
        rulesConfig.contextStage().setMaxContextMessages(Integer.MAX_VALUE);
        ContextStage stage = new ContextStage(new RecentChatCache(), rulesConfig);
        ChatEvent event = new ChatEvent("hello", UUID.randomUUID(), "Alpha", 1_000L, ChatSourceType.PLAYER);

        assertDoesNotThrow(() -> stage.apply(event));
    }
}
