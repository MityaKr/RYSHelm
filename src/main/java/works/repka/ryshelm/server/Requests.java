package works.repka.ryshelm.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.perm.Perms;
import works.repka.ryscore.perm.Roles;
import works.repka.ryshelm.HelmPerms;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.logic.Kind;
import works.repka.ryshelm.logic.Limits;
import works.repka.ryshelm.logic.Said;
import works.repka.ryshelm.logic.Term;

/** Действия из окна и колеса. Каждое проверяет право здесь: клиент только просит. */
public final class Requests {
    /** 20 действий подряд, дальше 8 в секунду (разбор логики 19.11, п. 4). */
    private static final works.repka.ryshelm.logic.Throttle THROTTLE = new works.repka.ryshelm.logic.Throttle(20, 8);
    /** Подписка окна не чаще раза в тик: лишняя ждёт следующего тика, последняя побеждает. */
    private static final java.util.Map<java.util.UUID, Integer> VIEW_TICK = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, CompoundTag> VIEW_NEXT = new java.util.HashMap<>();

    /** Что можно до принятия правил, остальное ждёт, как и команды ({@link Chat#rulesFree}): иначе набор брался бы колесом. */
    private static final Set<String> RULES_FREE = Set.of("view", "close", "rules_accept", "rules_quit", "kickme", "spectate_return");

    private Requests() {}

    static void clear() {
        THROTTLE.clear();
        VIEW_TICK.clear();
        VIEW_NEXT.clear();
    }

    static void logout(ServerPlayer p) {
        THROTTLE.forget(p.getUUID());
        VIEW_TICK.remove(p.getUUID());
        VIEW_NEXT.remove(p.getUUID());
    }

    /** Каждый тик: отложенные подписки окна. */
    static void tick(MinecraftServer server) {
        if (VIEW_NEXT.isEmpty()) return;
        var it = VIEW_NEXT.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            it.remove();
            if (p == null) continue;
            VIEW_TICK.put(p.getUUID(), server.getTickCount());
            Sync.watch(p, e.getValue());
        }
    }

    public static void handle(ServerPlayer p, String action, CompoundTag a) {
        if (!Helm.running()) return;
        clip(a);
        MinecraftServer server = p.server;
        if (action.equals("view")) {
            Integer last = VIEW_TICK.get(p.getUUID());
            if (last != null && last == server.getTickCount()) {
                VIEW_NEXT.put(p.getUUID(), a.copy());
                return;
            }
            VIEW_TICK.put(p.getUUID(), server.getTickCount());
        } else if (!action.equals("close") && !THROTTLE.allow(p.getUUID(), System.currentTimeMillis())) {
            // окно ждёт ответа на правку: отказ лучше молчания, иначе оно откатит её только через 6 с
            if (a.getInt("rid") > 0) Sync.ack(p, a.getInt("rid"), Texts.t(p, "msg.too_fast"));
            return;
        }
        int rid = a.getInt("rid");
        if (!RULES_FREE.contains(action) && Gate.pending(p.getUUID())) {
            Gate.remind(p);
            if (rid > 0) Sync.ack(p, rid, Texts.t(p, "ui.rules.notice"));
            return;
        }
        String failed = null;
        try {
            String err = switch (action) {
                case "view" -> {
                    VIEW_NEXT.remove(p.getUUID());
                    Sync.watch(p, a);
                    yield null;
                }
                case "close" -> {
                    Sync.unwatch(p);
                    yield null;
                }
                case "punish" -> punish(p, a);
                case "revoke" -> Punish.revoke(server, p, a.getLong("id"));
                case "note" -> note(p, a);
                case "tp" -> need(p, HelmPerms.TP, () -> online(p, a, t -> Staff.tp(p, t)));
                case "tphere" -> need(p, HelmPerms.TP, () -> online(p, a, t -> Staff.tphere(p, t)));
                case "tplast" -> need(p, HelmPerms.TP, () -> Staff.tpLast(p, a.getUUID("target")));
                case "tp_spot" -> need(p, HelmPerms.TP, () -> tpSpot(p, a));
                case "spectate" -> need(p, HelmPerms.SPECTATE, () -> online(p, a, t -> Staff.spectate(p, t)));
                case "spectate_return" -> Staff.unspectate(p);
                case "freeze" -> need(p, HelmPerms.FREEZE, () -> online(p, a, t -> {
                    String no = Staff.cannotFreeze(p, t);
                    return no != null ? no : ok(p, Staff.freeze(p, t));
                }));
                case "invsee" -> need(p, HelmPerms.INVSEE, () -> online(p, a, t -> Staff.invsee(p, t)));
                case "ender" -> {
                    if (!a.hasUUID("target") || a.getUUID("target").equals(p.getUUID())) yield need(p, HelmPerms.ENDER, () -> {
                        Staff.enderChest(p, p);
                        return null;
                    });
                    yield need(p, HelmPerms.ENDER_OTHER, () -> online(p, a, t -> {
                        Staff.enderChest(p, t);
                        return null;
                    }));
                }
                case "trash" -> need(p, HelmPerms.TRASH, () -> {
                    Staff.trash(p);
                    return null;
                });
                case "kickme" -> need(p, HelmPerms.KICKME, () -> {
                    p.connection.disconnect(Texts.c(p, "msg.left_server"));
                    return null;
                });
                case "move" -> need(p, HelmPerms.MOVE, () -> Staff.move(p, a.getUUID("target"), Helm.data().name(a.getUUID("target"))));
                case "cheat" -> need(p, HelmPerms.CHEAT, () -> cheat(p, a));
                case "moderator" -> need(p, HelmPerms.ADMIN, () -> moderator(p, a.getUUID("target"), a.getString("name"), a.getBoolean("on")));
                case "perm" -> need(p, HelmPerms.ADMIN, () -> perm(p, a));
                case "caps" -> need(p, HelmPerms.ADMIN, () -> caps(p, a));
                case "settings" -> need(p, HelmPerms.ADMIN, () -> settings(p, a));
                case "report" -> need(p, HelmPerms.REPORT, () -> Reports.create(p, a.getUUID("target"), a.getInt("rule"), a.getString("text")));
                case "report_take" -> need(p, HelmPerms.REPORTS, () -> Reports.take(p, a.getLong("id")));
                case "report_close" -> need(p, HelmPerms.REPORTS, () -> Reports.close(p, a.getLong("id"), a.getString("outcome")));
                case "kit" -> need(p, HelmPerms.KIT, () -> {
                    Kits.Kit k = Kits.get(a.getString("name"));
                    return k == null ? Texts.t(p, "msg.kit.no_such") : Kits.give(p, k, false, null);
                });
                case "kit_starter" -> need(p, HelmPerms.KIT_MANAGE, () -> {
                    String name = a.getString("name");
                    if (!name.isEmpty() && Kits.get(name) == null) return Texts.t(p, "msg.kit.no_such");
                    Helm.settings().starterKit = name;
                    Helm.saveSettings();
                    Helm.log("settings", p, null, "", name.isEmpty() ? Said.of("log.starter_kit.off") : Said.of("log.starter_kit", name), Said.NONE);
                    Sync.staffChanged();
                    return null;
                });
                case "whitelist" -> need(p, HelmPerms.ADMIN, () -> {
                    String bad = null;
                    if (a.contains("on")) Whitelist.set(p, a.getBoolean("on"));
                    if (a.contains("add")) bad = Whitelist.add(p, a.getString("add"));
                    if (a.contains("remove")) bad = Whitelist.remove(p, a.getString("remove"));
                    Sync.staffChanged();
                    return bad;
                });
                case "rules_accept" -> Gate.accept(p);
                case "rules_quit" -> {
                    p.connection.disconnect(Texts.c(p, "msg.rules_declined"));
                    yield null;
                }
                case "staffchat" -> need(p, HelmPerms.STAFF_CHAT, () -> {
                    Chat.toggleStaffChat(p);
                    return null;
                });
                default -> null;
            };
            if (err != null) Sync.notice(p, "error", "row", "WARN", err, "", true);
            failed = err;
        } catch (RuntimeException e) {
            works.repka.ryshelm.RYSHelm.LOG.error("[ryshelm] action {} from {} failed", action, p.getGameProfile().getName(), e);
            failed = Texts.t(p, "msg.failed", e.getMessage());
            Sync.notice(p, "error", "row", "WARN", failed, "", true);
        }
        if (rid > 0) {
            // сначала свежие данные вкладки, потом ответ: окно снимает ожидание уже на новом значении, без мигания старым
            Sync.refresh(p);
            Sync.ack(p, rid, failed);
        }
    }

    /** Строки пакета не длиннее пределов {@link Limits}: дальше они ложатся в данные, настройки и журнал. */
    private static void clip(CompoundTag a) {
        for (String key : List.copyOf(a.getAllKeys())) {
            if (!(a.get(key) instanceof StringTag s)) continue;
            String text = s.getAsString();
            if (text.length() > Limits.of(key)) a.putString(key, Limits.clip(text, Limits.of(key)));
        }
    }

    interface Body {
        @Nullable String run();
    }

    interface OnTarget {
        @Nullable String run(ServerPlayer target);
    }

    static @Nullable String need(ServerPlayer p, Perms.Node node, Body body) {
        if (!node.test(p)) return Texts.t(p, "msg.no_perm", node.id());
        return body.run();
    }

    static @Nullable String online(ServerPlayer p, CompoundTag a, OnTarget body) {
        if (!a.hasUUID("target")) return Texts.t(p, "msg.no_target");
        ServerPlayer t = p.server.getPlayerList().getPlayer(a.getUUID("target"));
        if (t == null) return Texts.t(p, "msg.offline", Helm.data().name(a.getUUID("target")));
        return body.run(t);
    }

    static @Nullable String ok(ServerPlayer p, String text) {
        Sync.notice(p, "done", "row", "INFO", text, "", false);
        return null;
    }

    /** «Телепорт туда» из жалобы: место, где стоял нарушитель. */
    static @Nullable String tpSpot(ServerPlayer p, CompoundTag a) {
        net.minecraft.server.level.ServerLevel level = Staff.level(p.server, a.getString("dim"));
        if (level == null) return Texts.t(p, "msg.no_dim", a.getString("dim"));
        var r = works.repka.ryscore.travel.TravelApi.get().teleport(p, works.repka.ryscore.travel.TravelApi.Trip
            .to(works.repka.ryscore.travel.TravelApi.Spot.of(level, a.getDouble("x"), a.getDouble("y"), a.getDouble("z")))
            .reason(works.repka.ryscore.travel.TravelApi.Reason.STAFF).skipCooldown().skipWarmup().skipClaims().build());
        if (r.status() == works.repka.ryscore.travel.TravelApi.Status.DENIED) return r.message().getString();
        Helm.log("tp", p, null, "", "", "@" + a.getString("dim") + " " + HelmData.Spot.of(a.getString("dim"), a.getDouble("x"), a.getDouble("y"), a.getDouble("z")).coords());
        return null;
    }

    static @Nullable String punish(ServerPlayer p, CompoundTag a) {
        Kind kind = Kind.parse(a.getString("kind"));
        if (kind == null || !a.hasUUID("target")) return Texts.t(p, "msg.bad_punish");
        UUID target = a.getUUID("target");
        long millis = kind.timed() ? a.getLong("term") : 0;
        if (kind.timed() && millis <= 0) return Texts.t(p, "caps.need_term");
        String err = Punish.give(p.server, p, target, Helm.data().name(target), kind, millis, a.getInt("rule"), a.getString("reason"), a.getBoolean("shown"));
        if (err == null) {
            ok(p, Texts.t(p, "msg.punished." + kind.id(), Helm.data().name(target), Texts.lang(p).termOn(millis)));
        }
        return err;
    }

    static @Nullable String note(ServerPlayer p, CompoundTag a) {
        if (!HelmPerms.NOTE.test(p)) return Texts.t(p, "msg.no_perm", HelmPerms.NOTE.id());
        String text = a.getString("text").strip();
        if (text.isEmpty() || !a.hasUUID("target")) return Texts.t(p, "msg.note_empty");
        if (text.length() > 500) text = text.substring(0, 500);
        HelmData.Note n = new HelmData.Note();
        n.id = Helm.data().id();
        n.target = a.getUUID("target");
        n.by = p.getUUID();
        n.byName = p.getGameProfile().getName();
        n.text = text;
        n.time = System.currentTimeMillis();
        Helm.data().notes.add(n);
        Helm.dirty();
        Helm.log("note", p, n.target, Helm.data().name(n.target), "", text.length() > 60 ? text.substring(0, 60) + "…" : text);
        Sync.staffChanged();
        return null;
    }

    static @Nullable String cheat(ServerPlayer p, CompoundTag a) {
        ServerPlayer t = a.hasUUID("target") ? p.server.getPlayerList().getPlayer(a.getUUID("target")) : p;
        if (t == null) return Texts.t(p, "ui.op.not_online");
        String done = switch (a.getString("what")) {
            case "heal" -> Staff.heal(p, t);
            case "feed" -> Staff.feed(p, t);
            case "extinguish" -> Staff.extinguish(p, t);
            case "fly" -> Staff.fly(p, t);
            case "god" -> Staff.god(p, t);
            case "speed" -> Staff.speed(p, t, a.contains("value") ? a.getFloat("value") : 1f);
            default -> null;
        };
        if (done == null) return Texts.t(p, "msg.bad_action");
        if (t != p) ok(p, done);
        return null;
    }

    /** Назначить или снять модератора (окно «Роли», команда). */
    public static @Nullable String moderator(@Nullable ServerPlayer actor, UUID target, String name, boolean on) {
        MinecraftServer server = Helm.server();
        if (server == null) return Texts.t(actor, "msg.not_ready");
        HelmData data = Helm.data();
        String n = name == null || name.isBlank() ? data.name(target) : name;
        if (on) {
            if (Roles.opLevel(server, target, null) >= Roles.OP_LEVEL) return Texts.t(actor, "msg.mod.already_op", n);
            if (data.moderators.putIfAbsent(target, n) != null) return Texts.t(actor, "msg.mod.already", n);
            data.player(target, n);
        } else if (data.moderators.remove(target) == null) {
            return Texts.t(actor, "msg.mod.not", n);
        }
        Helm.dirty();
        // ядро 1.15 помнит роль 10 с: новая роль видна сразу
        works.repka.ryscore.perm.Roles.invalidate(target);
        Helm.log(on ? "moderator_add" : "moderator_remove", actor, target, n, "", "");
        Sync.helloAll(server);
        return null;
    }

    static @Nullable String perm(ServerPlayer p, CompoundTag a) {
        Perms.Node node = Perms.get(a.getString("node"));
        String role = a.getString("role");
        if (node == null) return Texts.t(p, "msg.perm.no_such");
        if (!Roles.PLAYER.equals(role) && !Roles.MODERATOR.equals(role)) return Texts.t(p, "msg.perm.operator");
        boolean value = a.getBoolean("value");
        Helm.setCell(node, role, value);
        Helm.log("perm", p, null, "", Said.lit(node.id()),
            Said.of(Roles.MODERATOR.equals(role) ? "ui.role.moderator" : "ui.role.player").then(Said.lit(": ")).then(Said.of(value ? "log.yes" : "log.no")));
        Sync.helloAll(p.server);
        return null;
    }

    static @Nullable String caps(ServerPlayer p, CompoundTag a) {
        var s = Helm.settings();
        if (a.contains("mute")) s.moderatorMuteMax = Term.code(Math.max(Term.MINUTE, a.getLong("mute")));
        if (a.contains("ban")) s.moderatorBanMax = Term.code(Math.max(Term.MINUTE, a.getLong("ban")));
        Helm.saveSettings();
        Helm.log("caps", p, null, "", Said.NONE, Said.of("log.caps", Said.term(s.caps().muteMax()), Said.term(s.caps().banMax())));
        Sync.staffChanged();
        return null;
    }

    static @Nullable String settings(ServerPlayer p, CompoundTag a) {
        var s = Helm.settings();
        List<Said> what = new ArrayList<>();
        if (a.contains("rulesOnJoin") && s.rulesOnJoin != a.getBoolean("rulesOnJoin")) {
            s.rulesOnJoin = a.getBoolean("rulesOnJoin");
            what.add(Said.of(s.rulesOnJoin ? "log.set.rules_on_join.on" : "log.set.rules_on_join.off"));
        }
        if (a.contains("newbieHours") && s.newbieHours != a.getInt("newbieHours")) {
            s.newbieHours = a.getInt("newbieHours");
            what.add(s.newbieHours == 0 ? Said.of("log.set.newbie.off") : Said.of("log.set.newbie", Said.count("msg.hours", s.newbieHours)));
        }
        if (a.contains("welcome") && !s.welcome.equals(a.getString("welcome"))) {
            s.welcome = a.getString("welcome").strip();
            what.add(Said.of("log.set.welcome"));
        }
        if (a.contains("serverName") && !s.serverName.equals(a.getString("serverName"))) {
            s.serverName = a.getString("serverName").strip();
            what.add(Said.of("log.set.server_name"));
        }
        if (a.contains("ladder")) {
            try {
                var steps = works.repka.ryshelm.logic.Ladder.steps(a.getString("ladder"));
                String text = new works.repka.ryshelm.logic.Ladder(steps, Term.DAY).text();
                if (!text.equals(s.ladder().text())) {
                    s.ladder = text;
                    what.add(Said.of("log.set.ladder", text));
                }
            } catch (IllegalArgumentException e) {
                return Texts.t(p, "msg.ladder_bad", a.getString("ladder"));
            }
        }
        if (a.contains("ladderDays") && s.ladderDays != a.getInt("ladderDays")) {
            s.ladderDays = a.getInt("ladderDays");
            what.add(Said.of("log.set.ladder_days", Said.count("term.days", s.ladderDays)));
        }
        if (a.contains("journalDays") && s.journalDays != a.getInt("journalDays")) {
            s.journalDays = a.getInt("journalDays");
            what.add(Said.of("log.set.journal_days", Said.count("term.days", s.journalDays)));
        }
        if (a.contains("afkMinutes") && s.afkMinutes != a.getInt("afkMinutes")) {
            s.afkMinutes = a.getInt("afkMinutes");
            what.add(s.afkMinutes == 0 ? Said.of("log.set.afk.off") : Said.of("log.set.afk", s.afkMinutes));
        }
        if (a.contains("idleKickMinutes") && s.idleKickMinutes != a.getInt("idleKickMinutes")) {
            s.idleKickMinutes = a.getInt("idleKickMinutes");
            what.add(s.idleKickMinutes == 0 ? Said.of("log.set.idle_kick.off") : Said.of("log.set.idle_kick", s.idleKickMinutes));
        }
        if (a.contains("antiSpam") && s.antiSpam != a.getBoolean("antiSpam")) {
            s.antiSpam = a.getBoolean("antiSpam");
            what.add(Said.of(s.antiSpam ? "log.set.anti_spam.on" : "log.set.anti_spam.off"));
        }
        if (a.contains("spamMuteMinutes") && s.spamMuteMinutes != a.getInt("spamMuteMinutes")) {
            s.spamMuteMinutes = a.getInt("spamMuteMinutes");
            what.add(s.spamMuteMinutes == 0 ? Said.of("log.set.spam_mute.off") : Said.of("log.set.spam_mute", s.spamMuteMinutes));
        }
        if (a.contains("reportCooldown") && s.reportCooldown != a.getInt("reportCooldown")) {
            s.reportCooldown = a.getInt("reportCooldown");
            what.add(Said.of("log.set.report_cooldown", s.reportCooldown));
        }
        if (what.isEmpty()) return null;
        Helm.saveSettings();
        Helm.log("settings", p, null, "", Said.join(", ", what), Said.of("log.rules_version", Helm.rules().version()));
        Gate.settingsChanged(p.server);
        Sync.helloAll(p.server);
        return null;
    }
}
