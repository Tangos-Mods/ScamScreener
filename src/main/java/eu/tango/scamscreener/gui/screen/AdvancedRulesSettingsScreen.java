package eu.tango.scamscreener.gui.screen;

import eu.tango.scamscreener.ScamScreenerRuntime;
import eu.tango.scamscreener.config.data.RulesConfig;
import eu.tango.scamscreener.gui.base.BaseScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Advanced low-level rule tuning screen.
 *
 * <p>This keeps the raw weight and threshold controls behind an explicit
 * confirmation screen because careless changes can destabilize the pipeline.
 */
public final class AdvancedRulesSettingsScreen extends BaseScreen {
    private static final int MAX_SCORE = 60;
    private static final int SCORE_STEP = 5;
    private static final int MAX_MIN_LENGTH = 32;
    private static final int MAX_THRESHOLD = 8;
    private static final int MAX_STORE_HISTORY = 256;
    private static final long MIN_WINDOW_MS = 30_000L;
    private static final long MAX_WINDOW_MS = 600_000L;
    private static final long WINDOW_STEP_MS = 30_000L;
    private static final int BUTTON_ROW_STEP = DEFAULT_BUTTON_HEIGHT + 2;
    private static final RulesConfig DEFAULTS = new RulesConfig();

    private final Screen navigationParent;
    private final Section section;

    public AdvancedRulesSettingsScreen(Screen parent) {
        this(parent, Section.RULE_STAGE);
    }

    private AdvancedRulesSettingsScreen(Screen parent, Section section) {
        super(Component.literal("ScamScreener Rules (Advanced)"), parent);
        navigationParent = parent;
        this.section = section == null ? Section.RULE_STAGE : section;
    }

    @Override
    protected void init() {
        int contentWidth = rulesContentWidth();
        int x = centeredX(contentWidth);
        int y = CONTENT_TOP + 30;

        List<SettingAction> actions = buildActions();
        // The rule stage has too many settings for two columns on small screens.
        int columns = actions.size() > 12 ? 3 : 2;
        int columnWidth = splitWidth(contentWidth, columns, DEFAULT_SPLIT_GAP);
        for (int index = 0; index < actions.size(); index++) {
            SettingAction action = actions.get(index);
            int buttonX = columnX(x, columnWidth, DEFAULT_SPLIT_GAP, index % columns);
            int buttonY = y + ((index / columns) * BUTTON_ROW_STEP);
            addSettingButton(buttonX, buttonY, columnWidth, action);
        }

        int footerWidth = splitWidth(contentWidth, 4, DEFAULT_SPLIT_GAP);
        addFooterButton(
            columnX(x, footerWidth, DEFAULT_SPLIT_GAP, 0),
            footerWidth,
            Component.literal("< " + section.previous().label()),
            button -> openSection(section.previous())
        );
        addFooterButton(
            columnX(x, footerWidth, DEFAULT_SPLIT_GAP, 1),
            footerWidth,
            Component.literal(section.next().label() + " >"),
            button -> openSection(section.next())
        );
        addFooterButton(
            columnX(x, footerWidth, DEFAULT_SPLIT_GAP, 2),
            footerWidth,
            Component.literal("Runtime"),
            button -> {
                if (this.minecraft != null) {
                    this.minecraft.gui.setScreen(new RuntimeSettingsScreen(this));
                }
            }
        );
        addFooterButton(
            columnX(x, footerWidth, DEFAULT_SPLIT_GAP, 3),
            footerWidth,
            Component.literal("Back"),
            button -> onClose()
        );
    }

    @Override
    protected void renderContent(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        RulesConfig rules = rules();
        int left = centeredX(rulesContentWidth());
        int y = CONTENT_TOP - 18;

        drawSectionTitle(context, left, y, section.label());
        y += 12;
        drawLine(context, left, y, "Advanced tuning changes low-level scores, windows and thresholds.");
        y += 12;
        drawLine(context, left, y, "Bad values can weaken detection or break the pipeline.");
        y += 12;
        drawLine(context, left, y, "Similarity Phrases: " + rules.similarityStage().phrases().size());
    }

    private List<SettingAction> buildActions() {
        List<SettingAction> actions = new ArrayList<>();
        switch (section) {
            case MUTE -> buildMuteActions(actions);
            case RULE_STAGE -> buildRuleStageActions(actions);
            case SIMILARITY -> buildSimilarityActions(actions);
            case BEHAVIOR -> buildBehaviorActions(actions);
            case TREND -> buildTrendActions(actions);
            case FUNNEL -> buildFunnelActions(actions);
        }

        return List.copyOf(actions);
    }

    private void buildMuteActions(List<SettingAction> actions) {
        RulesConfig.MuteStageSettings muteStage = rules().muteStage();
        RulesConfig.MuteStageSettings defaults = DEFAULTS.muteStage();
        addAction(actions, "Harmless Max Len: " + muteStage.getHarmlessMessageMaxLength(),
            () -> muteStage.setHarmlessMessageMaxLength(nextCounter(muteStage.getHarmlessMessageMaxLength(), 0, MAX_MIN_LENGTH)));
        addAction(actions, "Duplicate Window: " + formatWindow(muteStage.getDuplicateWindowMs()),
            () -> muteStage.setDuplicateWindowMs(nextMuteWindowMs(muteStage.getDuplicateWindowMs(), defaults.getDuplicateWindowMs())));
        addAction(actions, "Duplicate Cache: " + muteStage.getDuplicateCacheSize(),
            () -> muteStage.setDuplicateCacheSize(nextCounter(muteStage.getDuplicateCacheSize(), 0, MAX_STORE_HISTORY)));
        addAction(actions, "Duplicate Max Len: " + muteStage.getDuplicateMaxMessageLength(),
            () -> muteStage.setDuplicateMaxMessageLength(nextCounter(muteStage.getDuplicateMaxMessageLength(), 0, 256)));
    }

    private void buildRuleStageActions(List<SettingAction> actions) {
        RulesConfig.RuleStageSettings ruleStage = rules().ruleStage();
        RulesConfig.RuleStageSettings defaults = DEFAULTS.ruleStage();
        addAction(actions, "Link Score: " + ruleStage.getSuspiciousLinkScore(),
            () -> ruleStage.setSuspiciousLinkScore(nextScore(ruleStage.getSuspiciousLinkScore(), defaults.getSuspiciousLinkScore())));
        addAction(actions, "External Score: " + ruleStage.getExternalPlatformScore(),
            () -> ruleStage.setExternalPlatformScore(nextScore(ruleStage.getExternalPlatformScore(), defaults.getExternalPlatformScore())));
        addAction(actions, "Payment Score: " + ruleStage.getUpfrontPaymentScore(),
            () -> ruleStage.setUpfrontPaymentScore(nextScore(ruleStage.getUpfrontPaymentScore(), defaults.getUpfrontPaymentScore())));
        addAction(actions, "Account Score: " + ruleStage.getAccountDataScore(),
            () -> ruleStage.setAccountDataScore(nextScore(ruleStage.getAccountDataScore(), defaults.getAccountDataScore())));
        addAction(actions, "Too Good Score: " + ruleStage.getTooGoodScore(),
            () -> ruleStage.setTooGoodScore(nextScore(ruleStage.getTooGoodScore(), defaults.getTooGoodScore())));
        addAction(actions, "Coercion Score: " + ruleStage.getCoercionThreatScore(),
            () -> ruleStage.setCoercionThreatScore(nextScore(ruleStage.getCoercionThreatScore(), defaults.getCoercionThreatScore())));
        addAction(actions, "Middleman Score: " + ruleStage.getMiddlemanClaimScore(),
            () -> ruleStage.setMiddlemanClaimScore(nextScore(ruleStage.getMiddlemanClaimScore(), defaults.getMiddlemanClaimScore())));
        addAction(actions, "Proof Bait Score: " + ruleStage.getProofBaitScore(),
            () -> ruleStage.setProofBaitScore(nextScore(ruleStage.getProofBaitScore(), defaults.getProofBaitScore())));
        addAction(actions, "Urgency Score: " + ruleStage.getUrgencyScore(),
            () -> ruleStage.setUrgencyScore(nextScore(ruleStage.getUrgencyScore(), defaults.getUrgencyScore())));
        addAction(actions, "Trust Score: " + ruleStage.getTrustScore(),
            () -> ruleStage.setTrustScore(nextScore(ruleStage.getTrustScore(), defaults.getTrustScore())));
        addAction(actions, "Handle Score: " + ruleStage.getDiscordHandleScore(),
            () -> ruleStage.setDiscordHandleScore(nextScore(ruleStage.getDiscordHandleScore(), defaults.getDiscordHandleScore())));
        addAction(actions, "Link+Redirect: " + ruleStage.getLinkRedirectComboScore(),
            () -> ruleStage.setLinkRedirectComboScore(nextScore(ruleStage.getLinkRedirectComboScore(), defaults.getLinkRedirectComboScore())));
        addAction(actions, "Trust+Payment: " + ruleStage.getTrustPaymentComboScore(),
            () -> ruleStage.setTrustPaymentComboScore(nextScore(ruleStage.getTrustPaymentComboScore(), defaults.getTrustPaymentComboScore())));
        addAction(actions, "Urgency+Account: " + ruleStage.getUrgencyAccountComboScore(),
            () -> ruleStage.setUrgencyAccountComboScore(nextScore(ruleStage.getUrgencyAccountComboScore(), defaults.getUrgencyAccountComboScore())));
        addAction(actions, "MM+Proof: " + ruleStage.getMiddlemanProofComboScore(),
            () -> ruleStage.setMiddlemanProofComboScore(nextScore(ruleStage.getMiddlemanProofComboScore(), defaults.getMiddlemanProofComboScore())));
        addAction(actions, "Urgency Hits: " + ruleStage.getUrgencyThreshold(),
            () -> ruleStage.setUrgencyThreshold(nextCounter(ruleStage.getUrgencyThreshold(), 1, MAX_THRESHOLD)));
        addAction(actions, "Trust Hits: " + ruleStage.getTrustThreshold(),
            () -> ruleStage.setTrustThreshold(nextCounter(ruleStage.getTrustThreshold(), 1, MAX_THRESHOLD)));
    }

    private void buildSimilarityActions(List<SettingAction> actions) {
        RulesConfig.SimilarityStageSettings similarityStage = rules().similarityStage();
        addAction(actions, "Min Compare Len: " + similarityStage.getMinCompareLength(),
            () -> similarityStage.setMinCompareLength(nextCounter(similarityStage.getMinCompareLength(), 1, MAX_MIN_LENGTH)));
    }

    private void buildBehaviorActions(List<SettingAction> actions) {
        RulesConfig.BehaviorStageSettings behaviorStage = rules().behaviorStage();
        RulesConfig.BehaviorStageSettings defaults = DEFAULTS.behaviorStage();
        addAction(actions, "Min Repeat Len: " + behaviorStage.getMinRepeatMessageLength(),
            () -> behaviorStage.setMinRepeatMessageLength(nextCounter(behaviorStage.getMinRepeatMessageLength(), 1, MAX_MIN_LENGTH)));
        addAction(actions, "Min Burst Len: " + behaviorStage.getMinBurstMessageLength(),
            () -> behaviorStage.setMinBurstMessageLength(nextCounter(behaviorStage.getMinBurstMessageLength(), 1, MAX_MIN_LENGTH)));
        addAction(actions, "Repeat Hits: " + behaviorStage.getRepeatedMessageThreshold(),
            () -> behaviorStage.setRepeatedMessageThreshold(nextCounter(behaviorStage.getRepeatedMessageThreshold(), 1, MAX_THRESHOLD)));
        addAction(actions, "Repeat Score: " + behaviorStage.getRepeatedMessageScore(),
            () -> behaviorStage.setRepeatedMessageScore(nextScore(behaviorStage.getRepeatedMessageScore(), defaults.getRepeatedMessageScore())));
        addAction(actions, "Burst Hits: " + behaviorStage.getBurstContactThreshold(),
            () -> behaviorStage.setBurstContactThreshold(nextCounter(behaviorStage.getBurstContactThreshold(), 1, MAX_THRESHOLD)));
        addAction(actions, "Burst Score: " + behaviorStage.getBurstContactScore(),
            () -> behaviorStage.setBurstContactScore(nextScore(behaviorStage.getBurstContactScore(), defaults.getBurstContactScore())));
        addAction(actions, "Combo Min: " + behaviorStage.getComboBonusMinimum(),
            () -> behaviorStage.setComboBonusMinimum(nextCounter(behaviorStage.getComboBonusMinimum(), 0, MAX_THRESHOLD)));
        addAction(actions, "Combo Divisor: " + behaviorStage.getComboBonusDivisor(),
            () -> behaviorStage.setComboBonusDivisor(nextCounter(behaviorStage.getComboBonusDivisor(), 1, MAX_THRESHOLD)));
        addAction(actions, "Window: " + formatWindow(behaviorStage.getWindowMs()),
            () -> behaviorStage.setWindowMs(nextWindowMs(behaviorStage.getWindowMs(), defaults.getWindowMs())));
        addAction(actions, "History: " + behaviorStage.getMaxHistory(),
            () -> behaviorStage.setMaxHistory(nextCounter(behaviorStage.getMaxHistory(), 1, MAX_STORE_HISTORY)));
    }

    private void buildTrendActions(List<SettingAction> actions) {
        RulesConfig.TrendStageSettings trendStage = rules().trendStage();
        RulesConfig.TrendStageSettings defaults = DEFAULTS.trendStage();
        addAction(actions, "Min Trend Len: " + trendStage.getMinTrendMessageLength(),
            () -> trendStage.setMinTrendMessageLength(nextCounter(trendStage.getMinTrendMessageLength(), 1, MAX_MIN_LENGTH)));
        addAction(actions, "Repeat Score: " + trendStage.getSingleSenderRepeatScore(),
            () -> trendStage.setSingleSenderRepeatScore(nextScore(trendStage.getSingleSenderRepeatScore(), defaults.getSingleSenderRepeatScore())));
        addAction(actions, "Wave Score: " + trendStage.getMultiSenderWaveScore(),
            () -> trendStage.setMultiSenderWaveScore(nextScore(trendStage.getMultiSenderWaveScore(), defaults.getMultiSenderWaveScore())));
        addAction(actions, "Wave Hits: " + trendStage.getMultiSenderWaveThreshold(),
            () -> trendStage.setMultiSenderWaveThreshold(nextCounter(trendStage.getMultiSenderWaveThreshold(), 1, MAX_THRESHOLD)));
        addAction(actions, "Window: " + formatWindow(trendStage.getWindowMs()),
            () -> trendStage.setWindowMs(nextWindowMs(trendStage.getWindowMs(), defaults.getWindowMs())));
        addAction(actions, "History: " + trendStage.getMaxHistory(),
            () -> trendStage.setMaxHistory(nextCounter(trendStage.getMaxHistory(), 1, MAX_STORE_HISTORY)));
    }

    private void buildFunnelActions(List<SettingAction> actions) {
        RulesConfig.FunnelStageSettings funnelStage = rules().funnelStage();
        RulesConfig.FunnelStageSettings defaults = DEFAULTS.funnelStage();
        addAction(actions, "Contact->Ext: " + funnelStage.getExternalAfterContactScore(),
            () -> funnelStage.setExternalAfterContactScore(nextScore(funnelStage.getExternalAfterContactScore(), defaults.getExternalAfterContactScore())));
        addAction(actions, "Ext->Payment: " + funnelStage.getPaymentAfterExternalScore(),
            () -> funnelStage.setPaymentAfterExternalScore(nextScore(funnelStage.getPaymentAfterExternalScore(), defaults.getPaymentAfterExternalScore())));
        addAction(actions, "Trust->Payment: " + funnelStage.getPaymentAfterTrustScore(),
            () -> funnelStage.setPaymentAfterTrustScore(nextScore(funnelStage.getPaymentAfterTrustScore(), defaults.getPaymentAfterTrustScore())));
        addAction(actions, "Ext->Account: " + funnelStage.getAccountAfterExternalScore(),
            () -> funnelStage.setAccountAfterExternalScore(nextScore(funnelStage.getAccountAfterExternalScore(), defaults.getAccountAfterExternalScore())));
        addAction(actions, "Trust->Account: " + funnelStage.getAccountAfterTrustScore(),
            () -> funnelStage.setAccountAfterTrustScore(nextScore(funnelStage.getAccountAfterTrustScore(), defaults.getAccountAfterTrustScore())));
        addAction(actions, "Full Chain: " + funnelStage.getFullChainBonusScore(),
            () -> funnelStage.setFullChainBonusScore(nextScore(funnelStage.getFullChainBonusScore(), defaults.getFullChainBonusScore())));
        addAction(actions, "Bridge Min: " + funnelStage.getTrustBridgeBonusMinimum(),
            () -> funnelStage.setTrustBridgeBonusMinimum(nextCounter(funnelStage.getTrustBridgeBonusMinimum(), 1, MAX_THRESHOLD)));
        addAction(actions, "Bridge Div: " + funnelStage.getTrustBridgeBonusDivisor(),
            () -> funnelStage.setTrustBridgeBonusDivisor(nextCounter(funnelStage.getTrustBridgeBonusDivisor(), 1, MAX_THRESHOLD)));
        addAction(actions, "Window: " + formatWindow(funnelStage.getWindowMs()),
            () -> funnelStage.setWindowMs(nextWindowMs(funnelStage.getWindowMs(), defaults.getWindowMs())));
        addAction(actions, "History: " + funnelStage.getMaxHistory(),
            () -> funnelStage.setMaxHistory(nextCounter(funnelStage.getMaxHistory(), 1, MAX_STORE_HISTORY)));
    }

    private void addAction(List<SettingAction> actions, String label, Runnable onPress) {
        actions.add(new SettingAction(label, onPress));
    }

    private void openSection(Section nextSection) {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(new AdvancedRulesSettingsScreen(navigationParent, nextSection));
        }
    }

    private Button addSettingButton(int x, int y, int width, SettingAction action) {
        return addRenderableWidget(
            Button.builder(Component.literal(action.label()), button -> applyRulesChange(action.onPress()))
                .bounds(x, y, width, DEFAULT_BUTTON_HEIGHT)
                .build()
        );
    }

    private void applyRulesChange(Runnable changeAction) {
        changeAction.run();
        ScamScreenerRuntime.getInstance().saveRules();
        openSection(section);
    }

    private RulesConfig rules() {
        return ScamScreenerRuntime.getInstance().rules();
    }

    private int rulesContentWidth() {
        return Math.min(560, Math.max(320, this.width - 40));
    }

    private static int nextScore(int currentValue, int defaultValue) {
        return (int) nextStep(currentValue, defaultValue, SCORE_STEP, 0L, MAX_SCORE);
    }

    private static long nextWindowMs(long currentValue, long defaultValue) {
        return nextStep(currentValue, defaultValue, WINDOW_STEP_MS, MIN_WINDOW_MS, MAX_WINDOW_MS);
    }

    private static long nextMuteWindowMs(long currentValue, long defaultValue) {
        return nextStep(currentValue, defaultValue, WINDOW_STEP_MS, 0L, MAX_WINDOW_MS);
    }

    // Many defaults lie between two steps. They get a stop of their own, there is no other way back to them.
    private static long nextStep(long currentValue, long defaultValue, long step, long minValue, long maxValue) {
        long nextValue = (Math.max(0L, currentValue) / step + 1L) * step;
        if (currentValue < defaultValue && defaultValue < nextValue) {
            return defaultValue;
        }

        return nextValue > maxValue ? minValue : nextValue;
    }

    private static int nextCounter(int currentValue, int minValue, int maxValue) {
        int safeMinValue = Math.max(0, minValue);
        int safeMaxValue = Math.max(safeMinValue, maxValue);
        int nextValue = Math.max(safeMinValue, currentValue) + 1;
        if (nextValue > safeMaxValue) {
            return safeMinValue;
        }

        return nextValue;
    }

    private static String formatWindow(long windowMs) {
        return (Math.max(0L, windowMs) / 1000L) + "s";
    }

    private record SettingAction(String label, Runnable onPress) {
    }

    private enum Section {
        MUTE("Mute", "Early bypass rules for harmless chatter and duplicate noise."),
        RULE_STAGE("Rule Stage", "Deterministic rule scores and phrase thresholds."),
        SIMILARITY("Similarity", "Fuzzy phrase matching thresholds and phrase inventory."),
        BEHAVIOR("Behavior", "Sender-local repeat, burst and history-window heuristics."),
        TREND("Trend", "Cross-sender repeat waves and their history window."),
        FUNNEL("Funnel", "Sequence rules, bridge bonuses and sender-local funnel memory.");

        private static final Section[] VALUES = values();

        private final String label;
        private final String summary;

        Section(String label, String summary) {
            this.label = label;
            this.summary = summary;
        }

        public String label() {
            return label;
        }

        public String summary() {
            return summary;
        }

        public Section next() {
            return VALUES[(ordinal() + 1) % VALUES.length];
        }

        public Section previous() {
            int previousIndex = ordinal() - 1;
            if (previousIndex < 0) {
                previousIndex = VALUES.length - 1;
            }

            return VALUES[previousIndex];
        }
    }
}
