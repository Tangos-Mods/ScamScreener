package eu.tango.scamscreener.pipeline.rule;

import eu.tango.scamscreener.ScamScreenerMod;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Small safety wrapper around regex compilation and evaluation.
 *
 * <p>This prevents malformed or overly complex user-configured regex patterns
 * from crashing the client at startup or via {@link StackOverflowError} during matching.
 */
final class SafeRegex {
    private static final int MAX_INPUT_LENGTH = 512;

    private SafeRegex() {
    }

    /** Returns {@code null} for blank and broken patterns, which disables the rule. */
    static Pattern compile(String rawPattern) {
        if (rawPattern == null || rawPattern.isBlank()) {
            return null;
        }

        try {
            return Pattern.compile(rawPattern, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        } catch (PatternSyntaxException exception) {
            ScamScreenerMod.LOGGER.warn("Ignoring a broken pattern from rules.json: {}", exception.getMessage());
            return null;
        }
    }

    static String firstMatch(Pattern pattern, String message) {
        return evaluate(pattern, message, matcher -> matcher.find() ? matcher.group() : null, null);
    }

    static boolean matches(Pattern pattern, String message) {
        return evaluate(pattern, message, Matcher::matches, false);
    }

    static <T> T evaluate(Pattern pattern, String message, RegexOperation<T> operation, T fallback) {
        if (pattern == null || message == null || message.isBlank() || message.length() > MAX_INPUT_LENGTH) {
            return fallback;
        }

        try {
            return operation.apply(pattern.matcher(message));
        } catch (StackOverflowError ignored) {
            return fallback;
        }
    }

    @FunctionalInterface
    interface RegexOperation<T> {
        T apply(Matcher matcher);
    }
}
