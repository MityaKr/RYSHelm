package works.repka.ryshelm.logic;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Уведомление над окном «Сервер» стоит под вкладками и не заходит на правую колонку. */
class NoticeRoomTest {
    @Test
    void belowTheTabsInTheLeftColumn() {
        for (String tab : new String[] {"players", "rules", "reports", "journal", "roles", "settings"}) {
            int[] a = NoticeRoom.of(20, 18, 364, tab);
            assertTrue(a[0] >= 20 && a[0] + a[2] <= 20 + NoticeRoom.column(tab), tab);
            // шапка 28 и ряд отбора под ней
            assertTrue(a[1] > 18 + 28 + 29 && a[1] + a[3] <= 18 + 364, tab);
            // приглашение шириной 160 и высотой 46 влезает
            assertTrue(a[2] >= 160 && a[3] >= 46, tab);
        }
    }

    @Test
    void punishDialogStaysFree() {
        // окно наказания высотой до 188 стоит посередине
        assertTrue(NoticeRoom.of(0, 0, 364, "players")[1] >= (364 + 188) / 2);
    }
}
