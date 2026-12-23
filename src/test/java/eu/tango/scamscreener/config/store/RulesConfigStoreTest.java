package eu.tango.scamscreener.config.store;

import eu.tango.scamscreener.config.data.RulesConfig;
import eu.tango.scamscreener.config.migration.ConfigSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RulesConfigStoreTest {
    @TempDir
    Path tempDir;

    @Test
    void loadOrCreateOverwritesOlderRulesConfigWithCurrentDefaults() throws IOException {
        Path rulesFile = tempDir.resolve("rules.json");
        Files.writeString(rulesFile, """
            {
              "version": 0,
              "ruleStage": {
                "externalPlatformPattern": "\\\\b(?:discord|telegram|teamspeak)\\\\b"
              }
            }
            """, StandardCharsets.UTF_8);

        RulesConfig config = new RulesConfigStore(rulesFile).loadOrCreate();

        assertEquals(ConfigSchema.RULES.currentVersion(), config.version());
        assertEquals(
            RulesConfig.RuleStageSettings.DEFAULT_EXTERNAL_PLATFORM_PATTERN,
            config.ruleStage().getExternalPlatformPattern()
        );

        String storedJson = Files.readString(rulesFile, StandardCharsets.UTF_8);
        assertEquals(true, storedJson.contains("\"version\": " + ConfigSchema.RULES.currentVersion()));
        assertEquals(true, storedJson.contains("join call"));
    }

    @Test
    void loadOrCreateKeepsCurrentVersionRulesConfigUntouched() throws IOException {
        Path rulesFile = tempDir.resolve("rules.json");
        Files.writeString(
            rulesFile,
            """
            {
              "version": %d,
              "ruleStage": {
                "externalPlatformPattern": "\\\\b(?:discord|telegram|teamspeak)\\\\b"
              }
            }
            """.formatted(ConfigSchema.RULES.currentVersion()),
            StandardCharsets.UTF_8
        );

        RulesConfig config = new RulesConfigStore(rulesFile).loadOrCreate();

        assertEquals(ConfigSchema.RULES.currentVersion(), config.version());
        assertEquals("\\b(?:discord|telegram|teamspeak)\\b", config.ruleStage().getExternalPlatformPattern());
    }

    @Test
    void loadOrCreateRemovesBareVcFromVersionThreeDefaultWithoutResettingOtherRules() throws IOException {
        Path rulesFile = tempDir.resolve("rules.json");
        Files.writeString(
            rulesFile,
            """
            {
              "version": 3,
              "ruleStage": {
                "externalPlatformPattern": "%s",
                "externalPlatformScore": 12
              }
            }
            """.formatted(RulesConfig.RuleStageSettings.V3_EXTERNAL_PLATFORM_PATTERN.replace("\\", "\\\\")),
            StandardCharsets.UTF_8
        );

        RulesConfig config = new RulesConfigStore(rulesFile).loadOrCreate();

        assertEquals(ConfigSchema.RULES.currentVersion(), config.version());
        assertEquals(RulesConfig.RuleStageSettings.DEFAULT_EXTERNAL_PLATFORM_PATTERN, config.ruleStage().getExternalPlatformPattern());
        assertEquals(12, config.ruleStage().getExternalPlatformScore());
    }

    @Test
    void loadOrCreateUpdatesUnchangedVersionFourDefaultsWithoutResettingOtherRules() throws IOException {
        Path rulesFile = tempDir.resolve("rules.json");
        Files.writeString(
            rulesFile,
            """
            {
              "version": 4,
              "ruleStage": {
                "externalPlatformPattern": "%s",
                "coercionThreatPattern": "%s",
                "coercionThreatScore": 33
              },
              "similarityStage": {
                "phrases": [
                  {"category": "SIM_TOO_GOOD", "phrase": "100 safe", "score": 8, "threshold": 0.74},
                  {"category": "SIM_CUSTOM", "phrase": "free hyperion", "score": 20, "threshold": 0.7}
                ]
              }
            }
            """.formatted(
                RulesConfig.RuleStageSettings.V3_EXTERNAL_PLATFORM_PATTERN.replace("\\", "\\\\"),
                RulesConfig.RuleStageSettings.V4_COERCION_THREAT_PATTERN.replace("\\", "\\\\")
            ),
            StandardCharsets.UTF_8
        );

        RulesConfig config = new RulesConfigStore(rulesFile).loadOrCreate();

        assertEquals(new RulesConfig().ruleStage().getCoercionThreatPattern(), config.ruleStage().getCoercionThreatPattern());
        assertEquals(33, config.ruleStage().getCoercionThreatScore());
        assertEquals(RulesConfig.RuleStageSettings.V3_EXTERNAL_PLATFORM_PATTERN, config.ruleStage().getExternalPlatformPattern());
        assertEquals(0.80, config.similarityStage().phrases().get(0).getThreshold());
        assertEquals(0.7, config.similarityStage().phrases().get(1).getThreshold());
    }
}
