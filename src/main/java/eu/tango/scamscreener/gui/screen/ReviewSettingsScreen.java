package eu.tango.scamscreener.gui.screen;

import eu.tango.scamscreener.ScamScreenerRuntime;
import eu.tango.scamscreener.config.data.AutoCaptureAlertLevel;
import eu.tango.scamscreener.config.data.RuntimeConfig;
import eu.tango.scamscreener.gui.base.BaseScreen;
import eu.tango.scamscreener.training.TrainingUploadReminder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Review queue behavior and maintenance screen.
 */
public final class ReviewSettingsScreen extends BaseScreen {
    private static final int MIN_REVIEW_CAPACITY = 25;
    private static final int MAX_REVIEW_CAPACITY = 500;
    private static final int REVIEW_CAPACITY_STEP = 25;
    private static final int SUMMARY_TO_CONTROLS_GAP = 56;

    private Button captureEnabledButton;
    private Button trainingUploadReminderButton;
    private Button maxEntriesButton;
    private Button clearQueueButton;
    private Button resetDetectionStateButton;

    /**
     * Creates the review settings screen.
     *
     * @param parent the parent screen to return to
     */
    public ReviewSettingsScreen(Screen parent) {
        super(Component.literal("ScamScreener Review"), parent);
    }

    /**
     * Builds the review settings and maintenance actions.
     */
    @Override
    protected void init() {
        ColumnState column = defaultColumnState();
        int contentWidth = column.buttonWidth();
        int x = column.x();
        int y = column.y() + SUMMARY_TO_CONTROLS_GAP;

        captureEnabledButton = addRenderableWidget(
            Button.builder(Component.empty(), button -> toggleCaptureEnabled())
                .bounds(x, y, contentWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        y += ROW_HEIGHT;

        trainingUploadReminderButton = addRenderableWidget(
            Button.builder(Component.empty(), button -> toggleTrainingUploadReminder())
                .bounds(x, y, contentWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        y += ROW_HEIGHT;

        maxEntriesButton = addRenderableWidget(
            Button.builder(Component.empty(), button -> cycleMaxEntries())
                .bounds(x, y, contentWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        y += ROW_HEIGHT;

        int halfWidth = splitWidth(contentWidth, 2, DEFAULT_SPLIT_GAP);
        int rightX = columnX(x, halfWidth, DEFAULT_SPLIT_GAP, 1);
        clearQueueButton = addRenderableWidget(
            Button.builder(Component.literal("Clear Review Queue"), button -> clearReviewQueue())
                .bounds(x, y, halfWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        resetDetectionStateButton = addRenderableWidget(
            Button.builder(Component.literal("Reset Detection State"), button -> resetDetectionState())
                .bounds(rightX, y, halfWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        y += ROW_HEIGHT;

        addRenderableWidget(
            Button.builder(Component.literal("Open Review Queue"), button -> this.minecraft.gui.setScreen(new ReviewScreen(this)))
                .bounds(x, y, halfWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        addRenderableWidget(
            Button.builder(Component.literal("Runtime Settings"), button -> this.minecraft.gui.setScreen(new RuntimeSettingsScreen(this)))
                .bounds(rightX, y, halfWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );

        addBackButton(contentWidth);
        refreshButtons();
    }

    /**
     * Draws the current review runtime summary.
     *
     * @param context the current draw context
     * @param mouseX the current mouse x position
     * @param mouseY the current mouse y position
     */
    @Override
    protected void renderContent(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        ScamScreenerRuntime runtime = ScamScreenerRuntime.getInstance();
        int left = centeredX(defaultButtonWidth());
        int y = CONTENT_TOP - 18;

        drawSectionTitle(context, left, y, "Review Queue");
        y += 12;
        drawLine(context, left, y, "Auto-capture stores REVIEW outcomes as queue cases.");
        y += 12;
        drawLine(context, left, y, "It does not auto-open the case-review screen.");
        y += 12;
        drawLine(context, left, y, "Exported JSONL files can be uploaded in the Training Hub.");
        y += 12;
        drawLine(context, left, y, "Reminders appear every 30 minutes above 5 SAFE/RISK cases.");
        y += 12;
        drawLine(context, left, y, "Current Entries: " + runtime.reviewStore().entries().size() + " / " + runtime.reviewStore().maxEntries());
    }

    private void toggleCaptureEnabled() {
        RuntimeConfig config = ScamScreenerRuntime.getInstance().config();
        boolean enable = config.effectiveAutoCaptureLevel() == AutoCaptureAlertLevel.OFF;
        config.review().setCaptureEnabled(enable);
        if (enable && config.alerts().autoCaptureLevel() == AutoCaptureAlertLevel.OFF) {
            config.alerts().setAutoCaptureLevel(AutoCaptureAlertLevel.MEDIUM);
        }
        ScamScreenerRuntime.getInstance().saveConfig();
        refreshButtons();
    }

    private void toggleTrainingUploadReminder() {
        RuntimeConfig.ReviewSettings review = ScamScreenerRuntime.getInstance().config().review();
        review.setTrainingUploadReminderEnabled(!review.isTrainingUploadReminderEnabled());
        ScamScreenerRuntime.getInstance().saveConfig();
        TrainingUploadReminder.resetTimer();
        refreshButtons();
    }

    private void cycleMaxEntries() {
        RuntimeConfig.ReviewSettings review = ScamScreenerRuntime.getInstance().config().review();
        int nextValue = review.maxEntries() + REVIEW_CAPACITY_STEP;
        if (nextValue > MAX_REVIEW_CAPACITY) {
            // Start over with the smallest capacity that still holds every stored case.
            int storedEntries = ScamScreenerRuntime.getInstance().reviewStore().entries().size();
            nextValue = Math.max(MIN_REVIEW_CAPACITY, Math.ceilDiv(storedEntries, REVIEW_CAPACITY_STEP) * REVIEW_CAPACITY_STEP);
        }

        review.setMaxEntries(nextValue);
        ScamScreenerRuntime.getInstance().saveConfig();
        refreshButtons();
    }

    private void clearReviewQueue() {
        ScamScreenerRuntime.getInstance().reviewStore().clear();
        refreshButtons();
    }

    private void resetDetectionState() {
        ScamScreenerRuntime.getInstance().resetDetectionState();
        refreshButtons();
    }

    private void refreshButtons() {
        ScamScreenerRuntime runtime = ScamScreenerRuntime.getInstance();
        RuntimeConfig.ReviewSettings review = runtime.config().review();

        if (captureEnabledButton != null) {
            captureEnabledButton.setMessage(toggleText("Auto-Capture Cases: ", runtime.config().effectiveAutoCaptureLevel() != AutoCaptureAlertLevel.OFF));
        }
        if (trainingUploadReminderButton != null) {
            trainingUploadReminderButton.setMessage(toggleText("Training Upload Reminder: ", review.isTrainingUploadReminderEnabled()));
        }
        if (maxEntriesButton != null) {
            maxEntriesButton.setMessage(Component.literal("Review Queue Capacity: " + review.maxEntries()));
        }
        if (clearQueueButton != null) {
            clearQueueButton.active = !runtime.reviewStore().entries().isEmpty();
        }
        if (resetDetectionStateButton != null) {
            resetDetectionStateButton.active = true;
        }
    }
}
