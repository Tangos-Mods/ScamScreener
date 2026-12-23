package eu.tango.scamscreener.gui.screen;

import eu.tango.scamscreener.ScamScreenerRuntime;
import eu.tango.scamscreener.gui.base.BaseScreen;
import eu.tango.scamscreener.gui.widget.SelectableListWidget;
import eu.tango.scamscreener.message.AlertContextRegistry;
import eu.tango.scamscreener.review.ReviewActionHandler;
import eu.tango.scamscreener.review.ReviewCaseMessage;
import eu.tango.scamscreener.review.ReviewEntry;
import eu.tango.scamscreener.review.ReviewVerdict;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Review list screen using the case-oriented review workflow.
 */
public final class ReviewScreen extends BaseScreen {
    private static final int LIST_ROW_HEIGHT = 28;
    private static final int FILTER_BUTTON_WIDTH = 120;
    private static final int ACTION_COLUMNS = 4;
    private static final int FOOTER_BUTTON_GAP = 4;

    private final List<ReviewEntry> rows = new ArrayList<>();

    private boolean showHelp;
    private ReviewFilter activeFilter = ReviewFilter.ALL;
    private SelectableListWidget<ReviewEntry> listWidget;
    private EditBox searchField;
    private Button filterButton;
    private Button markRiskButton;
    private Button markSafeButton;
    private Button ignoreButton;
    private Button resetVisibleButton;
    private Button removeButton;
    private Button clearVisibleButton;
    private Button contributeTrainingButton;

    /**
     * Creates a review screen backed by the shared runtime review queue.
     *
     * @param parent the parent screen to return to
     */
    public ReviewScreen(Screen parent) {
        super(Component.literal("Review Queue"), parent);
    }

    /**
     * Builds the list layout and footer actions.
     */
    @Override
    protected void init() {
        // init runs again after a resize or a sub-screen, the search and the selection stay.
        String search = currentSearch();
        String selectedRowId = selectedRowId();
        int contentWidth = Math.min(620, this.width - 40);
        int contentX = centeredX(contentWidth);
        // Small windows drop the help lines, so the list keeps a usable height.
        showHelp = this.height >= 300;
        int controlsY = CONTENT_TOP + (showHelp ? 60 : 36);
        int searchWidth = Math.max(140, contentWidth - FILTER_BUTTON_WIDTH - DEFAULT_SPLIT_GAP);

        filterButton = addRenderableWidget(
            Button.builder(Component.empty(), button -> cycleFilter())
                .bounds(contentX, controlsY, FILTER_BUTTON_WIDTH, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        searchField = addRenderableWidget(
            new EditBox(
                this.font,
                contentX + FILTER_BUTTON_WIDTH + DEFAULT_SPLIT_GAP,
                controlsY,
                searchWidth,
                DEFAULT_BUTTON_HEIGHT,
                Component.literal("Review Search")
            )
        );
        searchField.setMaxLength(64);
        searchField.setValue(search);
        searchField.setResponder(value -> reloadRows());

        int listY = controlsY + ROW_HEIGHT;
        int buttonY = footerY() - (2 * ROW_HEIGHT);
        int listHeight = buttonY - listY - 8;
        listWidget = new SelectableListWidget<>(
            contentX,
            listY,
            contentWidth,
            listHeight,
            LIST_ROW_HEIGHT,
            this::renderRow
        );

        int buttonWidth = splitWidth(contentWidth, ACTION_COLUMNS, DEFAULT_SPLIT_GAP);
        markRiskButton = addRenderableWidget(
            Button.builder(Component.literal("Review Case"), button -> openCaseReview())
                .bounds(contentX, buttonY, buttonWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        markSafeButton = addRenderableWidget(
            Button.builder(Component.literal("Info"), button -> openInfo())
                .bounds(columnX(contentX, buttonWidth, DEFAULT_SPLIT_GAP, 1), buttonY, buttonWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        ignoreButton = addRenderableWidget(
            Button.builder(Component.literal("Dismiss"), button -> setSelectedVerdict(ReviewVerdict.IGNORED))
                .bounds(columnX(contentX, buttonWidth, DEFAULT_SPLIT_GAP, 2), buttonY, buttonWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        resetVisibleButton = addRenderableWidget(
            Button.builder(Component.literal("New Case"), button -> openNewCase())
                .bounds(columnX(contentX, buttonWidth, DEFAULT_SPLIT_GAP, 3), buttonY, buttonWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );

        buttonY += ROW_HEIGHT;
        int lowerButtonWidth = splitWidth(contentWidth, 2, DEFAULT_SPLIT_GAP);
        removeButton = addRenderableWidget(
            Button.builder(Component.literal("Remove"), button -> removeSelectedEntry())
                .bounds(contentX, buttonY, lowerButtonWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
        clearVisibleButton = addRenderableWidget(
            Button.builder(Component.literal("Clear Visible"), button -> clearVisible())
                .bounds(columnX(contentX, lowerButtonWidth, DEFAULT_SPLIT_GAP, 1), buttonY, lowerButtonWidth, DEFAULT_BUTTON_HEIGHT)
                .build()
        );

        int footerButtonWidth = splitWidth(contentWidth, 3, FOOTER_BUTTON_GAP);
        addFooterButton(contentX, footerButtonWidth, Component.literal("Review Settings"), button -> this.minecraft.gui.setScreen(new ReviewSettingsScreen(this)));
        contributeTrainingButton = addFooterButton(
            columnX(contentX, footerButtonWidth, FOOTER_BUTTON_GAP, 1),
            footerButtonWidth,
            Component.literal("Contribute Training Data"),
            button -> contributeTrainingData()
        );
        addFooterButton(
            columnX(contentX, footerButtonWidth, FOOTER_BUTTON_GAP, 2),
            footerButtonWidth,
            Component.literal("Back"),
            button -> onClose()
        );
        refreshFilterButton();
        reloadRows(selectedRowId);
    }

    /**
     * Draws the review summary and the list widget.
     *
     * @param context the current draw context
     * @param mouseX the current mouse x position
     * @param mouseY the current mouse y position
     */
    @Override
    protected void renderContent(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        int left = centeredX(Math.min(620, this.width - 40));
        drawSectionTitle(context, left, CONTENT_TOP, "Review Summary");
        drawLine(
            context,
            left,
            CONTENT_TOP + 12,
            "Open " + count(ReviewVerdict.PENDING)
                + " | Risk " + count(ReviewVerdict.RISK)
                + " | Safe " + count(ReviewVerdict.SAFE)
                + " | Dismissed " + count(ReviewVerdict.IGNORED)
        );
        drawLine(
            context,
            left,
            CONTENT_TOP + 24,
            "Showing " + rows.size() + " of " + ScamScreenerRuntime.getInstance().reviewStore().entries().size()
                + " | Filter " + activeFilter.label()
                + " | Search " + searchSummary()
        );
        if (showHelp) {
            drawLine(context, left, CONTENT_TOP + 36, "Select a case or start a New Case, then use Review Case to annotate context and signals.");
            drawLine(context, left, CONTENT_TOP + 48, "Training Hub uploads reviewed SAFE/RISK cases anonymously with your local client ID.");
        }

        if (listWidget != null) {
            listWidget.render(context, this.font, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && listWidget != null && listWidget.mouseClicked(event.x(), event.y(), event.button())) {
            updateActionState();
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (listWidget != null && listWidget.mouseScrolled(mouseX, mouseY, verticalAmount)) {
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void cycleFilter() {
        activeFilter = activeFilter.next();
        refreshFilterButton();
        reloadRows();
    }

    private void setSelectedVerdict(ReviewVerdict verdict) {
        ReviewEntry entry = selectedEntry().orElse(null);
        if (entry == null) {
            return;
        }

        ReviewActionHandler.setVerdict(entry, verdict);
        reloadRows(entry.getId());
    }

    private void clearVisible() {
        ScamScreenerRuntime.getInstance().reviewStore().removeAll(rows.stream().map(ReviewEntry::getId).toList());
        reloadRows(null);
    }

    private void removeSelectedEntry() {
        ReviewEntry entry = selectedEntry().orElse(null);
        if (entry == null) {
            return;
        }

        ReviewActionHandler.remove(entry);
        reloadRows(null);
    }

    private void openCaseReview() {
        ReviewEntry entry = selectedEntry().orElse(null);
        if (entry == null || this.minecraft == null) {
            return;
        }

        AlertContextRegistry.AlertContext context = AlertContextRegistry.createReviewContext(entry).orElse(null);
        if (context == null) {
            return;
        }

        this.minecraft.gui.setScreen(new AlertManageScreen(this, context));
    }

    private void openInfo() {
        ReviewEntry entry = selectedEntry().orElse(null);
        if (entry == null || this.minecraft == null) {
            return;
        }

        AlertContextRegistry.AlertContext context = AlertContextRegistry.createReviewContext(entry).orElse(null);
        if (context == null) {
            return;
        }

        this.minecraft.gui.setScreen(new AlertInfoScreen(this, context));
    }

    private void openNewCase() {
        if (this.minecraft == null) {
            return;
        }

        this.minecraft.gui.setScreen(new AlertManageScreen(this, null));
    }

    private void contributeTrainingData() {
        openTrainingHub();
    }

    private void openTrainingHub() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(new TrainingHubScreen(this));
        }
    }

    private void updateActionState() {
        boolean hasVisibleRows = !rows.isEmpty();
        boolean hasSelection = selectedEntry().isPresent();

        if (markRiskButton != null) {
            markRiskButton.active = hasSelection;
        }
        if (markSafeButton != null) {
            markSafeButton.active = hasSelection;
        }
        if (ignoreButton != null) {
            ignoreButton.active = hasSelection;
        }
        if (resetVisibleButton != null) {
            resetVisibleButton.active = true;
        }
        if (removeButton != null) {
            removeButton.active = hasSelection;
        }
        if (clearVisibleButton != null) {
            clearVisibleButton.active = hasVisibleRows;
        }
        if (contributeTrainingButton != null) {
            contributeTrainingButton.active = true;
        }
    }

    private int count(ReviewVerdict target) {
        int count = 0;
        for (ReviewEntry row : rows) {
            if (row.getVerdict() == target) {
                count++;
            }
        }
        return count;
    }

    private void reloadRows() {
        reloadRows(selectedRowId());
    }

    private void reloadRows(String selectedRowId) {
        rows.clear();
        for (ReviewEntry entry : ScamScreenerRuntime.getInstance().reviewStore().entries(activeFilter.verdict(), currentSearch())) {
            rows.add(entry);
        }

        if (listWidget != null) {
            listWidget.setRows(rows);
            listWidget.setSelectedIndex(indexOfRow(selectedRowId));
        }

        updateActionState();
    }

    private int indexOfRow(String rowId) {
        if (rowId == null || rowId.isBlank()) {
            return -1;
        }

        for (int index = 0; index < rows.size(); index++) {
            if (rowId.equals(rows.get(index).getId())) {
                return index;
            }
        }

        return -1;
    }

    private void renderRow(
        GuiGraphicsExtractor context,
        net.minecraft.client.gui.Font textRenderer,
        ReviewEntry row,
        int x,
        int y,
        int width,
        int height,
        boolean hovered,
        boolean selected
    ) {
        String header = "[" + marker(row.getVerdict()) + "] (" + row.getScore() + ") " + entryDisplayName(row);

        context.text(textRenderer, Component.literal(header), x, y, opaqueColor(color(row.getVerdict())));
        context.text(textRenderer, Component.literal(entryCompactMessage(row)), x, y + 11, opaqueColor(0xFFFFFF));
    }

    private String marker(ReviewVerdict verdict) {
        return switch (verdict == null ? ReviewVerdict.PENDING : verdict) {
            case PENDING -> "O";
            case RISK -> "R";
            case SAFE -> "S";
            case IGNORED -> "D";
        };
    }

    private int color(ReviewVerdict verdict) {
        return switch (verdict == null ? ReviewVerdict.PENDING : verdict) {
            case PENDING -> 0xD0D0D0;
            case RISK -> 0xFFB366;
            case SAFE -> 0x99FF99;
            case IGNORED -> 0xB8B8B8;
        };
    }

    private void refreshFilterButton() {
        if (filterButton != null) {
            filterButton.setMessage(Component.literal("Filter: " + activeFilter.label()));
        }
    }

    private Optional<ReviewEntry> selectedEntry() {
        if (listWidget == null) {
            return Optional.empty();
        }

        return listWidget.selectedRow();
    }

    private String currentSearch() {
        if (searchField == null) {
            return "";
        }

        return searchField.getValue();
    }

    private String selectedRowId() {
        if (listWidget == null) {
            return null;
        }

        ReviewEntry row = listWidget.selectedRow().orElse(null);
        if (row == null || row.getId().isBlank()) {
            return null;
        }

        return row.getId();
    }

    private String searchSummary() {
        String currentSearch = currentSearch().trim();
        if (currentSearch.isEmpty()) {
            return "-";
        }

        return currentSearch;
    }

    private static String entryDisplayName(ReviewEntry entry) {
        if (entry == null) {
            return "Case";
        }

        String numericId = trailingNumericId(entry.getId());
        if (isManual(entry)) {
            return numericId.isBlank() ? "Manual Case" : "Manual Case #" + numericId;
        }

        return numericId.isBlank() ? "Case" : "Case #" + numericId;
    }

    private static String entryCompactMessage(ReviewEntry entry) {
        String summary = caseSummary(entry);
        if (summary.length() <= 72) {
            return summary;
        }

        return summary.substring(0, 69) + "...";
    }

    private static String caseSummary(ReviewEntry entry) {
        if (entry == null) {
            return "";
        }

        int messageCount = 0;
        int signalCount = 0;
        if (entry.hasCaseMessages()) {
            for (ReviewCaseMessage caseMessage : entry.getCaseMessages()) {
                if (caseMessage == null || caseMessage.getCleanText().isBlank()) {
                    continue;
                }
                messageCount++;
                if (caseMessage.isSignalMessage()) {
                    signalCount++;
                }
            }
        }
        if (messageCount == 0 && entry.getMessage() != null && !entry.getMessage().isBlank()) {
            messageCount = 1;
        }

        String stageLabel = entry.getDecidedByStage().isBlank() ? "Pipeline" : entry.getDecidedByStage().trim();
        if (isManual(entry)) {
            stageLabel = "Manual";
        }
        return messageCount + " messages | " + signalCount + " signals | " + stageLabel;
    }

    private static boolean isManual(ReviewEntry entry) {
        return entry.getDecidedByStage().isBlank() && entry.getStageResults().isEmpty();
    }

    private static String trailingNumericId(String rowId) {
        if (rowId == null || rowId.isBlank()) {
            return "";
        }

        int separatorIndex = rowId.lastIndexOf('-');
        return separatorIndex < 0 ? rowId.trim() : rowId.substring(separatorIndex + 1).trim();
    }

    private enum ReviewFilter {
        ALL("All", null),
        PENDING("Open", ReviewVerdict.PENDING),
        RISK("Risk", ReviewVerdict.RISK),
        SAFE("Safe", ReviewVerdict.SAFE),
        IGNORED("Dismissed", ReviewVerdict.IGNORED);

        private final String label;
        private final ReviewVerdict verdict;

        ReviewFilter(String label, ReviewVerdict verdict) {
            this.label = label;
            this.verdict = verdict;
        }

        public String label() {
            return label;
        }

        public ReviewVerdict verdict() {
            return verdict;
        }

        public ReviewFilter next() {
            ReviewFilter[] values = values();
            int nextIndex = (ordinal() + 1) % values.length;
            return values[nextIndex];
        }
    }
}
