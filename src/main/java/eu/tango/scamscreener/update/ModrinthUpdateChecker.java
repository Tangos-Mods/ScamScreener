package eu.tango.scamscreener.update;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import eu.tango.scamscreener.ScamScreenerMod;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Lightweight Modrinth update checker used for join-time notifications.
 */
public final class ModrinthUpdateChecker {
    private static final String MODRINTH_PROJECT_ID = "XTB0bgAW";
    private static final String MODRINTH_PROJECT_URL = "https://modrinth.com/project/" + MODRINTH_PROJECT_ID;
    private static final String RELEASE_CHANNEL = "release";
    private static final long MIN_CHECK_INTERVAL_MS = 5L * 60L * 1000L;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .build();
    private static final Gson GSON = new Gson();
    private static final Object LOCK = new Object();

    private static volatile boolean checkInProgress;
    private static volatile long lastCheckFinishedAtMs;
    private static volatile UpdateInfo cachedUpdate;

    private ModrinthUpdateChecker() {
    }

    /**
     * Checks Modrinth for a newer listed release for the current Fabric target.
     *
     * @param onUpdateAvailable callback invoked when a newer version is found
     */
    public static void checkOnJoin(Consumer<UpdateInfo> onUpdateAvailable) {
        if (onUpdateAvailable == null || FabricLoader.getInstance().isDevelopmentEnvironment()) {
            return;
        }

        long now = System.currentTimeMillis();
        UpdateInfo cached = cachedUpdate;
        if (cached != null && now - lastCheckFinishedAtMs < MIN_CHECK_INTERVAL_MS) {
            onUpdateAvailable.accept(cached);
            return;
        }
        if (now - lastCheckFinishedAtMs < MIN_CHECK_INTERVAL_MS) {
            return;
        }

        synchronized (LOCK) {
            if (checkInProgress) {
                return;
            }
            if (cachedUpdate != null && now - lastCheckFinishedAtMs < MIN_CHECK_INTERVAL_MS) {
                onUpdateAvailable.accept(cachedUpdate);
                return;
            }

            checkInProgress = true;
        }

        fetchLatestUpdateAsync()
            .whenComplete((updateInfo, throwable) -> {
                synchronized (LOCK) {
                    checkInProgress = false;
                    lastCheckFinishedAtMs = System.currentTimeMillis();
                    cachedUpdate = throwable == null ? updateInfo : null;
                }

                if (throwable != null) {
                    ScamScreenerMod.LOGGER.debug("Modrinth update check failed.", throwable);
                    return;
                }
                if (updateInfo != null) {
                    onUpdateAvailable.accept(updateInfo);
                }
            });
    }

    private static CompletableFuture<UpdateInfo> fetchLatestUpdateAsync() {
        String currentVersion = currentVersion();
        HttpRequest request = HttpRequest.newBuilder(buildVersionsUri(ScamScreenerMod.MINECRAFT))
            .header("Accept", "application/json")
            .header("User-Agent", "ScamScreener/" + currentVersion)
            .timeout(REQUEST_TIMEOUT)
            .GET()
            .build();

        return HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
            // The request timeout ends with the headers, this one covers the body too.
            .orTimeout(REQUEST_TIMEOUT.toSeconds(), TimeUnit.SECONDS)
            .thenApply(response -> parseLatestUpdate(response.statusCode(), response.body(), currentVersion));
    }

    static URI buildVersionsUri(String minecraftVersion) {
        String loaders = URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8);
        // The next build for 26.4.x may only be listed for 26.4 and a newer hotfix.
        String baseVersion = minecraftVersion.replaceFirst("^(\\d+\\.\\d+)\\..*", "$1");
        String gameVersions = URLEncoder.encode(
            GSON.toJson(Stream.of(minecraftVersion, baseVersion).distinct().toList()),
            StandardCharsets.UTF_8
        );
        return URI.create(
            "https://api.modrinth.com/v2/project/" + MODRINTH_PROJECT_ID
                + "/version?loaders=" + loaders
                + "&game_versions=" + gameVersions
                + "&include_changelog=true"
        );
    }

    static UpdateInfo parseLatestUpdate(int statusCode, String body, String currentVersion) {
        if (statusCode / 100 != 2 || body == null || body.isBlank()) {
            return null;
        }

        ModrinthVersion[] versions = GSON.fromJson(body, ModrinthVersion[].class);
        if (versions == null || versions.length == 0) {
            return null;
        }

        ModrinthVersion latestVersion = Arrays.stream(versions)
            .filter(version -> isEligibleVersion(version) && isNewer(version.versionNumber, currentVersion))
            .max(Comparator.comparing(ModrinthUpdateChecker::publishedAt))
            .orElse(null);
        if (latestVersion == null) {
            return null;
        }

        return new UpdateInfo(
            currentVersion,
            normalizeVersion(latestVersion.versionNumber),
            MODRINTH_PROJECT_URL,
            latestVersion.changelog == null ? "" : latestVersion.changelog
        );
    }

    private static boolean isEligibleVersion(ModrinthVersion version) {
        if (version == null) {
            return false;
        }

        String versionNumber = normalizeVersion(version.versionNumber);
        if (versionNumber.isBlank()) {
            return false;
        }

        String versionType = version.versionType == null ? "" : version.versionType.trim();
        if (!versionType.isBlank() && !RELEASE_CHANNEL.equalsIgnoreCase(versionType)) {
            return false;
        }

        String status = version.status == null ? "" : version.status.trim();
        return status.isBlank() || "listed".equalsIgnoreCase(status);
    }

    private static boolean isNewer(String versionNumber, String currentVersion) {
        try {
            Version current = SemanticVersion.parse(normalizeVersion(currentVersion));
            return SemanticVersion.parse(normalizeVersion(versionNumber)).compareTo(current) > 0;
        } catch (VersionParsingException exception) {
            return false;
        }
    }

    private static Instant publishedAt(ModrinthVersion version) {
        if (version == null || version.datePublished == null || version.datePublished.isBlank()) {
            return Instant.EPOCH;
        }

        try {
            return Instant.parse(version.datePublished);
        } catch (RuntimeException exception) {
            return Instant.EPOCH;
        }
    }

    private static String currentVersion() {
        return FabricLoader.getInstance()
            .getModContainer("scamscreener")
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse(ScamScreenerMod.VERSION + "+" + ScamScreenerMod.MINECRAFT);
    }

    private static String normalizeVersion(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }

        String normalized = value.trim();
        if (normalized.startsWith("v") || normalized.startsWith("V")) {
            normalized = normalized.substring(1).trim();
        }
        return normalized;
    }

    private static final class ModrinthVersion {
        @SerializedName("version_number")
        private String versionNumber;
        @SerializedName("version_type")
        private String versionType;
        @SerializedName("date_published")
        private String datePublished;
        private String status;
        private String changelog;
    }

    public record UpdateInfo(
        String currentVersion,
        String latestVersion,
        String modrinthUrl,
        String changelog
    ) {
    }
}
