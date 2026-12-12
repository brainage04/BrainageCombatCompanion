package io.github.brainage04.brainage_combat_companion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;

public final class LongChatSplitter {
    public static final int VANILLA_CHAT_LIMIT = SharedConstants.MAX_CHAT_LENGTH;
    public static final int MAX_CHAT_INPUT_LENGTH = 1024;
    private static final String SHOUT_PREFIX = "!";

    private LongChatSplitter() {}

    public static @NotNull String normalize(final @NotNull String message) {
        final String collapsed = StringUtils.normalizeSpace(message.trim());
        return truncateSafely(collapsed, MAX_CHAT_INPUT_LENGTH).trim();
    }

    public static @NotNull List<String> split(final @NotNull String message) {
        final String normalized = normalize(message);
        if (normalized.isEmpty()) {
            return List.of();
        }
        if (normalized.startsWith("/") || normalized.length() <= VANILLA_CHAT_LIMIT) {
            return List.of(normalized);
        }
        final boolean shout = normalized.startsWith(SHOUT_PREFIX);
        final String prefix = shout ? SHOUT_PREFIX : "";
        final String body = shout ? normalized.substring(SHOUT_PREFIX.length()) : normalized;
        final int budget = VANILLA_CHAT_LIMIT - prefix.length();
        final List<String> chunks = new ArrayList<>();
        final int length = body.length();
        int start = 0;
        while (start < length) {
            if (length - start <= budget) {
                chunks.add(prefix + body.substring(start));
                break;
            }
            final int splitLimit = start + budget;
            final int space = body.lastIndexOf(' ', splitLimit);
            final int end;
            final int nextStart;
            if (space > start) {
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
