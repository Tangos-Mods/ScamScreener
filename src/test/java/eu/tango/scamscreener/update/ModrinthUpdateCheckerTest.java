package eu.tango.scamscreener.update;

import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ModrinthUpdateCheckerTest {
    @Test
    void buildVersionsUriUsesV2ProjectEndpoint() {
        assertEquals(versionsUri("[\"26.4\"]"), ModrinthUpdateChecker.buildVersionsUri("26.4").toString());
    }

    @Test
    void buildVersionsUriAsksForTheBaseVersionOfAHotfixToo() {
        assertEquals(versionsUri("[\"26.4.1\",\"26.4\"]"), ModrinthUpdateChecker.buildVersionsUri("26.4.1").toString());
    }

    @Test
    void reportsTheLatestRelease() {
        ModrinthUpdateChecker.UpdateInfo update = latestUpdate("2.7.0+26.4.1", "2.7.1+26.4.1");

        assertEquals("2.7.0+26.4.1", update.currentVersion());
        assertEquals("2.7.1+26.4.1", update.latestVersion());
    }

    @Test
    void ignoresReleasesThatAreNotNewer() {
        assertNull(latestUpdate("2.7.0+26.4.1", "2.7.0+26.4.1"));
        assertNull(latestUpdate("2.7.0+26.4.1", "2.7.0+26.4"));
        assertNull(latestUpdate("2.8.0-beta.1+26.4.1", "2.7.0+26.4.1"));
        assertNull(latestUpdate("2.10.0+26.4.1", "2.9.0+26.4.1"));
        assertNull(latestUpdate("2.7.0+26.4.1", "latest"));
    }

    @Test
    void findsTheUpdateBehindALaterPublishedBackport() {
        ModrinthUpdateChecker.UpdateInfo update = latestUpdate("2.6.1+26.3", "2.7.0+26.3", "2.6.1+26.3");

        assertEquals("2.7.0+26.3", update.latestVersion());
    }

    private static ModrinthUpdateChecker.UpdateInfo latestUpdate(String currentVersion, String... versionsInPublishOrder) {
        StringBuilder body = new StringBuilder("[");
        for (int index = 0; index < versionsInPublishOrder.length; index++) {
            body.append(index == 0 ? "" : ",").append("""
                {"version_number": "%s", "version_type": "release", "status": "listed", "date_published": "2026-12-0%dT10:00:00Z"}
                """.formatted(versionsInPublishOrder[index], index + 1));
        }

        return ModrinthUpdateChecker.parseLatestUpdate(200, body.append("]").toString(), currentVersion);
    }

    private static String versionsUri(String gameVersions) {
        return "https://api.modrinth.com/v2/project/XTB0bgAW/version?loaders="
            + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8)
            + "&game_versions="
            + URLEncoder.encode(gameVersions, StandardCharsets.UTF_8)
            + "&include_changelog=true";
    }
}
