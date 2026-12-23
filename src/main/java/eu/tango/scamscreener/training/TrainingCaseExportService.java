package eu.tango.scamscreener.training;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import eu.tango.scamscreener.config.store.AsyncFileWorkQueue;
import eu.tango.scamscreener.config.store.ConfigPaths;
import eu.tango.scamscreener.pipeline.data.StageResult;
import eu.tango.scamscreener.review.ReviewCaseMessage;
import eu.tango.scamscreener.review.ReviewEntry;
import eu.tango.scamscreener.review.ReviewVerdict;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Exports reviewed cases into one canonical training file.
 */
public final class TrainingCaseExportService {
    private static final Gson GSON = new GsonBuilder()
        .disableHtmlEscaping()
        .create();
    private volatile String trainingClientId;

    public TrainingCaseExportService() {
        this("local");
    }

    public TrainingCaseExportService(String trainingClientId) {
        setTrainingClientId(trainingClientId);
    }

    public void setTrainingClientId(String trainingClientId) {
        this.trainingClientId = normalizeTrainingClientId(trainingClientId);
    }

    public String trainingClientId() {
        return trainingClientId;
    }

    /**
     * Exports the provided review entries into the default training export file.
     *
     * @param entries the review entries to export
     * @return the export result summary
     */
    public TrainingCaseExportResult exportReviewedCases(Iterable<ReviewEntry> entries) {
        return exportReviewedCases(entries, ConfigPaths.trainingCasesV2File());
    }

    /**
     * Exports the provided review entries into explicit target files.
     *
     * @param entries the review entries to export
     * @param trainingCasesFile the canonical training-case output path
     * @return the export result summary
     */
    public TrainingCaseExportResult exportReviewedCases(
        Iterable<ReviewEntry> entries,
        Path trainingCasesFile
    ) {
        return exportReviewedCasesSnapshot(snapshotEntries(entries), trainingCasesFile);
    }

    /**
     * Exports the provided review entries into the default training export file on the shared async file worker.
     *
     * @param entries the review entries to export
     * @return a future completed with the export result summary
     */
    public CompletableFuture<TrainingCaseExportResult> exportReviewedCasesAsync(Iterable<ReviewEntry> entries) {
        return exportReviewedCasesAsync(entries, ConfigPaths.trainingCasesV2File());
    }

    /**
     * Exports the provided review entries into explicit target files on the shared async file worker.
     *
     * @param entries the review entries to export
     * @param trainingCasesFile the canonical training-case output path
     * @return a future completed with the export result summary
     */
    public CompletableFuture<TrainingCaseExportResult> exportReviewedCasesAsync(
        Iterable<ReviewEntry> entries,
        Path trainingCasesFile
    ) {
        List<ReviewEntry> entrySnapshots = snapshotEntries(entries);
        return AsyncFileWorkQueue.submitTask(() -> exportReviewedCasesSnapshot(entrySnapshots, trainingCasesFile));
    }

    public static int countExportableReviewedCases(Iterable<ReviewEntry> entries) {
        int count = 0;
        if (entries == null) {
            return 0;
        }

        for (ReviewEntry entry : entries) {
            if (entry == null) {
                continue;
            }

            ReviewVerdict verdict = entry.getVerdict();
            if (verdict == ReviewVerdict.RISK || verdict == ReviewVerdict.SAFE) {
                count++;
            }
        }

        return count;
    }

    private TrainingCaseExportResult exportReviewedCasesSnapshot(
        List<ReviewEntry> entries,
        Path trainingCasesFile
    ) {
        List<ReviewEntry> exportableEntries = exportableEntries(entries);
        Map<String, TrainingCaseV2> trainingCasesById = new LinkedHashMap<>(exportableEntries.size());

        for (ReviewEntry entry : exportableEntries) {
            TrainingCaseV2 trainingCase = TrainingCaseV2Mapper.fromReviewEntry(entry, buildCaseId(entry));
            if (trainingCase == null || trainingCase.caseId() == null || trainingCase.caseId().isBlank()) {
                continue;
            }

            trainingCasesById.put(trainingCase.caseId(), trainingCase);
        }

        writeJsonLines(trainingCasesFile, List.copyOf(trainingCasesById.values()));
        return new TrainingCaseExportResult(trainingCasesById.size(), trainingCasesFile);
    }

    private static List<ReviewEntry> snapshotEntries(Iterable<ReviewEntry> entries) {
        List<ReviewEntry> snapshots = new ArrayList<>();
        if (entries == null) {
            return snapshots;
        }

        for (ReviewEntry entry : entries) {
            ReviewEntry snapshot = snapshotEntry(entry);
            if (snapshot != null) {
                snapshots.add(snapshot);
            }
        }

        return snapshots;
    }

    private static List<ReviewEntry> exportableEntries(Iterable<ReviewEntry> entries) {
        List<ReviewEntry> exportableEntries = new ArrayList<>();
        if (entries == null) {
            return exportableEntries;
        }

        for (ReviewEntry entry : entries) {
            if (entry == null) {
                continue;
            }
            ReviewVerdict verdict = entry.getVerdict();
            if (verdict != ReviewVerdict.RISK && verdict != ReviewVerdict.SAFE) {
                continue;
            }

            exportableEntries.add(entry);
        }

        exportableEntries.sort(Comparator
            .comparingLong(ReviewEntry::getCapturedAtMs)
            .thenComparing(ReviewEntry::getId));
        return exportableEntries;
    }

    private static ReviewEntry snapshotEntry(ReviewEntry entry) {
        if (entry == null || entry.getId() == null || entry.getId().isBlank()) {
            return null;
        }

        List<StageResult> stageResults = new ArrayList<>();
        for (StageResult stageResult : entry.getStageResults()) {
            if (stageResult != null) {
                stageResults.add(stageResult);
            }
        }

        List<ReviewCaseMessage> caseMessages = new ArrayList<>();
        for (ReviewCaseMessage caseMessage : entry.getCaseMessages()) {
            if (caseMessage == null) {
                continue;
            }

            ReviewCaseMessage snapshotCaseMessage = new ReviewCaseMessage(
                caseMessage.getMessageIndex(),
                caseMessage.getSpeakerRole(),
                caseMessage.getMessageSourceType(),
                caseMessage.getCleanText(),
                caseMessage.isTriggerMessage(),
                caseMessage.getCaseRole(),
                caseMessage.getSignalTagIds(),
                caseMessage.getAdvancedRuleSelections()
            );
            snapshotCaseMessage.setCaseRole(caseMessage.getCaseRole());
            caseMessages.add(snapshotCaseMessage);
        }

        ReviewEntry snapshot = new ReviewEntry(
            entry.getId(),
            entry.getSenderUuid(),
            entry.getSenderName(),
            entry.getMessage(),
            entry.getScore(),
            entry.getDecidedByStage(),
            entry.getCapturedAtMs(),
            entry.getReasons(),
            stageResults,
            caseMessages
        );
        snapshot.setVerdict(entry.getVerdict());
        return snapshot;
    }

    private static void writeJsonLines(Path path, List<?> rows) {
        if (path == null) {
            return;
        }

        StringBuilder content = new StringBuilder();
        if (rows != null) {
            for (Object row : rows) {
                if (row == null) {
                    continue;
                }
                if (content.length() > 0) {
                    content.append('\n');
                }
                content.append(GSON.toJson(row));
            }
        }

        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            // writeString() would reject text that was cut in the middle of an emoji.
            Files.write(path, content.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to export training cases to " + path, exception);
        }
    }

    private String buildCaseId(ReviewEntry entry) {
        String reviewEntryId = entry == null || entry.getId() == null ? "" : entry.getId().trim();
        if (reviewEntryId.isBlank()) {
            return trainingClientId;
        }

        return trainingClientId + "." + reviewEntryId;
    }

    private static String normalizeTrainingClientId(String trainingClientId) {
        if (trainingClientId == null || trainingClientId.isBlank()) {
            return "local";
        }

        return trainingClientId.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * One export summary.
     *
     * @param exportedCaseCount number of canonical training cases written
     * @param trainingCasesFile the canonical export path
     */
    public record TrainingCaseExportResult(
        int exportedCaseCount,
        Path trainingCasesFile
    ) {
    }
}
