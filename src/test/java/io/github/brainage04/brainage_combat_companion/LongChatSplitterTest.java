package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LongChatSplitterTest {
    private static final int FUZZ_CASES = 1000;
    private static final long FUZZ_SEED = 0xBCC3L;

    @Test
    void emptyAndWhitespaceMessagesReturnNoChunks() {
        assertEquals(List.of(), LongChatSplitter.split("", false));
        assertEquals(List.of(), LongChatSplitter.split("   \t\n  ", true));
    }

    @Test
    void messagesUpToVanillaLimitPassThroughUnchanged() {
        assertEquals(List.of("hello world"), LongChatSplitter.split("hello world", false));
        final String exact = "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT);
        assertEquals(List.of(exact), LongChatSplitter.split(exact, false));
    }

    @Test
    void whitespaceIsNormalizedBeforeLengthCheckAndSplitting() {
        final String padded = "   hello   \t\n  world   ";
        assertEquals(List.of("hello world"), LongChatSplitter.split(padded, false));

        final String spacesOverLimit = "a".repeat(120) + " ".repeat(200) + "b".repeat(120);
        assertEquals(
                List.of("a".repeat(120) + " " + "b".repeat(120)),
                LongChatSplitter.split(spacesOverLimit, false));
    }

    @Test
    void slashCommandsKeepVanillaInputLimitAndAreLeftUntouched() {
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, LongChatSplitter.inputLimitFor("/"));
        assertEquals(
                LongChatSplitter.VANILLA_CHAT_LIMIT, LongChatSplitter.inputLimitFor("  /tell Bob"));
        assertEquals(
                LongChatSplitter.MAX_CHAT_INPUT_LENGTH,
                LongChatSplitter.inputLimitFor("hello /world"));
        assertEquals(LongChatSplitter.MAX_CHAT_INPUT_LENGTH, LongChatSplitter.inputLimitFor(""));

        assertEquals(List.of("/help"), LongChatSplitter.split("/help", true));
        final String longCommand = "/msg Alice " + "word ".repeat(70).trim();
        assertTrue(longCommand.length() > LongChatSplitter.VANILLA_CHAT_LIMIT);
        assertEquals(List.of(longCommand), LongChatSplitter.split("  " + longCommand + "  ", true));
    }

    @Test
    void longMessageSplitsOnWordBoundariesWithinVanillaLimit() {
        final String message = "alpha beta gamma delta ".repeat(20).trim();
        final List<String> chunks = LongChatSplitter.split(message, false);
        assertTrue(chunks.size() >= 2);
        assertTrue(chunks.size() <= LongChatSplitter.MAX_CHUNKS);
        for (final String chunk : chunks) {
            assertFalse(chunk.isEmpty());
            assertTrue(chunk.length() <= LongChatSplitter.VANILLA_CHAT_LIMIT);
            assertEquals(chunk.trim(), chunk);
        }
        assertEquals(message, String.join(" ", chunks));
    }

    @Test
    void exactLimitWordFollowedBySpaceSplitsCleanly() {
        final String firstWord = "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT);
        final List<String> chunks = LongChatSplitter.split(firstWord + " tail", false);
        assertEquals(List.of(firstWord, "tail"), chunks);
    }

    @Test
    void singleWordLongerThanVanillaLimitHardSplitsWithoutDroppingCharacters() {
        final String word = "x".repeat(600);
        final List<String> chunks = LongChatSplitter.split(word, false);
        assertEquals(3, chunks.size());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, chunks.get(0).length());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, chunks.get(1).length());
        assertEquals(600 - LongChatSplitter.VANILLA_CHAT_LIMIT * 2, chunks.get(2).length());
        assertEquals(word, String.join("", chunks));
    }

    @Test
    void shoutPrefixPropagatesOnlyWhenEnabledAndAccountsForBudget() {
        final String shoutWords = "!" + "alpha beta gamma ".repeat(25).trim();
        final List<String> enabledChunks = LongChatSplitter.split(shoutWords, true);
        assertTrue(enabledChunks.size() >= 2);
        assertTrue(enabledChunks.size() <= LongChatSplitter.MAX_CHUNKS);
        for (final String chunk : enabledChunks) {
            assertTrue(chunk.startsWith("!"));
            assertTrue(chunk.length() <= LongChatSplitter.VANILLA_CHAT_LIMIT);
            assertTrue(chunk.length() > 1);
        }

        final List<String> disabledChunks = LongChatSplitter.split(shoutWords, false);
        assertTrue(disabledChunks.size() >= 2);
        assertTrue(disabledChunks.get(0).startsWith("!"));
        for (int index = 1; index < disabledChunks.size(); index++) {
            assertFalse(disabledChunks.get(index).startsWith("!"));
        }

        final String shoutLongWord = "!" + "a".repeat(300);
        final List<String> hardChunks = LongChatSplitter.split(shoutLongWord, true);
        assertEquals(2, hardChunks.size());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, hardChunks.get(0).length());
        assertEquals("!" + "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1), hardChunks.get(0));
        assertEquals(
                "!" + "a".repeat(300 - (LongChatSplitter.VANILLA_CHAT_LIMIT - 1)),
                hardChunks.get(1));

        final String shoutSpaceLongWord =
                "! " + "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1);
        final List<String> spaceChunks = LongChatSplitter.split(shoutSpaceLongWord, true);
        assertEquals(2, spaceChunks.size());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, spaceChunks.get(0).length());
        assertEquals("!a", spaceChunks.get(1));
    }

    @Test
    void messagesOverMaxInputLengthAreCappedToFourChunks() {
        final String huge = "z".repeat(LongChatSplitter.MAX_CHAT_INPUT_LENGTH + 500);
        final List<String> chunks = LongChatSplitter.split(huge, false);
        assertEquals(LongChatSplitter.MAX_CHUNKS, chunks.size());
        assertEquals("z".repeat(LongChatSplitter.MAX_CHAT_INPUT_LENGTH), String.join("", chunks));

        final String cappedWords = "word ".repeat(300);
        final String normalized = LongChatSplitter.normalize(cappedWords);
        assertTrue(normalized.length() <= LongChatSplitter.MAX_CHAT_INPUT_LENGTH);
        assertEquals(normalized.trim(), normalized);
    }

    @Test
    void adversarialSpacingNeverExceedsFourChunksOrDropsCharacters() {
        final List<String> adversarial =
                List.of(
                        "a "
                                + "b".repeat(250)
                                + " c "
                                + "d".repeat(250)
                                + " e "
                                + "f".repeat(250)
                                + " g "
                                + "h".repeat(250),
                        ("w".repeat(144) + " ").repeat(7).trim(),
                        ("k".repeat(128) + " ").repeat(7).trim(),
                        "!" + ("w".repeat(144) + " ").repeat(7).trim(),
                        "!" + ("k".repeat(128) + " ").repeat(7).trim(),
                        "!" + "a".repeat(LongChatSplitter.MAX_CHAT_INPUT_LENGTH - 1));
        for (final String input : adversarial) {
            assertChunkInvariants(input, false);
            assertChunkInvariants(input, true);
        }

        final Random random = new Random(FUZZ_SEED);
        for (int trial = 0; trial < FUZZ_CASES; trial++) {
            final boolean shout = random.nextBoolean();
            final int targetLen =
                    LongChatSplitter.VANILLA_CHAT_LIMIT
                            + 1
                            + random.nextInt(
                                    LongChatSplitter.MAX_CHAT_INPUT_LENGTH
                                            - LongChatSplitter.VANILLA_CHAT_LIMIT);
            final StringBuilder builder = new StringBuilder(targetLen);
            if (shout) {
                builder.append('!');
            }
            while (builder.length() < targetLen) {
                final int wordLen = 1 + random.nextInt(254);
                final char letter = (char) ('a' + random.nextInt(26));
                for (int count = 0; count < wordLen && builder.length() < targetLen; count++) {
                    builder.append(letter);
                }
                if (builder.length() + 1 < targetLen) {
                    builder.append(' ');
                }
            }
            assertChunkInvariants(builder.toString(), shout);
        }
    }

    @Test
    void hardSplitDoesNotTearUtf16SurrogatePairs() {
        final String emoji = "\uD83D\uDE00";
        final String input = "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1) + emoji + "end";
        final List<String> chunks = LongChatSplitter.split(input, false);
        assertEquals(
                List.of("a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1), emoji + "end"),
                chunks);
    }

    private static void assertChunkInvariants(
            final String rawInput, final boolean preserveShoutPrefix) {
        final String normalized = LongChatSplitter.normalize(rawInput);
        final List<String> chunks = LongChatSplitter.split(rawInput, preserveShoutPrefix);
        assertTrue(chunks.size() <= LongChatSplitter.MAX_CHUNKS, "chunks=" + chunks.size());
        final boolean shout = preserveShoutPrefix && normalized.startsWith("!");
        final StringBuilder rebuilt = new StringBuilder();
        for (int index = 0; index < chunks.size(); index++) {
            final String chunk = chunks.get(index);
            assertFalse(chunk.isEmpty());
            assertTrue(
                    chunk.length() <= LongChatSplitter.VANILLA_CHAT_LIMIT,
                    "chunk too long: " + chunk.length());
            if (shout) {
                assertTrue(chunk.startsWith("!"));
                assertTrue(chunk.length() > 1);
                rebuilt.append(index == 0 ? chunk : chunk.substring(1));
            } else {
                rebuilt.append(chunk);
            }
        }
        assertEquals(
                normalized.replace(" ", ""),
                rebuilt.toString().replace(" ", ""),
                "non-space characters must be preserved for input length=" + normalized.length());
    }
}
