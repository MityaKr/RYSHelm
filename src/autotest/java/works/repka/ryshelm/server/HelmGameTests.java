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
