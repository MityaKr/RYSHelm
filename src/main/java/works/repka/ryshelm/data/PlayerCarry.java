package works.repka.ryshelm.data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import works.repka.ryshelm.logic.Kind;

/**
 * Перенос всего, что {@link HelmData} знает об игроке, на его новый UUID (0.2.25, {@code /rys player move}). Своё у нового
 * не теряется: истории складываются, из двух сведений остаётся более строгое. Без игры.
 */
public final class PlayerCarry {
    private PlayerCarry() {}

    /** Что записано за игроком. {@code given} это выданное им самим: наказания, заметки, взятые жалобы. */
    public record Trace(boolean moderator, int punishments, int notes, int reports, int given, int kits, boolean rules, boolean known) {
        public boolean empty() {
            return !moderator && punishments == 0 && notes == 0 && reports == 0 && given == 0 && !known;
        }
    }

    public static Trace trace(HelmData d, UUID id) {
        int given = 0, notes = 0, reports = 0;
        for (HelmData.Punishment p : d.punishments) if (id.equals(p.by)) given++;
        for (HelmData.Note n : d.notes) {
            if (id.equals(n.target)) notes++;
            if (id.equals(n.by)) given++;
        }
        for (HelmData.Report r : d.reports) {
            if (id.equals(r.target) || id.equals(r.from)) reports++;
            if (id.equals(r.takenBy)) given++;
        }
        HelmData.PlayerInfo info = d.players.get(id);
        return new Trace(d.moderators.containsKey(id), d.history(id).size(), notes, reports, given, info == null || info.kits == null ? 0 : info.kits.size(),
            info != null && info.rules != null && !info.rules.isEmpty(), info != null || d.mail.containsKey(id) || d.spectating.containsKey(id));
    }

    /**
     * Переносит.
     * @param name ник нового; пустой, если неизвестен: тогда остаются прежние подписи
     * @param by   кто переносит: подпись у более мягкого из двух действующих наказаний, которое сменило строгое
     */
    public static void move(HelmData d, UUID from, UUID to, String name, String by, long now) {
        String mod = d.moderators.remove(from);
        if (mod != null) d.moderators.putIfAbsent(to, name.isEmpty() ? mod : name);
        for (HelmData.Punishment p : d.punishments) {
            if (from.equals(p.target)) {
                p.target = to;
                p.targetName = named(name, p.targetName);
            }
            if (from.equals(p.by)) p.by = to;
        }
        d.reindex();
        for (Kind kind : Kind.values()) if (kind.timed()) keepStrictest(d, to, kind, by, now);
        for (HelmData.Note n : d.notes) {
            if (from.equals(n.target)) n.target = to;
            if (from.equals(n.by)) n.by = to;
        }
        for (HelmData.Report r : d.reports) {
            if (from.equals(r.target)) {
                r.target = to;
                r.targetName = named(name, r.targetName);
            }
            if (from.equals(r.from)) {
                r.from = to;
                r.fromName = named(name, r.fromName);
            }
            if (from.equals(r.takenBy)) r.takenBy = to;
        }
        info(d, from, to, name);
        HelmData.Spot back = d.spectating.remove(from);
        if (back != null) d.spectating.putIfAbsent(to, back);
        for (HelmData.Spot s : d.spectating.values()) if (from.equals(s.target)) s.target = to;
        List<String> mail = d.mail.remove(from);
        if (mail != null) d.mail.computeIfAbsent(to, k -> new ArrayList<>()).addAll(mail);
        link(d, from, to);
    }

    /** Запомнить прежний UUID: бан под ним остаётся, и снятие должно найти оба. */
    public static void link(HelmData d, UUID from, UUID to) {
        // кто уже переехал к старому, теперь тоже у нового; вернулся на прежний UUID: сам себе он не прежний
        d.moved.replaceAll((k, v) -> v.equals(from) ? to : v);
        d.moved.remove(to);
        d.moved.put(from, to);
    }

    private static String named(String name, String old) {
        return name.isEmpty() ? old : name;
    }

    /** Действующим остаётся одно наказание вида, как и при выдаче нового поверх старого: самое долгое. */
    private static void keepStrictest(HelmData d, UUID id, Kind kind, String by, long now) {
        HelmData.Punishment top = null;
        for (HelmData.Punishment p : d.history(id)) {
            if (p.kind == kind && p.active(now) && (top == null || top.expires != 0 && (p.expires == 0 || p.expires >= top.expires))) top = p;
        }
        for (HelmData.Punishment p : d.history(id)) {
            if (p == top || p.kind != kind || !p.active(now)) continue;
            p.revoked = now;
            p.revokedBy = by;
            p.replacedBy = top.id;
        }
    }

    private static void info(HelmData d, UUID from, UUID to, String name) {
        HelmData.PlayerInfo a = d.players.remove(from);
        if (a == null) return;
        HelmData.PlayerInfo b = d.player(to, name.isEmpty() && !d.players.containsKey(to) ? a.name : name);
        if (b.firstSeen == 0 || a.firstSeen != 0 && a.firstSeen < b.firstSeen) b.firstSeen = a.firstSeen;
        if (b.lastPos == null || a.lastPos != null && a.lastSeen > b.lastSeen) b.lastPos = a.lastPos;
        b.lastSeen = Math.max(a.lastSeen, b.lastSeen);
        b.playedBefore = Math.max(Math.max(a.played, a.playedBefore), b.playedBefore);
        b.played = Math.max(a.played, b.played);
        // правила принимают по порядку версий: позже принятые и есть новые
        if (a.rules != null && !a.rules.isEmpty() && (b.rules == null || b.rules.isEmpty() || a.rulesAt > b.rulesAt)) {
            b.rules = a.rules;
            b.rulesAt = a.rulesAt;
        }
        if (b.moveTo == null && a.moveTo != null) {
            b.moveTo = a.moveTo;
            b.moveBy = a.moveBy;
        }
        if (b.kits == null) b.kits = new java.util.LinkedHashMap<>();
        if (a.kits != null) for (var e : a.kits.entrySet()) b.kits.merge(e.getKey(), e.getValue(), Math::max);
        b.lastReport = Math.max(a.lastReport, b.lastReport);
    }

    /** Нынешний UUID игрока: у перенесённого новый, у остальных он сам. */
    public static UUID current(HelmData d, UUID id) {
        return d.moved == null ? id : d.moved.getOrDefault(id, id);
    }

    /** Все UUID одного человека (0.2.28): нынешний первым, за ним прежние. Бан, заглушение и их снятие касаются всех. */
    public static List<UUID> all(HelmData d, UUID id) {
        UUID now = current(d, id);
        List<UUID> out = before(d, now);
        out.add(0, now);
        return out;
    }

    /**
     * Действующее наказание человека, под каким бы его UUID ни спросили: после переноса запись лежит у нового. Своя запись
     * у прежнего UUID (её мог оставить переезд с FTB) главнее.
     */
    public static @Nullable HelmData.Punishment active(HelmData d, UUID id, Kind kind, long now) {
        HelmData.Punishment own = d.active(id, kind, now);
        return own != null ? own : d.active(current(d, id), kind, now);
    }

    /** Прежние UUID этого игрока: бан и его снятие касаются и их. */
    public static List<UUID> before(HelmData d, @Nullable UUID id) {
        List<UUID> out = new ArrayList<>();
        if (id != null && d.moved != null) d.moved.forEach((from, to) -> {
            if (to.equals(id)) out.add(from);
        });
        return out;
    }
}
