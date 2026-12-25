package works.repka.ryshelm.server;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import java.util.Date;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import works.repka.ryscore.perm.Roles;
import works.repka.ryshelm.RYSHelm;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.logic.Kind;
import works.repka.ryshelm.logic.Term;

/** Находки разбора кода 24.12 на тестовом сервере без окна: {@code gradlew runDedicated}. */
@GameTestHolder(RYSHelm.MODID)
@PrefixGameTestTemplate(false)
public final class HelmGameTests {
    private HelmGameTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        return h.makeMockServerPlayerInLevel();
    }

    private static ServerPlayer operator(GameTestHelper h) {
        ServerPlayer p = player(h);
        // сервер GameTest даёт /op уровень 0: запись со своим уровнем
        p.server.getPlayerList().getOps().add(new net.minecraft.server.players.ServerOpListEntry(p.getGameProfile(), 4, false));
        Roles.invalidateAll();
        h.assertTrue(Roles.atLeast(p, Roles.OPERATOR), "operator");
        return p;
    }

    private static ServerPlayer moderator(GameTestHelper h) {
        ServerPlayer p = player(h);
        Helm.data().moderators.put(p.getUUID(), p.getGameProfile().getName());
        Roles.invalidateAll();
        h.assertTrue(Roles.atLeast(p, Roles.MODERATOR) && !Roles.atLeast(p, Roles.OPERATOR), "moderator");
        return p;
    }

    private static void leave(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            p.server.getPlayerList().deop(p.getGameProfile());
            Helm.data().moderators.remove(p.getUUID());
            p.server.getPlayerList().remove(p);
        }
        Roles.invalidateAll();
    }

    /** /report берёт ник словом: незнакомый не уходит в сеть и не заводит игрока, знакомый работает. */
    @GameTest(template = "empty", batch = "helm_report")
    public static void reportKnowsOnlySeenPlayers(GameTestHelper h) {
        ServerPlayer from = player(h), target = player(h);
        MinecraftServer s = from.server;
        var node = s.getCommands().getDispatcher().getRoot().getChild("report").getChild("player");
        h.assertFalse(((ArgumentCommandNode<?, ?>) node).getType() instanceof GameProfileArgument, "a nick must not be looked up online");
        int before = Helm.data().reports.size();
        s.getCommands().performPrefixedCommand(from.createCommandSourceStack(), "report qweasd1 text");
        h.assertTrue(Helm.data().byName("qweasd1") == null && Helm.data().reports.size() == before, "unknown player");
        HelmData.PlayerInfo info = Helm.data().player(target.getUUID(), "Seen_before");
        s.getCommands().performPrefixedCommand(from.createCommandSourceStack(), "report seen_before text");
        h.assertValueEqual(Helm.data().reports.size(), before + 1, "reports");
        h.assertValueEqual(Helm.data().reports.get(before).target, info.id, "target");
        leave(from, target);
        h.succeed();
    }

    /** Бан командой игры навсегда модератор не укорачивает и не снимает, оператор может. */
    @GameTest(template = "empty", batch = "helm_ban")
    public static void moderatorKeepsOperatorsBan(GameTestHelper h) {
        ServerPlayer op = operator(h), mod = moderator(h), target = player(h);
        GameProfile gp = target.getGameProfile();
        UserBanList bans = op.server.getPlayerList().getBans();
        leave(target);
        bans.add(new UserBanListEntry(gp, new Date(), "Server", null, "test"));
        h.assertTrue(Punish.give(op.server, mod, gp.getId(), gp.getName(), Kind.BAN, Term.MINUTE, 0, "", true) != null, "shorter ban over the game's one");
        h.assertTrue(Punish.lift(op.server, mod, gp.getId(), Kind.BAN) != null, "moderator lifts the game's ban");
        h.assertTrue(bans.isBanned(gp) && bans.get(gp).getExpires() == null, "still banned forever");
        h.assertTrue(Punish.lift(op.server, op, gp.getId(), Kind.BAN) == null && !bans.isBanned(gp), "operator lifts");
        h.assertTrue(Punish.give(op.server, op, gp.getId(), gp.getName(), Kind.BAN, Term.FOREVER, 0, "", true) == null, "operator bans");
        h.assertTrue(Punish.give(op.server, mod, gp.getId(), gp.getName(), Kind.BAN, Term.MINUTE, 0, "", true) != null, "shorter ban over operator's");
        h.assertTrue(Punish.lift(op.server, op, gp.getId(), Kind.BAN) == null, "operator lifts again");
        h.assertTrue(Punish.give(op.server, mod, gp.getId(), gp.getName(), Kind.BAN, Term.HOUR, 0, "", true) == null, "own ban");
        String why = Punish.give(op.server, mod, gp.getId(), gp.getName(), Kind.BAN, Term.MINUTE, 0, "", true);
        h.assertTrue(why == null, "own ban made shorter: " + why);
        h.assertTrue(Punish.lift(op.server, mod, gp.getId(), Kind.BAN) == null && !bans.isBanned(gp), "own ban lifted");
        leave(op, mod);
        h.succeed();
    }

    /** Чужой инвентарь полон: стопка с Shift остаётся у оператора, броня и рука цели пустые. Есть место: уходит в него. */
    @GameTest(template = "empty", batch = "helm_peek")
    public static void shiftIntoFullInventoryLosesNothing(GameTestHelper h) {
        ServerPlayer op = operator(h), target = player(h);
        for (int i = 0; i < 36; i++) target.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        op.getInventory().clearContent();
        for (int i = 0; i < 9; i++) op.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        h.assertTrue(Staff.invsee(op, target) == null, "opens");
        // последние девять слотов окна это панель оператора
        for (int i = 72; i < 81; i++) op.containerMenu.clicked(i, 0, ClickType.QUICK_MOVE, op);
        h.assertValueEqual(op.getInventory().countItem(Items.DIRT), 9 * 64, "dirt kept");
        for (int i = 36; i < 41; i++) h.assertTrue(target.getInventory().getItem(i).isEmpty(), "armor and hand");
        target.getInventory().setItem(20, ItemStack.EMPTY);
        op.containerMenu.clicked(72, 0, ClickType.QUICK_MOVE, op);
        h.assertValueEqual(target.getInventory().getItem(20).getCount(), 64, "free slot is filled");
        h.assertValueEqual(op.getInventory().countItem(Items.DIRT), 8 * 64, "dirt moved");
        op.closeContainer();
        h.assertTrue(Staff.invsee(op, op) != null && op.containerMenu == op.inventoryMenu, "own inventory stays closed");
        leave(op, target);
        h.succeed();
    }

    /** Модератор не морозит и не зовёт оператора, себя не размораживает; игрока может. */
    @GameTest(template = "empty", batch = "helm_roles")
    public static void moderatorCannotHoldStaff(GameTestHelper h) {
        ServerPlayer op = operator(h), mod = moderator(h), target = player(h);
        h.assertTrue(Staff.cannotFreeze(mod, op) != null && Staff.tphere(mod, op) != null, "operator");
        h.assertTrue(Staff.cannotFreeze(mod, mod) != null, "self");
        h.assertTrue(Staff.cannotFreeze(mod, target) == null && Staff.cannotFreeze(op, mod) == null, "allowed");
        mod.server.getCommands().performPrefixedCommand(mod.createCommandSourceStack(), "rys admin freeze @s");
        h.assertFalse(Staff.frozen(mod.getUUID()), "the command asks too");
        leave(op, mod, target);
        h.succeed();
    }

    /** Причина из пакета режется; снятый с роли модератор своё прежнее наказание не снимает, вернули роль: снимает. */
    @GameTest(template = "empty", batch = "helm_packets")
    public static void packetsAreChecked(GameTestHelper h) {
        ServerPlayer mod = moderator(h), target = player(h);
        var a = new net.minecraft.nbt.CompoundTag();
        a.putString("kind", "mute");
        a.putUUID("target", target.getUUID());
        a.putLong("term", Term.HOUR);
        a.putString("reason", "x".repeat(50_000));
        Requests.handle(mod, "punish", a);
        HelmData.Punishment mute = Punish.muted(target.getUUID());
        h.assertTrue(mute != null && mute.reason.length() == works.repka.ryshelm.logic.Limits.REASON, "reason is cut");
        Helm.data().moderators.remove(mod.getUUID());
        Roles.invalidateAll();
        h.assertTrue(Punish.revoke(mod.server, mod, mute.id) != null && Punish.muted(target.getUUID()) != null, "no longer a moderator");
        Helm.data().moderators.put(mod.getUUID(), mod.getGameProfile().getName());
        Roles.invalidateAll();
        h.assertTrue(Punish.revoke(mod.server, mod, mute.id) == null && Punish.muted(target.getUUID()) == null, "moderator lifts his own");
        leave(mod, target);
        h.succeed();
    }

    /** Наказания после переноса: новый бан и заглушение действуют под обоими UUID, снятие по любому из них снимает с обоих. */
    @GameTest(template = "empty", batch = "helm_move_after")
    public static void punishmentsAfterMoveReachOldUuid(GameTestHelper h) {
        ServerPlayer op = operator(h), old = player(h), mod = moderator(h);
        MinecraftServer s = op.server;
        GameProfile from = old.getGameProfile(), to = new GameProfile(java.util.UUID.randomUUID(), "New_after");
        UserBanList bans = s.getPlayerList().getBans();
        HelmData data = Helm.data();
        data.player(to.getId(), to.getName());
        works.repka.ryshelm.data.PlayerCarry.move(data, from.getId(), to.getId(), to.getName(), "test", System.currentTimeMillis());

        // заглушён новый, пишет старый: чат сервера идёт через то же событие, что и у игрока
        h.assertTrue(chat(old), "not muted yet");
        h.assertTrue(Punish.give(s, op, to.getId(), to.getName(), Kind.MUTE, Term.HOUR, 0, "", true) == null, "mute");
        h.assertFalse(chat(old), "muted under the old uuid");
        h.assertTrue(Punish.lift(s, op, from.getId(), Kind.MUTE) == null, "unmute by the old name");
        h.assertTrue(chat(old) && Punish.muted(to.getId()) == null, "unmuted under both");
        h.assertTrue(Punish.give(s, op, from.getId(), from.getName(), Kind.MUTE, Term.HOUR, 0, "", true) == null, "mute by the old name");
        h.assertTrue(data.active(to.getId(), Kind.MUTE, System.currentTimeMillis()) != null && !chat(old), "one record, both muted");
        h.assertTrue(Punish.lift(s, op, to.getId(), Kind.MUTE) == null && chat(old), "unmute by the new name");

        // бан нового отключает и вошедшего под старым
        h.assertTrue(Punish.give(s, op, to.getId(), to.getName(), Kind.BAN, 7 * Term.DAY, 0, "", true) == null, "ban");
        h.assertTrue(bans.isBanned(from) && bans.isBanned(to), "banned under both");
        h.assertValueEqual(bans.get(from).getExpires(), bans.get(to).getExpires(), "same term");
        h.assertTrue(Punish.give(s, mod, from.getId(), from.getName(), Kind.BAN, Term.HOUR, 0, "", true) != null, "a moderator cannot shorten it by the old name");
        h.assertTrue(Punish.lift(s, mod, from.getId(), Kind.BAN) != null && bans.isBanned(to), "nor lift");
        h.assertTrue(Punish.lift(s, op, from.getId(), Kind.BAN) == null && !bans.isBanned(from) && !bans.isBanned(to), "lifted by the old name");
        h.assertTrue(Punish.give(s, op, from.getId(), from.getName(), Kind.BAN, Term.FOREVER, 0, "", true) == null && bans.isBanned(to), "ban by the old name");
        h.assertTrue(Punish.lift(s, op, to.getId(), Kind.BAN) == null && !bans.isBanned(from) && !bans.isBanned(to), "lifted by the new name");
        data.moderators.put(to.getId(), to.getName());
        Roles.invalidateAll();
        h.assertTrue(Punish.give(s, mod, from.getId(), from.getName(), Kind.MUTE, Term.HOUR, 0, "", true) != null, "the old name does not get around the role");
        data.moderators.remove(to.getId());
        leave(op, mod, old);
        h.succeed();
    }

    /** Прошло ли сообщение игрока в чат. */
    private static boolean chat(ServerPlayer p) {
        var e = new net.neoforged.neoforge.event.ServerChatEvent(p, "hi", net.minecraft.network.chat.Component.literal("hi"));
        return !net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(e).isCanceled();
    }

    /** Перенос на новый UUID командой ядра: бан держится под обоими UUID с прежним сроком, снятие снимает оба, в журнале оператор. */
    @GameTest(template = "empty", batch = "helm_move")
    public static void moveKeepsBan(GameTestHelper h) {
        ServerPlayer op = operator(h);
        MinecraftServer s = op.server;
        GameProfile from = new GameProfile(java.util.UUID.randomUUID(), "Old_uuid"), to = new GameProfile(java.util.UUID.randomUUID(), "New_uuid");
        UserBanList bans = s.getPlayerList().getBans();
        Helm.data().player(from.getId(), from.getName()).kits.put("start", 5L);
        Helm.data().player(to.getId(), to.getName());
        h.assertTrue(Punish.give(s, op, from.getId(), from.getName(), Kind.BAN, 7 * Term.DAY, 0, "test", true) == null, "banned");
        Date until = bans.get(from).getExpires();
        s.getCommands().performPrefixedCommand(op.createCommandSourceStack(), "rys player move " + from.getId() + " " + to.getId());
        h.assertFalse(bans.isBanned(to), "the preview changes nothing");
        s.getCommands().performPrefixedCommand(op.createCommandSourceStack(), "rys player confirm");
        h.assertTrue(bans.isBanned(from) && bans.isBanned(to), "banned under both");
        h.assertValueEqual(bans.get(to).getExpires(), until, "same term");
        long now = System.currentTimeMillis();
        h.assertTrue(Helm.data().active(to.getId(), Kind.BAN, now) != null && Helm.data().history(from.getId()).isEmpty(), "history");
        h.assertValueEqual(Helm.data().players.get(to.getId()).kits.get("start"), 5L, "kit cooldown");
        h.assertFalse(Helm.data().players.containsKey(from.getId()), "nothing left with the old one");
        var lines = Helm.journal().query(e -> "player_move".equals(e.type) && to.getId().equals(e.p), 10);
        h.assertTrue(lines.size() == 1 && op.getUUID().equals(lines.get(0).a) && lines.get(0).d.contains(from.getId().toString()), "journal");
        s.getCommands().performPrefixedCommand(op.createCommandSourceStack(), "rys player move " + from.getId() + " " + to.getId());
        s.getCommands().performPrefixedCommand(op.createCommandSourceStack(), "rys player confirm");
        h.assertValueEqual(Helm.journal().query(e -> "player_move".equals(e.type) && to.getId().equals(e.p), 10).size(), 1, "repeat does nothing");
        h.assertTrue(Punish.lift(s, op, to.getId(), Kind.BAN) == null && !bans.isBanned(to) && !bans.isBanned(from), "lifted under both");
        leave(op);
        h.succeed();
    }

    /** Остановка сервера: место и время тех, кто в сети, записаны. */
    @GameTest(template = "empty", batch = "helm_stop")
    public static void stopRemembersWhoIsOnline(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = p.server;
        p.setPos(p.getX(), 200, p.getZ());
        Helm.stop();
        Helm.start(s);
        HelmData.PlayerInfo info = Helm.data().players.get(p.getUUID());
        h.assertTrue(info != null && info.lastPos != null && info.lastPos.y == 200, "last place is written");
        leave(p);
        h.succeed();
    }
}
