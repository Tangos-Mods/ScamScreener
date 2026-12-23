package eu.tango.scamscreener.chat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatRecognitionTest {
    @ParameterizedTest(name = "{0}: {2}")
    @CsvFileSource(resources = "/hypixel-chat-lines.txt", delimiterString = "=>")
    void recognizesHypixelChatLines(ChatLineClassifier.ChatLineType type, String sender, String line) {
        ChatLineClassifier.Analysis analysis = ChatLineClassifier.analyze(line);

        assertEquals(type, analysis.type());
        assertEquals(sender, analysis.parsedPlayerLine() == null ? null : analysis.parsedPlayerLine().senderName());
    }
}
