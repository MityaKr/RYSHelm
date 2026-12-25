package works.repka.ryshelm.server;

import com.mojang.authlib.GameProfile;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.perm.Perms;
import works.repka.ryscore.perm.Roles;
import works.repka.ryshelm.HelmPerms;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.data.PlayerCarry;
import works.repka.ryshelm.logic.Kind;
import works.repka.ryshelm.logic.Lang;
import works.repka.ryshelm.logic.Limits;
import works.repka.ryshelm.logic.Said;
import works.repka.ryshelm.logic.Term;

/**
 * Наказания (план 5.4): предупреждение, заглушить, выгнать, бан со сроком. Бан ложится и в список игры
 * {@code banned-players.json} с полем {@code expires}: его видит {@code /pardon}, он переживает удаление мода, игра сама
 * снимает просроченный. Снять наказание может тот, кто дал и ещё имеет право на этот вид, и оператор.
 */
public final class Punish {
    private Punish() {}

    /** Узел права на вид наказания. */
    public static Perms.Node node(Kind kind, long millis) {
        return switch (kind) {
            case WARN -> HelmPerms.WARN;
            case MUTE -> HelmPerms.MUTE;
            case KICK -> HelmPerms.KICK;
            case BAN -> millis == Term.FOREVER ? HelmPerms.BAN : HelmPerms.BAN_TEMP;
        };
    }

    /**
     * Выдать наказание. Заглушение и бан перенесённого игрока действуют под всеми его UUID (0.2.28), под каким бы его ни назвали:
     * запись одна, у нынешнего.
     * @param actor  модератор или null (консоль)
     * @param millis срок для заглушить и бана, {@link Term#FOREVER} навсегда
     * @return null при успехе, иначе причина отказа для персонала
     */
    public static @Nullable String give(MinecraftServer server, @Nullable ServerPlayer actor, UUID target, String targetName, Kind kind, long millis,
                                        int rule, String reason, boolean shown) {
        String why = allowed(server, actor, target, kind, millis);
        if (why != null) return why;
        HelmData data = Helm.data();
        ServerPlayer online = server.getPlayerList().getPlayer(target);
        if (kind == Kind.KICK && online == null) return Texts.t(actor, "msg.offline", targetName);
        List<UUID> ids = kind.timed() ? PlayerCarry.all(data, target) : List.of(target);
        if (!ids.get(0).equals(target)) {
            target = ids.get(0);
            if (data.players.containsKey(target)) targetName = data.name(target);
        }
        for (UUID id : ids) if (online == null) online = server.getPlayerList().getPlayer(id);
        long now = System.currentTimeMillis();
        HelmData.Punishment p = new HelmData.Punishment();
        p.id = data.id();
        p.kind = kind;
        p.target = target;
        p.targetName = targetName;
        p.by = actor == null ? null : actor.getUUID();
        p.byName = actor == null ? Helm.CONSOLE : actor.getGameProfile().getName();
        p.rule = Math.max(0, rule);
        p.reason = reason == null ? "" : Limits.clip(reason.strip(), Limits.REASON);
        p.shown = shown;
        p.created = now;
        p.expires = kind.timed() && millis != Term.FOREVER ? now + millis : 0;
        // повторное заглушение заменяет действующее: в истории остаются оба, снятым помечается старое
        if (kind.timed()) {
            HelmData.Punishment old = data.active(target, kind, now);
            if (old != null) {
                old.revoked = now;
                old.revokedBy = p.byName;
                old.replacedBy = p.id;
            }
        }
        data.punishments.add(p);
        Helm.dirty();
        Helm.log(kind.id(), actor, target, targetName, kind.timed() ? Said.of("log.text", Said.termOn(millis)) : Said.NONE, note(p));
        // игроку на его языке; вне сети на языке модератора: отложенное уведомление хранится готовой строкой
        Lang lang = Texts.lang(online != null ? online : actor);
        String told = told(lang, p);
        switch (kind) {
            case WARN -> Helm.mail(target, "warn|" + told);
            case MUTE -> mail(server, ids, "mute|" + told);
            case KICK -> online.connection.disconnect(Texts.c(online, "msg.kicked").append(shown && !p.reason.isEmpty() ? ": " + p.reason : "")
                .append(p.rule > 0 ? "\n" + Helm.rules().ref(lang, p.rule) : ""));
            case BAN -> {
                UserBanList bans = server.getPlayerList().getBans();
                for (UUID id : ids) {
                    GameProfile gp = new GameProfile(id, id.equals(target) ? targetName : oldName(server, id, targetName));
                    bans.add(new UserBanListEntry(gp, new Date(now), actor == null ? "Server" : p.byName, p.expires == 0 ? null : new Date(p.expires), shown ? banReason(lang, p) : lang.t("ryshelm.msg.ban")));
                    ServerPlayer here = server.getPlayerList().getPlayer(id);
                    if (here != null) here.connection.disconnect(banText(here, p));
                }
            }
        }
        Sync.staffChanged();
        return null;
    }

    /** Ник прежнего UUID для списка игры: после переноса данных о нём у мода нет, помнит кеш игры. */
    private static String oldName(MinecraftServer server, UUID id, String fallback) {
        GameProfileCache cache = server.getProfileCache();
        return cache == null ? fallback : cache.get(id).map(GameProfile::getName).filter(n -> !n.isEmpty()).orElse(fallback);
    }

    /** Сообщение о заглушении: нынешнему UUID всегда (вне сети подождёт входа), прежним только тем, кто сейчас в игре. */
    private static void mail(MinecraftServer server, List<UUID> ids, String text) {
        Helm.mail(ids.get(0), text);
        for (UUID id : ids.subList(1, ids.size())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) Sync.mail(p, text);
        }
    }

    /** Кто может выдать: право на вид, потолок срока, нельзя наказать себя и равного или старшего по роли. */
    public static @Nullable String allowed(MinecraftServer server, @Nullable ServerPlayer actor, UUID target, Kind kind, long millis) {
        if (actor == null) return null;
        List<UUID> ids = PlayerCarry.all(Helm.data(), target);
        if (ids.contains(actor.getUUID())) return Texts.t(actor, "msg.punish.self");
        boolean operator = Roles.atLeast(actor, Roles.OPERATOR);
        if (!node(kind, millis).test(actor)) return Texts.t(actor, "msg.no_perm", node(kind, millis).id());
        for (UUID id : ids) if (!outranks(server, actor, id)) return Texts.t(actor, "msg.punish.staff");
        String cap = Helm.settings().caps().check(Texts.lang(actor), operator, HelmPerms.BAN.test(actor), kind, millis);
        if (cap != null || operator || !kind.timed()) return cap;
        long now = System.currentTimeMillis(), end = millis == Term.FOREVER ? 0 : now + millis;
        if (softens(Helm.data(), actor.getUUID(), ids.get(0), kind, end, now)) return Texts.t(actor, "msg.punish.stricter");
        if (kind == Kind.BAN && !HelmPerms.BAN.test(actor)) {
            HelmData.Punishment ours = Helm.data().active(ids.get(0), kind, now);
            for (UUID id : ids) {
                UserBanListEntry game = foreign(server, id, ours);
                if (game != null && softer(end, game.getExpires() == null ? 0 : game.getExpires().getTime())) return Texts.t(actor, "msg.punish.stricter");
            }
        }
        return null;
    }

    /** Роль выше, чем у цели; оператор выше всех. */
    static boolean outranks(MinecraftServer server, ServerPlayer actor, UUID target) {
        return Roles.atLeast(actor, Roles.OPERATOR) || Roles.rank(Roles.of(server, target)) < Roles.rank(Roles.of(actor));
    }

    /** Новое наказание до {@code end} (0 навсегда) заменило бы чужое действующее более коротким: снять его выдающий не может. */
    static boolean softens(HelmData data, UUID actor, UUID target, Kind kind, long end, long now) {
        HelmData.Punishment old = data.active(target, kind, now);
        if (old == null) return false;
        if (!actor.equals(old.by) && softer(end, old.expires)) return true;
        for (HelmData.Punishment p : replaced(data, old)) if (!actor.equals(p.by) && running(p, now) && softer(end, p.expires)) return true;
        return false;
    }

    /** Действующее {@code p} дано поверх чужого, срок которого ещё не вышел: продлив чужое, выдавший его не снимает. */
    static boolean overOthers(HelmData data, UUID actor, HelmData.Punishment p, long now) {
        for (HelmData.Punishment x : replaced(data, p)) if (!actor.equals(x.by) && running(x, now)) return true;
        return false;
    }

    private static boolean running(HelmData.Punishment p, long now) {
        return p.expires == 0 || p.expires > now;
    }

    /** Наказания, которые {@code p} заменило по цепочке: {@link #give} снимает прежнее в тот же миг, когда даёт новое. */
    private static java.util.List<HelmData.Punishment> replaced(HelmData data, HelmData.Punishment p) {
        java.util.List<HelmData.Punishment> out = new java.util.ArrayList<>();
        HelmData.Punishment cur = p;
        for (int i = data.punishments.size() - 1; i >= 0; i--) {
            HelmData.Punishment x = data.punishments.get(i);
            if (x == cur || x.kind != p.kind || x.revoked == 0 || !p.target.equals(x.target)) continue;
            // у записей до 0.2.24 номера нет, их связывает только время; при переносе игрока (0.2.25) время другое, номер есть
            if (x.replacedBy == 0 ? x.revoked != cur.created : x.replacedBy != cur.id) continue;
            out.add(x);
            cur = x;
        }
        return out;
    }

    /** Срок {@code end} кончается раньше, чем {@code old}; 0 навсегда. */
    static boolean softer(long end, long old) {
        return end != 0 && (old == 0 || end < old);
    }

    /** Бан в списке игры, который дан не нашим наказанием {@code ours}: командой игры или другим модом. Null, если такого нет. */
    private static @Nullable UserBanListEntry foreign(MinecraftServer server, UUID target, @Nullable HelmData.Punishment ours) {
        UserBanList bans = server.getPlayerList().getBans();
        GameProfile gp = new GameProfile(target, Helm.data().name(target));
        UserBanListEntry e = bans.isBanned(gp) ? bans.get(gp) : null;
        if (e == null || ours == null) return e;
        long end = e.getExpires() == null ? 0 : e.getExpires().getTime();
        // в файле списка срок хранится до секунды
        return (end == 0) == (ours.expires == 0) && Math.abs(end - ours.expires) < 1000 ? null : e;
    }

    /** «п. 3 · мат в общем чате» для журнала. */
    static Said note(HelmData.Punishment p) {
        return Said.join(" · ", java.util.List.of(p.rule > 0 ? Said.of("msg.rule_short", p.rule) : Said.NONE, Said.lit(p.reason)));
    }

    /** Что видит игрок: срок, пункт правил, причина (если «Игрок видит причину»). */
    static String told(Lang lang, HelmData.Punishment p) {
        StringBuilder b = new StringBuilder();
        if (p.kind.timed()) b.append(until(lang, p));
        if (p.shown) {
            if (p.rule > 0) {
                if (!b.isEmpty()) b.append(" · ");
                b.append(Helm.rules().ref(lang, p.rule));
            }
            if (!p.reason.isEmpty()) {
                if (!b.isEmpty()) b.append(" · ");
                b.append(p.reason);
            }
        }
        return b.toString();
    }

    /** «навсегда» или «до 23.11 14:05». */
    static String until(Lang lang, HelmData.Punishment p) {
        return p.expires == 0 ? lang.t("ryshelm.term.forever") : lang.t("ryshelm.msg.until", Sync.dateTime(p.expires));
    }

    static String banReason(Lang lang, HelmData.Punishment p) {
        String r = told(lang, p);
        return r.isEmpty() ? lang.t("ryshelm.msg.ban") : r;
    }

    /** Экран отключения забаненного: ключ с запасным текстом, его поймёт и клиент без мода. */
    static Component banText(ServerPlayer target, HelmData.Punishment p) {
        Lang lang = Texts.lang(target);
        var c = Texts.c(target, "msg.banned", until(lang, p));
        if (p.shown && !p.reason.isEmpty()) c.append("\n").append(Texts.c(target, "msg.banned.reason", p.reason));
        if (p.shown && p.rule > 0) c.append("\n" + Helm.rules().ref(lang, p.rule));
        return c;
    }

    /** Право на вид ещё есть: снятый с роли модератор своих прежних наказаний не снимает, как и командами. Оператор снимает всё. */
    static boolean mayLift(ServerPlayer actor, Kind kind) {
        return Roles.atLeast(actor, Roles.OPERATOR) || node(kind, 1).test(actor);
    }

    /** Снять наказание по номеру: тот, кто дал (и ещё имеет право на этот вид), или оператор. */
    public static @Nullable String revoke(MinecraftServer server, @Nullable ServerPlayer actor, long id) {
        HelmData.Punishment p = Helm.data().punishment(id);
        if (p == null) return Texts.t(actor, "msg.punish.no_such");
        if (!p.active(System.currentTimeMillis())) return Texts.t(actor, "msg.punish.inactive");
        if (actor != null && !mayLift(actor, p.kind)) return Texts.t(actor, "msg.no_perm", node(p.kind, 1).id());
        if (actor != null && !Roles.atLeast(actor, Roles.OPERATOR) && !actor.getUUID().equals(p.by)) return Texts.t(actor, "msg.punish.revoke_who");
        if (actor != null && !Roles.atLeast(actor, Roles.OPERATOR) && overOthers(Helm.data(), actor.getUUID(), p, System.currentTimeMillis())) return Texts.t(actor, "msg.punish.extended");
        List<UUID> ids = PlayerCarry.all(Helm.data(), p.target);
        if (p.kind == Kind.BAN && actor != null && !HelmPerms.BAN.test(actor))
            for (UUID x : ids) if (foreign(server, x, p) != null) return Texts.t(actor, "msg.punish.revoke_who");
        p.revoked = System.currentTimeMillis();
        p.revokedBy = actor == null ? Helm.CONSOLE : actor.getGameProfile().getName();
        p.replacedBy = HelmData.LIFTED;
        Helm.dirty();
        if (p.kind == Kind.BAN) pardon(server, p.target);
        if (p.kind == Kind.MUTE) mail(server, ids, "unmute|");
        Helm.log(p.kind == Kind.BAN ? "unban" : "unmute", actor, p.target, p.targetName, "", "#" + p.id);
        Sync.staffChanged();
        return null;
    }

    /** Убрать из списка игры и прежние UUID перенесённого игрока: его бан остался и под ними. */
    private static void pardon(MinecraftServer server, UUID target) {
        UserBanList bans = server.getPlayerList().getBans();
        for (UUID id : PlayerCarry.all(Helm.data(), target)) bans.remove(new GameProfile(id, ""));
    }

    /** Снять действующее наказание вида у игрока. */
    public static @Nullable String lift(MinecraftServer server, @Nullable ServerPlayer actor, UUID target, Kind kind) {
        HelmData.Punishment p = PlayerCarry.active(Helm.data(), target, kind, System.currentTimeMillis());
        if (p == null) {
            // бан, данный командой игры или другим модом, снимается и так: список игры главный
            if (kind == Kind.BAN) {
                GameProfile gp = new GameProfile(target, Helm.data().name(target));
                UserBanList bans = server.getPlayerList().getBans();
                if (PlayerCarry.all(Helm.data(), target).stream().anyMatch(id -> bans.isBanned(new GameProfile(id, "")))) {
                    if (actor != null && !HelmPerms.BAN.test(actor)) return Texts.t(actor, "msg.punish.no_unban");
                    pardon(server, target);
                    Helm.log("unban", actor, target, gp.getName(), Said.NONE, Said.of("log.game_ban"));
                    return null;
                }
            }
            return Texts.t(actor, "msg.punish.none_active");
        }
        return revoke(server, actor, p.id);
    }

    /** Действующее заглушение игрока или null; у перенесённого одно на все его UUID. */
    public static @Nullable HelmData.Punishment muted(UUID id) {
        return PlayerCarry.active(Helm.data(), id, Kind.MUTE, System.currentTimeMillis());
    }
}
