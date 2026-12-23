package eu.tango.scamscreener.config.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaseConfigAsyncWriteQueueTest {
    @TempDir
    Path tempDir;

    @Test
    void syncSaveWinsOverOlderPendingAsyncWrite() throws IOException {
        Path configFile = tempDir.resolve("runtime.json");
        TestConfigStore store = new TestConfigStore(configFile);

        store.saveAsync(new TestConfig("older", 1));
        store.save(new TestConfig("newer", 2));

        TestConfig reloaded = store.reload();

        assertEquals("newer", reloaded.name);
        assertEquals(2, reloaded.value);
        assertTrue(Files.readString(configFile, StandardCharsets.UTF_8).contains("\"name\": \"newer\""));
    }

    @Test
    void savesTextThatWasCutInTheMiddleOfAnEmoji() {
        Path configFile = tempDir.resolve("review.json");
        TestConfigStore store = new TestConfigStore(configFile);
        store.save(new TestConfig("before", 1));

        store.save(new TestConfig("discord.gg/scam \uD83D...", 2));

        assertEquals(2, store.reload().value);
    }

    @Test
    void reloadFlushesLatestPendingAsyncWrite() {
        Path configFile = tempDir.resolve("rules.json");
        TestConfigStore store = new TestConfigStore(configFile);

        store.saveAsync(new TestConfig("first", 1));
        store.saveAsync(new TestConfig("second", 2));

        TestConfig reloaded = store.reload();

        assertEquals("second", reloaded.name);
        assertEquals(2, reloaded.value);
    }

    @Test
    void neverLeavesAHalfWrittenFileOnDisk() throws IOException {
        Path configFile = tempDir.resolve("blacklist.json");
        TestConfigStore store = new TestConfigStore(configFile);
        String largeName = "x".repeat(4_000_000);
        store.save(new TestConfig(largeName, 0));
        long completeSize = Files.size(configFile);

        for (int round = 1; round <= 5; round++) {
            store.saveAsync(new TestConfig(largeName, round));
            for (int check = 0; check < 2_000; check++) {
                assertEquals(completeSize, Files.size(configFile));
            }
        }
        AsyncFileWorkQueue.awaitIdleForTests();
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "creating links needs special rights there")
    void writesThroughALinkedConfigFile() throws IOException {
        Path sharedFile = Files.createFile(tempDir.resolve("shared.json"));
        Path configFile = Files.createSymbolicLink(tempDir.resolve("blacklist.json"), sharedFile);

        new TestConfigStore(configFile).save(new TestConfig("shared", 3));

        assertTrue(Files.isSymbolicLink(configFile));
        assertTrue(Files.readString(sharedFile, StandardCharsets.UTF_8).contains("\"value\": 3"));
    }

    @Test
    void asyncWriterBecomesIdleForTests() throws IOException {
        Path configFile = tempDir.resolve("review.json");
        TestConfigStore store = new TestConfigStore(configFile);

        store.saveAsync(new TestConfig("idle-check", 7));
        AsyncFileWorkQueue.awaitIdleForTests();

        assertTrue(Files.readString(configFile, StandardCharsets.UTF_8).contains("\"value\": 7"));
    }

    private static final class TestConfigStore extends BaseConfig<TestConfig> {
        private TestConfigStore(Path path) {
            super(path, TestConfig.class);
        }

        @Override
        protected TestConfig createDefault() {
            return new TestConfig("default", 0);
        }
    }

    private static final class TestConfig {
        private String name;
        private int value;

        private TestConfig() {
        }

        private TestConfig(String name, int value) {
            this.name = name;
            this.value = value;
        }
    }
}
