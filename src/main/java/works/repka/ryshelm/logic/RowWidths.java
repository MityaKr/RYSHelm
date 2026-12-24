package works.repka.ryshelm.logic;

/**
 * Ширина кнопок одного ряда: поровну, пока подписи помещаются; длинной подписи столько, сколько она просит, остальным поровну
 * то, что осталось. Без Minecraft, ширину подписей меряет экран.
 */
public final class RowWidths {
    private RowWidths() {}

    /**
     * @param total ширина ряда
     * @param gap   промежуток между кнопками
     * @param need  сколько просит каждая кнопка
     * @return ширины, в сумме с промежутками ровно {@code total}
     */
    public static int[] split(int total, int gap, float... need) {
        int n = need.length, left = total - gap * (n - 1), open = n;
        int[] out = new int[n];
        float sum = 0;
        for (float f : need) sum += (float) Math.ceil(f);
        if (sum > left) {
            // не помещаются все: поровну, как раньше, обрезку берёт на себя кнопка
            for (int i = 0; i < n; i++) out[i] = share(left, n, i);
            return out;
        }
        boolean again = true;
        while (again) {
            again = false;
            for (int i = 0; i < n; i++) {
                int want = (int) Math.ceil(need[i]);
                if (out[i] != 0 || want <= left / open) continue;
                out[i] = want;
                left -= want;
                open--;
                again = true;
            }
        }
        for (int i = 0, k = 0; i < n; i++) if (out[i] == 0) out[i] = share(left, open, k++);
        return out;
    }

    /** Доля {@code i} из {@code n} без потерянных единиц: лишние достаются первым. */
    private static int share(int total, int n, int i) {
        return total / n + (i < total % n ? 1 : 0);
    }
}
