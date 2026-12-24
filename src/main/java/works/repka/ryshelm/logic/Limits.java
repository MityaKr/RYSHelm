package works.repka.ryshelm.logic;

import java.util.Map;

/**
 * Пределы длины строк, которые приходят с клиента. Поля окна держат их сами, но изменённый клиент может прислать что угодно:
 * строка в сотни тысяч знаков легла бы в данные и журнал, и окно персонала перестало бы открываться.
 */
public final class Limits {
    /** Причина наказания, из окна и из команды. */
    public static final int REASON = 300;
    /** Поля пакетов со своим пределом; не меньше предела поля в окне. */
    private static final Map<String, Integer> FIELDS = Map.of("reason", REASON, "text", 600, "welcome", 200, "serverName", 24, "ladder", 120, "name", 64);
    /** Остальные поля: ники, номера измерений и прав, фильтры. */
    static final int OTHER = 256;

    private Limits() {}

    public static int of(String field) {
        return FIELDS.getOrDefault(field, OTHER);
    }

    /** Строка не длиннее {@code max}; знак из двух половин (эмодзи) пополам не режется. */
    public static String clip(String s, int max) {
        if (s.length() <= max) return s;
        return s.substring(0, Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max);
    }
}
