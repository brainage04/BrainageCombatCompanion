package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LongChatSplitterTest {
    @Test
    void emptyAndWhitespaceMessagesReturnNoChunks() {
        assertEquals(List.of(), LongChatSplitter.split(""));
        assertEquals(List.of(), LongChatSplitter.split("   \t\n  "));
    }

    @Test
    void messagesUpToVanillaLimitPassThroughUnchanged() {
        assertEquals(List.of("hello world"), LongChatSplitter.split("hello world"));
        final String exact = "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT);
        assertEquals(List.of(exact), LongChatSplitter.split(exact));
    }

    @Test
    void whitespaceIsNormalizedBeforeLengthCheckAndSplitting() {
        final String padded = "   hello   \t\n  world   ";
        assertEquals(List.of("hello world"), LongChatSplitter.split(padded));

        final String spacesOverLimit = "a".repeat(120) + " ".repeat(200) + "b".repeat(120);
        assertEquals(
                List.of("a".repeat(120) + " " + "b".repeat(120)),
                LongChatSplitter.split(spacesOverLimit));
    }

    @Test
    void slashCommandsAreLeftUntouched() {
        assertEquals(List.of("/help"), LongChatSplitter.split("/help"));
        final String longCommand = "/msg Alice " + "word ".repeat(70).trim();
        assertTrue(longCommand.length() > LongChatSplitter.VANILLA_CHAT_LIMIT);
        assertEquals(List.of(longCommand), LongChatSplitter.split("  " + longCommand + "  "));
    }

    @Test
    void longMessageSplitsOnWordBoundariesWithinVanillaLimit() {
        final String message = "alpha beta gamma delta ".repeat(20).trim();
        final List<String> chunks = LongChatSplitter.split(message);
        assertTrue(chunks.size() >= 2);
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
        final List<String> chunks = LongChatSplitter.split(firstWord + " tail");
        assertEquals(List.of(firstWord, "tail"), chunks);
    }

    @Test
    void singleWordLongerThanVanillaLimitHardSplitsWithoutDroppingCharacters() {
        final String word = "x".repeat(600);
        final List<String> chunks = LongChatSplitter.split(word);
        assertEquals(3, chunks.size());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, chunks.get(0).length());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, chunks.get(1).length());
        assertEquals(600 - LongChatSplitter.VANILLA_CHAT_LIMIT * 2, chunks.get(2).length());
        assertEquals(word, String.join("", chunks));
    }

    @Test
    void shoutPrefixPropagatesToContinuationChunksAndAccountsForBudget() {
        final String shoutWords = "!" + "alpha beta gamma ".repeat(25).trim();
        final List<String> wordChunks = LongChatSplitter.split(shoutWords);
        assertTrue(wordChunks.size() >= 2);
        for (final String chunk : wordChunks) {
            assertTrue(chunk.startsWith("!"));
            assertTrue(chunk.length() <= LongChatSplitter.VANILLA_CHAT_LIMIT);
            assertTrue(chunk.length() > 1);
        }

        final String shoutLongWord = "!" + "a".repeat(300);
        final List<String> hardChunks = LongChatSplitter.split(shoutLongWord);
        assertEquals(2, hardChunks.size());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, hardChunks.get(0).length());
        assertEquals("!" + "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1), hardChunks.get(0));
        assertEquals(
                "!" + "a".repeat(300 - (LongChatSplitter.VANILLA_CHAT_LIMIT - 1)),
                hardChunks.get(1));

        final String shoutSpaceLongWord =
                "! " + "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1);
        final List<String> spaceChunks = LongChatSplitter.split(shoutSpaceLongWord);
        assertEquals(2, spaceChunks.size());
        assertEquals(LongChatSplitter.VANILLA_CHAT_LIMIT, spaceChunks.get(0).length());
        assertEquals("!a", spaceChunks.get(1));
    }

    @Test
    void messagesOverMaxInputLengthAreCapped() {
        final String huge = "z".repeat(LongChatSplitter.MAX_CHAT_INPUT_LENGTH + 500);
        final List<String> chunks = LongChatSplitter.split(huge);
        assertEquals(
                LongChatSplitter.MAX_CHAT_INPUT_LENGTH / LongChatSplitter.VANILLA_CHAT_LIMIT,
                chunks.size());
        assertEquals("z".repeat(LongChatSplitter.MAX_CHAT_INPUT_LENGTH), String.join("", chunks));

        final String cappedWords = "word ".repeat(300);
        final String normalized = LongChatSplitter.normalize(cappedWords);
        assertTrue(normalized.length() <= LongChatSplitter.MAX_CHAT_INPUT_LENGTH);
        assertEquals(normalized.trim(), normalized);
    }

    @Test
    void hardSplitDoesNotTearUtf16SurrogatePairs() {
        final String emoji = "\uD83D\uDE00";
        final String input = "a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1) + emoji + "end";
        final List<String> chunks = LongChatSplitter.split(input);
        assertEquals(
                List.of("a".repeat(LongChatSplitter.VANILLA_CHAT_LIMIT - 1), emoji + "end"),
                chunks);
    }
}
