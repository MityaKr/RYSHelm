package works.repka.ryshelm.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RowWidthsTest {
    @Test
    void equalWhileLabelsFit() {
        assertArrayEquals(new int[] {42, 42, 42, 42}, RowWidths.split(177, 3, 22, 29, 19, 25));
    }

    /** Карточка игрока, 178 единиц: «Предупредить» 49,4, «Снять мут», «Выгнать», «Снять бан». */
    @Test
    void longLabelTakesWhatItNeeds() {
        float[] need = {49.4f, 37.7f, 30.4f, 35.9f};
        int[] w = RowWidths.split(178, 3, need);
        assertArrayEquals(new int[] {50, 40, 40, 39}, w);
        for (int i = 0; i < w.length; i++) assertTrue(w[i] >= need[i]);
    }

    /** Когда длинная забрала своё, соседней поровну уже мало: она тоже берёт своё. */
    @Test
    void shrinkingShareIsRechecked() {
        assertArrayEquals(new int[] {24, 26, 50}, RowWidths.split(100, 0, 10, 26, 50));
    }

    @Test
    void sumIsAlwaysTheRow() {
        for (int total = 60; total < 260; total++) {
            assertEquals(total, IntStream.of(RowWidths.split(total, 3, 49.4f, 37.7f, 30.4f, 35.9f)).sum() + 9);
            assertEquals(total, IntStream.of(RowWidths.split(total, 3, 47, 58, 54)).sum() + 6);
        }
    }

    /** Места мало для всех: поровну, как было. */
    @Test
    void tooNarrowFallsBackToEqual() {
        assertArrayEquals(new int[] {31, 30, 30}, RowWidths.split(97, 3, 40, 50, 30));
    }
}
