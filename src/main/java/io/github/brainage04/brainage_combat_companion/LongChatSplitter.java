package io.github.brainage04.brainage_combat_companion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.util.StringUtil;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;

public final class LongChatSplitter {
    public static final int VANILLA_CHAT_LIMIT = SharedConstants.MAX_CHAT_LENGTH;
    public static final int MAX_CHUNKS = 4;
    // Reserve 1 char for a shout prefix and 1 char for UTF-16 surrogate backoff per chunk boundary.
    public static final int MAX_CHAT_INPUT_LENGTH = MAX_CHUNKS * (VANILLA_CHAT_LIMIT - 2);
    private static final String SHOUT_PREFIX = "!";

    private LongChatSplitter() {}

    public static boolean isCommand(final @NotNull String message) {
        return normalize(message).startsWith("/");
    }

    public static int inputLimitFor(final @NotNull String text) {
        return isCommand(text) ? VANILLA_CHAT_LIMIT : MAX_CHAT_INPUT_LENGTH;
    }

    public static int prospectiveLimit(
            final @NotNull String currentValue,
            final int cursorPos,
            final int highlightPos,
            final @NotNull String incoming) {
        final int length = currentValue.length();
        final int start = Math.clamp(Math.min(cursorPos, highlightPos), 0, length);
        final int end = Math.clamp(Math.max(cursorPos, highlightPos), 0, length);
        final String filtered = StringUtil.filterText(incoming);
        final String prospective =
                currentValue.substring(0, start) + filtered + currentValue.substring(end);
        return inputLimitFor(prospective);
    }

    public static @NotNull String normalize(final @NotNull String message) {
        final String collapsed = StringUtils.normalizeSpace(message.trim());
        return truncateSafely(collapsed, MAX_CHAT_INPUT_LENGTH).trim();
    }

    public static @NotNull List<String> split(
            final @NotNull String message, final boolean preserveShoutPrefix) {
        final String normalized = normalize(message);
        if (normalized.isEmpty()) {
            return List.of();
        }
        if (normalized.startsWith("/") || normalized.length() <= VANILLA_CHAT_LIMIT) {
            return List.of(normalized);
        }
        final boolean shout = preserveShoutPrefix && normalized.startsWith(SHOUT_PREFIX);
        final String prefix = shout ? SHOUT_PREFIX : "";
        final String body = shout ? normalized.substring(SHOUT_PREFIX.length()) : normalized;
        final int budget = VANILLA_CHAT_LIMIT - prefix.length();
        final List<String> chunks = new ArrayList<>(MAX_CHUNKS);
        final int length = body.length();
        int start = 0;
        while (start < length) {
            if (length - start <= budget) {
                chunks.add(prefix + body.substring(start));
                break;
            }
            final int splitLimit = start + budget;
            final int space = body.lastIndexOf(' ', splitLimit);
            final int remainingChunks = MAX_CHUNKS - 1 - chunks.size();
            final int remainingCapacity =
                    remainingChunks <= 0 ? 0 : (remainingChunks - 1) * (budget - 1) + budget;
            final int end;
            final int nextStart;
            if (space > start && fitsRemainingBudget(body, length, space + 1, remainingCapacity)) {
                end = space;
                nextStart = space + 1;
            } else {
                int hardEnd = splitLimit;
                if (hardEnd - 1 > start
                        && Character.isHighSurrogate(body.charAt(hardEnd - 1))
                        && Character.isLowSurrogate(body.charAt(hardEnd))) {
                    hardEnd--;
                }
                end = hardEnd;
                nextStart = hardEnd;
            }
            final String slice = body.substring(start, end);
            if (!slice.isEmpty()) {
                chunks.add(prefix + slice);
            }
            start = nextStart;
            while (start < length && body.charAt(start) == ' ') {
                start++;
            }
        }
        return List.copyOf(chunks);
    }

    private static boolean fitsRemainingBudget(
            final @NotNull String body,
            final int length,
            final int fromIndex,
            final int remainingCapacity) {
        int next = fromIndex;
        while (next < length && body.charAt(next) == ' ') {
            next++;
        }
        return length - next <= remainingCapacity;
    }

    private static @NotNull String truncateSafely(final @NotNull String text, final int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        int end = maxLength;
        if (end > 1
                && Character.isHighSurrogate(text.charAt(end - 1))
                && Character.isLowSurrogate(text.charAt(end))) {
            end--;
        }
        return text.substring(0, end);
    }
}
