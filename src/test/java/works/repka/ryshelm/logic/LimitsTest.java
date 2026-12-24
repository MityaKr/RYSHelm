package works.repka.ryshelm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class LimitsTest {
    @Test
    void longStringsAreCut() {
        String ok = "x".repeat(300);
        assertSame(ok, Limits.clip(ok, Limits.REASON), "ровно предел не трогается");
        assertEquals(300, Limits.clip("x".repeat(500_000), Limits.REASON).length());
        assertEquals("", Limits.clip("", 5));
    }

    @Test
    void pairIsNotSplit() {
        String smile = "\uD83D\uDE00";
        assertEquals("ab", Limits.clip("ab" + smile, 3), "половина знака не остаётся");
        assertEquals("ab" + smile, Limits.clip("ab" + smile + "c", 4));
    }

    @Test
    void everyFieldHasLimit() {
        assertEquals(Limits.REASON, Limits.of("reason"));
        assertEquals(600, Limits.of("text"));
        assertEquals(Limits.OTHER, Limits.of("who"));
        assertEquals(Limits.OTHER, Limits.of("unknown"));
    }
}
