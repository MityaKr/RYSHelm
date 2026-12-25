package works.repka.ryshelm.logic;

/** Место уведомлений в окне «Сервер»: полоса внизу левой колонки вкладки, под вкладками и мимо карточки справа. */
public final class NoticeRoom {
    /** Высота полосы: карточка с кнопками 46 и поля. */
    static final int H = 62;
    private static final int PAD = 8;

    private NoticeRoom() {}

    /** Сколько ширины окна занимает левая колонка вкладки. Справа карточка игрока, форма, отбор журнала, другие узлы. */
    public static int column(String tab) {
        return switch (tab) {
            case "reports" -> 186;
            case "journal" -> 434;
            case "roles" -> 340;
            default -> 404;
        };
    }

    /** {@code {x, y, w, h}} в единицах окна высотой {@code ph}. */
    public static int[] of(int px, int py, int ph, String tab) {
        return new int[] {px + PAD, py + ph - H - PAD, column(tab) - PAD * 2, H};
    }
}
