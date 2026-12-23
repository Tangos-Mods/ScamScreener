package eu.tango.scamscreener.gui.screen;

import eu.tango.scamscreener.ScamScreenerRuntime;
import eu.tango.scamscreener.chat.RecentChatCache;
import eu.tango.scamscreener.gui.base.BaseScreen;
import eu.tango.scamscreener.lists.BlacklistSource;
import eu.tango.scamscreener.message.AlertContextRegistry;
import eu.tango.scamscreener.message.ClientMessages;
import eu.tango.scamscreener.message.MessageDispatcher;
import eu.tango.scamscreener.pipeline.data.ChatSourceType;
import eu.tango.scamscreener.review.ReviewCaseMessage;
import eu.tango.scamscreener.review.ReviewCaseRole;
import eu.tango.scamscreener.review.ReviewEntry;
import eu.tango.scamscreener.review.ReviewSignalTag;
import eu.tango.scamscreener.review.ReviewStore;
import eu.tango.scamscreener.review.ReviewVerdict;
import eu.tango.scamscreener.training.TrainingCaseMappings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AlertManageScreen extends BaseScreen {
    private static final int LIST_TOP = 48;
    private static final int LIST_ROW_HEIGHT = 20;
    private static final int CHECKBOX_HEIGHT = 20;
    private static final int MIN_LIST_ROWS = 3;
    private static final int EDITOR_BUTTON_GAP = 4;

    private final AlertContextRegistry.AlertContext context;
    private final List<ReviewCaseMessage> caseMessages = new ArrayList<>();
    // Only known for the trigger and for messages added on this screen.
    private final Map<ReviewCaseMessage, Long> capturedTimes = new HashMap<>();
    private final List<TrainingCaseMappings.MappingOption> advancedRuleOptions = new ArrayList<>();
    private final List<SignalCheckbox> signalCheckboxes = new ArrayList<>();

    private int listX;
    private int listY;
    private int listWidth;
    private int listHeight;
    private int maxVisibleRows;
    private int listScrollOffset;
    private int selectedMessageIndex;
    private long triggerCapturedAtMs;
    private String hint = "";

    private int advancedX;
    private int advancedY;
    private int advancedWidth;
    private int advancedVisibleRows;
    private int advancedScrollOffset;
    private boolean advancedReplacesTags;
    private boolean showAdvanced;

    private int blacklistX;
    private int blockX;
    private int playerCheckboxY;
    private int playerCheckboxWidth;
    private boolean blacklistChecked;
    private boolean blockChecked;

    private Button excludeButton;
    private Button contextButton;
    private Button signalButton;
    private Button advancedButton;
    private Button addMessageButton;

    public AlertManageScreen(Screen parent, AlertContextRegistry.AlertContext context) {
        super(Component.literal("Manage Alert"), parent);
        this.context = context;
        caseMessages.addAll(copyCaseMessages(context));
        advancedRuleOptions.addAll(TrainingCaseMappings.optionsForStageResults(context == null ? List.of() : context.stageResults()));
        selectedMessageIndex = findInitialSelection(caseMessages);
        triggerCapturedAtMs = context == null ? 0L : context.capturedAtMs();
        caseMessages.stream().filter(ReviewCaseMessage::isTriggerMessage).forEach(trigger -> capturedTimes.put(trigger, triggerCapturedAtMs));
    }

    @Override
    protected void init() {
        int contentWidth = Math.min(640, Math.max(320, this.width - 30));
        int contentX = centeredX(contentWidth);
        int actionY = footerY();
        playerCheckboxY = actionY - ROW_HEIGHT;

        // Everything below the message list has a fixed height, the list gets the rest.
        int signalTagsY = (hasPlayerTarget() ? playerCheckboxY : actionY) - (2 * ROW_HEIGHT);
        int editorHeight = ROW_HEIGHT + 14;
        advancedX = contentX;
        advancedY = signalTagsY;
        advancedWidth = contentWidth;
        advancedVisibleRows = 2;
        int advancedAreaHeight = (3 * CHECKBOX_HEIGHT) + 8;
        advancedReplacesTags = signalTagsY - advancedAreaHeight - editorHeight - LIST_TOP < MIN_LIST_ROWS * LIST_ROW_HEIGHT;
        if (!advancedReplacesTags) {
            advancedY = signalTagsY + (2 * ROW_HEIGHT) - advancedAreaHeight;
            advancedVisibleRows = 3;
            signalTagsY -= advancedAreaHeight;
        }
        buildSignalCheckboxes(contentX, signalTagsY, contentWidth);
        int editorTop = signalTagsY - editorHeight;

        listX = contentX;
        listY = LIST_TOP;
        listWidth = contentWidth;
        maxVisibleRows = Math.max(1, (editorTop - listY - 4) / LIST_ROW_HEIGHT);
        listHeight = maxVisibleRows * LIST_ROW_HEIGHT;
        if (selectedMessageIndex >= 0) {
            // Keeps the selected message in view, also after a resize and after messages were added.
            listScrollOffset = clamp(listScrollOffset, selectedMessageIndex - maxVisibleRows + 1, selectedMessageIndex);
        }

        int editorButtonWidth = splitWidth(contentWidth, 5, EDITOR_BUTTON_GAP);
        excludeButton = addRenderableWidget(Button.builder(Component.literal("Exclude"), button -> setRole(ReviewCaseRole.EXCLUDED))
            .bounds(contentX, editorTop, editorButtonWidth, DEFAULT_BUTTON_HEIGHT).build());
        contextButton = addRenderableWidget(Button.builder(Component.literal("Context"), button -> setRole(ReviewCaseRole.CONTEXT))
            .bounds(columnX(contentX, editorButtonWidth, EDITOR_BUTTON_GAP, 1), editorTop, editorButtonWidth, DEFAULT_BUTTON_HEIGHT).build());
        signalButton = addRenderableWidget(Button.builder(Component.literal("Signal"), button -> setRole(ReviewCaseRole.SIGNAL))
            .bounds(columnX(contentX, editorButtonWidth, EDITOR_BUTTON_GAP, 2), editorTop, editorButtonWidth, DEFAULT_BUTTON_HEIGHT).build());
        advancedButton = addRenderableWidget(Button.builder(Component.empty(), button -> toggleAdvanced())
            .bounds(columnX(contentX, editorButtonWidth, EDITOR_BUTTON_GAP, 3), editorTop, editorButtonWidth, DEFAULT_BUTTON_HEIGHT).build());
        addMessageButton = addRenderableWidget(Button.builder(Component.literal("Add Message"), button -> openMessagePicker())
            .bounds(columnX(contentX, editorButtonWidth, EDITOR_BUTTON_GAP, 4), editorTop, editorButtonWidth, DEFAULT_BUTTON_HEIGHT).build());

        playerCheckboxWidth = splitWidth(contentWidth, 2, DEFAULT_SPLIT_GAP);
        blacklistX = contentX;
        blockX = columnX(contentX, playerCheckboxWidth, DEFAULT_SPLIT_GAP, 1);

        int actionWidth = splitWidth(contentWidth, 4, DEFAULT_SPLIT_GAP);
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
            .bounds(contentX, actionY, actionWidth, DEFAULT_BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.literal("Dismiss"), button -> submit(ReviewVerdict.IGNORED))
            .bounds(columnX(contentX, actionWidth, DEFAULT_SPLIT_GAP, 1), actionY, actionWidth, DEFAULT_BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.literal("Save Safe"), button -> submit(ReviewVerdict.SAFE))
            .bounds(columnX(contentX, actionWidth, DEFAULT_SPLIT_GAP, 2), actionY, actionWidth, DEFAULT_BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.literal("Save Risk"), button -> submit(ReviewVerdict.RISK))
            .bounds(columnX(contentX, actionWidth, DEFAULT_SPLIT_GAP, 3), actionY, actionWidth, DEFAULT_BUTTON_HEIGHT).build());
        refreshButtons();
    }

    @Override
    protected void renderContent(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        context.centeredText(this.font, Component.literal(headerLine()), this.width / 2, TITLE_Y + 12, opaqueColor(0xCCCCCC));
        drawLine(context, listX, TITLE_Y + 24, summaryLine());
        renderList(context, mouseX, mouseY);
        renderEditor(context, mouseX, mouseY);
        if (hasPlayerTarget()) {
            renderCheckbox(context, mouseX, mouseY, blacklistX, playerCheckboxY, playerCheckboxWidth, "Add player to blacklist", blacklistChecked, true);
            renderCheckbox(context, mouseX, mouseY, blockX, playerCheckboxY, playerCheckboxWidth, "Add player to /block list", blockChecked, true);
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        hint = "";
        if (event != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && handleMouseClick(event.x(), event.y())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        if (inside(mouseX, mouseY, listX, listY, listWidth, listHeight) && caseMessages.size() > maxVisibleRows) {
            listScrollOffset = clamp(listScrollOffset + (verticalAmount > 0 ? -1 : 1), 0, Math.max(0, caseMessages.size() - maxVisibleRows));
            return true;
        }
        if (showAdvanced && inside(mouseX, mouseY, advancedX, advancedY, advancedWidth, advancedHeight()) && advancedRuleOptions.size() > advancedVisibleRows) {
            advancedScrollOffset = clamp(advancedScrollOffset + (verticalAmount > 0 ? -1 : 1), 0, Math.max(0, advancedRuleOptions.size() - advancedVisibleRows));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private boolean handleMouseClick(double mouseX, double mouseY) {
        if (inside(mouseX, mouseY, listX, listY, listWidth, listHeight) && !caseMessages.isEmpty()) {
            int row = ((int) mouseY - listY) / LIST_ROW_HEIGHT;
            int absolute = listScrollOffset + row;
            if (absolute >= 0 && absolute < caseMessages.size()) {
                selectedMessageIndex = absolute;
                refreshButtons();
                return true;
            }
        }
        ReviewCaseMessage selected = selectedMessage();
        if (selected != null && selected.isSignalMessage()) {
            for (SignalCheckbox checkbox : signalCheckboxes) {
                if (signalTagsVisible() && checkbox.hit(mouseX, mouseY)) {
                    selected.toggleSignalTag(checkbox.tagId);
                    return true;
                }
            }
            if (showAdvanced && inside(mouseX, mouseY, advancedX, advancedY, advancedWidth, advancedHeight())) {
                int row = ((int) mouseY - advancedY) / CHECKBOX_HEIGHT;
                int absolute = advancedScrollOffset + row;
                if (absolute >= 0 && absolute < advancedRuleOptions.size()) {
                    selected.toggleAdvancedRuleSelection(advancedRuleOptions.get(absolute).id());
                    return true;
                }
            }
        }
        if (hasPlayerTarget() && inside(mouseX, mouseY, blacklistX, playerCheckboxY, playerCheckboxWidth, CHECKBOX_HEIGHT)) {
            blacklistChecked = !blacklistChecked;
            return true;
        }
        if (hasPlayerTarget() && inside(mouseX, mouseY, blockX, playerCheckboxY, playerCheckboxWidth, CHECKBOX_HEIGHT)) {
            blockChecked = !blockChecked;
            return true;
        }
        return false;
    }

    private void buildSignalCheckboxes(int x, int y, int width) {
        signalCheckboxes.clear();
        int columnWidth = splitWidth(width, 4, DEFAULT_SPLIT_GAP);
        int column = 0;
        int row = 0;
        for (ReviewSignalTag tag : ReviewSignalTag.values()) {
            signalCheckboxes.add(new SignalCheckbox(
                columnX(x, columnWidth, DEFAULT_SPLIT_GAP, column),
                y + (row * ROW_HEIGHT),
                columnWidth,
                tag.id(),
                tag.label()
            ));
            column++;
            if (column >= 4) {
                column = 0;
                row++;
            }
        }
    }

    private void refreshButtons() {
        boolean hasSelection = selectedMessage() != null;
        if (excludeButton != null) {
            excludeButton.active = hasSelection;
        }
        if (contextButton != null) {
            contextButton.active = hasSelection;
        }
        if (signalButton != null) {
            signalButton.active = hasSelection;
        }
        if (advancedButton != null) {
            advancedButton.active = hasSelection;
            advancedButton.setMessage(toggleText("Advanced: ", showAdvanced));
        }
        if (addMessageButton != null) {
            addMessageButton.active = this.minecraft != null;
        }
    }

    private void toggleAdvanced() {
        showAdvanced = !showAdvanced;
        if (!showAdvanced) {
            advancedScrollOffset = 0;
        }
        refreshButtons();
    }

    private void setRole(ReviewCaseRole role) {
        ReviewCaseMessage selected = selectedMessage();
        if (selected == null) {
            return;
        }
        selected.setCaseRole(role);
        if (role != ReviewCaseRole.SIGNAL) {
            selected.clearSignalAnnotations();
        }
        hint = "";
    }

    private void openMessagePicker() {
        if (this.minecraft == null) {
            return;
        }

        this.minecraft.gui.setScreen(new CaseMessagePickerScreen(this, defaultPickerFilter()));
    }

    private void submit(ReviewVerdict verdict) {
        int included = includedCount();
        int signals = signalCount();
        if (verdict != ReviewVerdict.IGNORED && included == 0) {
            hint = "No case selected. Mark at least one message as Context or Signal.";
            return;
        }
        if (verdict == ReviewVerdict.RISK && signals == 0) {
            hint = "Risk review needs at least one Signal message.";
            return;
        }
        // Dismissing a new case without any message has nothing to store.
        if (!caseMessages.isEmpty() || linkedReviewEntry(context).isPresent()) {
            ReviewEntry entry = ensureReviewEntry();
            entry.replaceCaseMessages(copyCaseMessages(caseMessages));
            ScamScreenerRuntime.getInstance().reviewStore().setVerdict(entry.getId(), verdict);
            MessageDispatcher.reply(ClientMessages.caseReviewSaved(included, signals, verdict));
        }
        if (blacklistChecked) {
            applyBlacklist();
        }
        if (blockChecked) {
            sendBlockCommand();
        }
        onClose();
    }

    private void renderList(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        context.fill(listX, listY, listX + listWidth, listY + listHeight, 0xA0101010);
        drawBoxBorder(context, listX, listY, listWidth, listHeight);
        if (caseMessages.isEmpty()) {
            context.centeredText(this.font, Component.literal("No case messages available"), this.width / 2, listY + (listHeight / 2) - 4, opaqueColor(0xAAAAAA));
            return;
        }

        int maxOffset = Math.max(0, caseMessages.size() - maxVisibleRows);
        listScrollOffset = clamp(listScrollOffset, 0, maxOffset);
        int visibleRows = Math.min(maxVisibleRows, caseMessages.size() - listScrollOffset);
        for (int index = 0; index < visibleRows; index++) {
            int absolute = listScrollOffset + index;
            int rowY = listY + (index * LIST_ROW_HEIGHT);
            boolean hovered = inside(mouseX, mouseY, listX, rowY, listWidth, LIST_ROW_HEIGHT);
            boolean selected = absolute == selectedMessageIndex;
            int fill = selected ? 0x70707030 : (hovered ? 0x60505050 : (index % 2 == 0 ? 0x402A2A2A : 0x40333333));
            context.fill(listX + 1, rowY + 1, listX + listWidth - 1, rowY + LIST_ROW_HEIGHT - 1, fill);

            ReviewCaseMessage message = caseMessages.get(absolute);
            String line = message.getCaseRole().marker() + (message.isTriggerMessage() ? " [TRIGGER] " : " ") + message.getCleanText();
            context.text(this.font, Component.literal(fit(line, listWidth - 16)), listX + 8, rowY + 6, opaqueColor(message.getCaseRole().color()));
        }
        if (caseMessages.size() > maxVisibleRows) {
            renderScrollBar(context, listX + listWidth - 4, listY + 2, listHeight - 4, listScrollOffset, caseMessages.size(), maxVisibleRows);
        }
    }

    private void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        ReviewCaseMessage selected = selectedMessage();
        int helperY = signalCheckboxes.get(0).y - 12;
        String helperText;
        if (!hint.isEmpty()) {
            helperText = hint;
        } else if (caseMessages.isEmpty()) {
            helperText = "Add case messages, then mark which are context and which are signals.";
        } else if (selected == null) {
            helperText = "Select a message, then define whether it belongs to the case and which signals it carries.";
        } else {
            helperText = "Selected: " + selected.getCleanText();
        }
        drawLine(context, listX, helperY, fit(helperText, listWidth));

        if (signalTagsVisible()) {
            for (SignalCheckbox checkbox : signalCheckboxes) {
                renderCheckbox(context, mouseX, mouseY, checkbox.x, checkbox.y, checkbox.width, checkbox.label,
                    selected != null && selected.hasSignalTag(checkbox.tagId), selected != null && selected.isSignalMessage());
            }
            if (advancedReplacesTags) {
                return;
            }
        }

        context.fill(advancedX, advancedY, advancedX + advancedWidth, advancedY + advancedHeight(), 0x20202020);
        drawBoxBorder(context, advancedX, advancedY, advancedWidth, advancedHeight());
        if (!showAdvanced) {
            context.text(this.font, Component.literal("Advanced rule mapping is hidden."), advancedX + 6, advancedY + 6, opaqueColor(0xA0A0A0));
            return;
        }
        if (selected == null || !selected.isSignalMessage()) {
            context.text(this.font, Component.literal("Mark one message as Signal to map advanced rules."), advancedX + 6, advancedY + 6, opaqueColor(0xA0A0A0));
            return;
        }
        if (advancedRuleOptions.isEmpty()) {
            context.text(this.font, Component.literal("No pipeline rule hints were captured for this alert."), advancedX + 6, advancedY + 6, opaqueColor(0xA0A0A0));
            return;
        }

        int maxOffset = Math.max(0, advancedRuleOptions.size() - advancedVisibleRows);
        advancedScrollOffset = clamp(advancedScrollOffset, 0, maxOffset);
        int visibleRows = Math.min(advancedVisibleRows, advancedRuleOptions.size() - advancedScrollOffset);
        for (int index = 0; index < visibleRows; index++) {
            int absolute = advancedScrollOffset + index;
            int rowY = advancedY + (index * CHECKBOX_HEIGHT);
            TrainingCaseMappings.MappingOption option = advancedRuleOptions.get(absolute);
            renderCheckbox(
                context,
                mouseX,
                mouseY,
                advancedX + 2,
                rowY,
                advancedWidth - 4,
                option.label(),
                selected.hasAdvancedRuleSelection(option.id()),
                true
            );
        }
        if (advancedRuleOptions.size() > advancedVisibleRows) {
            renderScrollBar(context, advancedX + advancedWidth - 4, advancedY + 2, advancedHeight() - 4, advancedScrollOffset, advancedRuleOptions.size(), advancedVisibleRows);
        }
    }

    private int advancedHeight() {
        return advancedVisibleRows * CHECKBOX_HEIGHT;
    }

    private boolean signalTagsVisible() {
        return !showAdvanced || !advancedReplacesTags;
    }

    private void renderCheckbox(GuiGraphicsExtractor context, int mouseX, int mouseY, int x, int y, int width, String label, boolean checked, boolean enabled) {
        boolean hovered = enabled && inside(mouseX, mouseY, x, y, width, CHECKBOX_HEIGHT);
        int fill = !enabled ? 0x20222222 : (hovered ? 0x40444444 : 0x302A2A2A);
        context.fill(x, y, x + width, y + CHECKBOX_HEIGHT, fill);
        drawBoxBorder(context, x, y, width, CHECKBOX_HEIGHT);

        int boxX = x + 6;
        int boxY = y + 4;
        context.fill(boxX, boxY, boxX + 12, boxY + 12, 0xFF111111);
        context.fill(boxX, boxY, boxX + 12, boxY + 1, 0xFF9A9A9A);
        context.fill(boxX, boxY + 11, boxX + 12, boxY + 12, 0xFF9A9A9A);
        context.fill(boxX, boxY, boxX + 1, boxY + 12, 0xFF9A9A9A);
        context.fill(boxX + 11, boxY, boxX + 12, boxY + 12, 0xFF9A9A9A);
        if (checked) {
            context.text(this.font, Component.literal("x"), boxX + 3, boxY + 2, opaqueColor(0x90EE90));
        }

        int color = !enabled ? 0x888888 : (checked ? 0x90EE90 : 0xE0E0E0);
        context.text(this.font, Component.literal(fit(label, width - 23)), boxX + 16, y + 6, opaqueColor(color));
    }

    private void drawBoxBorder(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        context.fill(x, y, x + width, y + 1, 0xFF5A5A5A);
        context.fill(x, y + height - 1, x + width, y + height, 0xFF5A5A5A);
        context.fill(x, y, x + 1, y + height, 0xFF5A5A5A);
        context.fill(x + width - 1, y, x + width, y + height, 0xFF5A5A5A);
    }

    private static void renderScrollBar(GuiGraphicsExtractor context, int x, int y, int height, int offset, int total, int visible) {
        context.fill(x, y, x + 2, y + height, 0xFF3A3A3A);
        int thumbHeight = Math.max(12, (int) (height * (visible / (double) Math.max(1, total))));
        int thumbRange = Math.max(1, height - thumbHeight);
        int maxOffset = Math.max(1, total - visible);
        int thumbTop = y + (int) Math.round((offset / (double) maxOffset) * thumbRange);
        context.fill(x, thumbTop, x + 2, thumbTop + thumbHeight, 0xFFC8C8C8);
    }

    private ReviewEntry ensureReviewEntry() {
        Optional<ReviewEntry> linked = linkedReviewEntry(context);
        if (linked.isPresent()) {
            return linked.get();
        }
        if (context == null) {
            String summaryMessage = firstSignalOrTriggerText();
            return ScamScreenerRuntime.getInstance().reviewStore().createManual(
                null,
                "",
                summaryMessage,
                0,
                "",
                triggerCapturedAtMs,
                List.of(),
                List.of(),
                copyCaseMessages(caseMessages)
            );
        }
        return ScamScreenerRuntime.getInstance().reviewStore().createManual(
            context.senderUuid(),
            context.senderName(),
            context.rawMessage(),
            context.score(),
            context.decidedByStage(),
            context.capturedAtMs(),
            context.reasons(),
            context.stageResults(),
            copyCaseMessages(caseMessages)
        );
    }

    private static Optional<ReviewEntry> linkedReviewEntry(AlertContextRegistry.AlertContext context) {
        if (context == null) {
            return Optional.empty();
        }

        // An alert that was not captured itself finds the case that was saved from it earlier.
        ReviewStore reviewStore = ScamScreenerRuntime.getInstance().reviewStore();
        return reviewStore.find(context.linkedReviewEntryId())
            .or(() -> reviewStore.entries().stream()
                .filter(entry -> entry.getCapturedAtMs() == context.capturedAtMs()
                    && entry.getMessage().equals(context.rawMessage())
                    && entry.getSenderName().equals(context.senderName()))
                .findFirst());
    }

    private void applyBlacklist() {
        if (!hasPlayerTarget() || context == null) {
            return;
        }
        ScamScreenerRuntime runtime = ScamScreenerRuntime.getInstance();
        runtime.whitelist().remove(context.senderUuid(), context.senderName());
        runtime.blacklist().add(context.senderUuid(), context.senderName(), context.score(), blacklistReason(), BlacklistSource.PLAYER);
    }

    private void sendBlockCommand() {
        if (!hasPlayerTarget() || context == null || this.minecraft == null || this.minecraft.getConnection() == null) {
            return;
        }
        String senderName = context.senderName().trim();
        if (!senderName.isBlank()) {
            this.minecraft.getConnection().sendCommand("block " + senderName);
        }
    }

    private ReviewCaseMessage selectedMessage() {
        return selectedMessageIndex < 0 || selectedMessageIndex >= caseMessages.size() ? null : caseMessages.get(selectedMessageIndex);
    }

    private int includedCount() {
        int count = 0;
        for (ReviewCaseMessage message : caseMessages) {
            if (message != null && message.isIncludedInCase()) {
                count++;
            }
        }
        return count;
    }

    private int signalCount() {
        int count = 0;
        for (ReviewCaseMessage message : caseMessages) {
            if (message != null && message.isSignalMessage()) {
                count++;
            }
        }
        return count;
    }

    private String headerLine() {
        if (context == null) {
            return "Manual Case | score 0";
        }
        return safePlayer(context.displayPlayerName()) + " | score " + Math.max(0, Math.min(100, context.score()));
    }

    private String summaryLine() {
        String selected = selectedMessageIndex >= 0 && selectedMessageIndex < caseMessages.size() ? "Selected #" + selectedMessageIndex : "No selection";
        return selected + " | Included " + includedCount() + " | Signals " + signalCount() + " | Tagged " + totalTagCount();
    }

    private int totalTagCount() {
        int count = 0;
        for (ReviewCaseMessage message : caseMessages) {
            if (message != null) {
                count += message.signalCount();
            }
        }
        return count;
    }

    private boolean hasPlayerTarget() {
        return context != null && context.hasPlayerTarget();
    }

    void appendCachedMessages(List<RecentChatCache.CachedChatMessage> cachedMessages) {
        List<RecentChatCache.CachedChatMessage> additions = new ArrayList<>(cachedMessages);
        additions.removeIf(added -> caseMessages.stream().anyMatch(message -> message.getCleanText().equals(added.cleanText())
            && capturedTimes.getOrDefault(message, added.capturedAtMs()) == added.capturedAtMs()));
        if (additions.isEmpty()) {
            hint = "Nothing added, already part of the case.";
            return;
        }

        additions.sort(Comparator.comparingLong(RecentChatCache.CachedChatMessage::capturedAtMs));
        boolean needsTrigger = caseMessages.stream().noneMatch(ReviewCaseMessage::isTriggerMessage);
        if (needsTrigger) {
            triggerCapturedAtMs = additions.getLast().capturedAtMs();
        }
        for (RecentChatCache.CachedChatMessage added : additions) {
            // In front of the first later message, so the case keeps the order of the chat.
            selectedMessageIndex = 0;
            while (selectedMessageIndex < caseMessages.size()
                && capturedTimes.getOrDefault(caseMessages.get(selectedMessageIndex), 0L) <= added.capturedAtMs()) {
                selectedMessageIndex++;
            }
            boolean isTriggerMessage = needsTrigger && added == additions.getLast();
            ReviewCaseMessage message = new ReviewCaseMessage(
                selectedMessageIndex,
                added.speakerRoleId(),
                added.messageSourceTypeId(),
                added.cleanText(),
                isTriggerMessage,
                isTriggerMessage ? ReviewCaseRole.SIGNAL : ReviewCaseRole.CONTEXT,
                List.of(),
                List.of()
            );
            caseMessages.add(selectedMessageIndex, message);
            capturedTimes.put(message, added.capturedAtMs());
        }
    }

    private String defaultPickerFilter() {
        if (context == null || context.senderName() == null || context.senderName().isBlank()) {
            return "";
        }

        return context.senderName().trim();
    }

    private String firstSignalOrTriggerText() {
        for (ReviewCaseMessage message : caseMessages) {
            if (message != null && message.isSignalMessage() && !message.getCleanText().isBlank()) {
                return message.getCleanText();
            }
        }
        for (ReviewCaseMessage message : caseMessages) {
            if (message != null && message.isTriggerMessage() && !message.getCleanText().isBlank()) {
                return message.getCleanText();
            }
        }
        for (ReviewCaseMessage message : caseMessages) {
            if (message != null && !message.getCleanText().isBlank()) {
                return message.getCleanText();
            }
        }

        return "";
    }

    private String blacklistReason() {
        return context == null || context.decidedByStage().isBlank() ? "Case review action" : "Case review action (" + context.decidedByStage() + ")";
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String safePlayer(String playerName) {
        return playerName == null || playerName.isBlank() ? "unknown" : playerName.trim();
    }

    private static List<ReviewCaseMessage> copyCaseMessages(AlertContextRegistry.AlertContext context) {
        if (context == null) {
            return List.of();
        }
        Optional<ReviewEntry> linkedEntry = linkedReviewEntry(context);
        if (linkedEntry.isPresent() && linkedEntry.get().hasCaseMessages()) {
            return copyCaseMessages(linkedEntry.get().getCaseMessages());
        }
        return copyCaseMessages(context.caseMessages().isEmpty()
            ? ReviewCaseMessage.fromCapturedMessages(context.capturedMessages(), context.rawMessage(), ChatSourceType.PLAYER)
            : context.caseMessages());
    }

    private static List<ReviewCaseMessage> copyCaseMessages(List<ReviewCaseMessage> source) {
        List<ReviewCaseMessage> copies = new ArrayList<>();
        if (source != null) {
            for (ReviewCaseMessage message : source) {
                if (message != null && !message.getCleanText().isBlank()) {
                    copies.add(new ReviewCaseMessage(
                        copies.size(),
                        message.getSpeakerRole(),
                        message.getMessageSourceType(),
                        message.getCleanText(),
                        message.isTriggerMessage(),
                        message.getCaseRole(),
                        message.getSignalTagIds(),
                        message.getAdvancedRuleSelections()
                    ));
                }
            }
        }
        return List.copyOf(copies);
    }

    private static int findInitialSelection(List<ReviewCaseMessage> messages) {
        for (int index = 0; index < messages.size(); index++) {
            if (messages.get(index) != null && messages.get(index).isTriggerMessage()) {
                return index;
            }
        }
        return messages.isEmpty() ? -1 : 0;
    }

    private static final class SignalCheckbox {
        private final int x;
        private final int y;
        private final int width;
        private final String tagId;
        private final String label;

        private SignalCheckbox(int x, int y, int width, String tagId, String label) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.tagId = tagId;
            this.label = label;
        }

        private boolean hit(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x, y, width, CHECKBOX_HEIGHT);
        }
    }
}
