package works.repka.ryshelm.server;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.travel.TravelApi;
import works.repka.ryshelm.HelmPerms;
import works.repka.ryshelm.RYSHelm;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.data.Journal;
import works.repka.ryshelm.logic.Said;
import works.repka.ryshelm.logic.Term;

/**
 * Действия персонала над игроком (план 5.3): к игроку и позвать (через {@code TravelApi}, с историей «назад»), наблюдать и
 * вернуться, заморозить, инвентарь и сундук Края, корзина, команды оператора (вылечить, накормить, полёт, бессмертие,
 * скорость), переставить вне сети. Права проверяет вызывающий ({@link Requests}, {@link Commands}).
 */
public final class Staff {
    private static final ResourceLocation SPEED_ID = ResourceLocation.fromNamespaceAndPath(RYSHelm.MODID, "speed");

    /** Заморозка: кто заморозил и где стоять. Живёт, пока модератор в сети (план 5.4). */
    private record Frozen(UUID by, String byName, ResourceKey<Level> dim, double x, double y, double z) {}

    private static final Map<UUID, Frozen> FROZEN = new HashMap<>();

    private Staff() {}

    static void clear() {
        FROZEN.clear();
    }

    // ---- перемещения ----

    /** «К игроку»: без запроса и паузы, но с историей «назад». */
    public static @Nullable String tp(ServerPlayer mod, ServerPlayer target) {
        TravelApi.Result r = TravelApi.get().teleport(mod, TravelApi.Trip.to(TravelApi.Spot.of(target)).reason(TravelApi.Reason.STAFF)
            .label(Component.literal(target.getGameProfile().getName())).skipCooldown().skipWarmup().skipClaims().build());
        if (r.status() == TravelApi.Status.DENIED) return r.message().getString();
        Helm.log("tp", mod, target.getUUID(), target.getGameProfile().getName(), "", Sync.where(target));
        return null;
    }

    /** «Позвать к себе» без запроса (план 5.3). */
    public static @Nullable String tphere(ServerPlayer mod, ServerPlayer target) {
        if (!Punish.outranks(mod.server, mod, target.getUUID())) return Texts.t(mod, "msg.staff_only_op");
        TravelApi.Result r = TravelApi.get().teleport(target, TravelApi.Trip.to(TravelApi.Spot.of(mod)).reason(TravelApi.Reason.STAFF)
            .label(Component.literal(mod.getGameProfile().getName())).skipCooldown().skipWarmup().skipClaims().build());
        if (r.status() == TravelApi.Status.DENIED) return r.message().getString();
        Helm.log("tphere", mod, target.getUUID(), target.getGameProfile().getName(), "", Sync.where(mod));
        Sync.notice(target, "tphere", "row", "USERS", Texts.t(target, "msg.summoned", mod.getGameProfile().getName()), "", false);
        return null;
    }

    /** «К месту, где видели» (план 6, {@code /teleport_last}, {@code /tp_offline}): последнее место игрока вне сети. */
    public static @Nullable String tpLast(ServerPlayer mod, UUID target) {
        ServerPlayer online = mod.server.getPlayerList().getPlayer(target);
        if (online != null) return tp(mod, online);
        HelmData.PlayerInfo info = Helm.data().players.get(target);
        if (info == null || info.lastPos == null) return Texts.t(mod, "msg.tplast.unknown", Helm.data().name(target));
        String err = to(mod, info.lastPos.dim, info.lastPos.x, info.lastPos.y, info.lastPos.z, true);
        if (err == null) Helm.log("tp", mod, target, info.name, Said.NONE, Said.of("log.last_seen").then(Said.lit(" · @" + info.lastPos.dim + " " + info.lastPos.coords())));
        return err;
    }

    /** {@code /tpx <измерение>}: те же координаты в другом измерении, посадка безопасная. */
    public static @Nullable String tpx(ServerPlayer op, String dim) {
        String err = to(op, dim, op.getX(), op.getY(), op.getZ(), false);
        if (err == null) Helm.log("tp", op, null, "", "", "@" + dim + " " + Helm.spot(op).coords());
        return err;
    }

    /** {@code /jump}: на блок под прицелом до 256 блоков. */
    public static @Nullable String jump(ServerPlayer op) {
        var hit = op.pick(256, 1f, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult b) || hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return Texts.t(op, "msg.jump.none");
        var pos = b.getBlockPos().relative(b.getDirection());
        return to(op, op.level().dimension().location().toString(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, false);
    }

    /** Перенос персонала через {@code TravelApi}: без паузы и привата, с историей «назад». */
    static @Nullable String to(ServerPlayer p, String dim, double x, double y, double z, boolean safe) {
        ServerLevel level = level(p.server, dim);
        if (level == null) return Texts.t(p, "msg.no_dim", dim);
        var trip = TravelApi.Trip.to(TravelApi.Spot.of(level, x, y, z)).reason(TravelApi.Reason.STAFF).skipCooldown().skipWarmup().skipClaims();
        if (!safe) trip.skipSafeSpot();
        TravelApi.Result r = TravelApi.get().teleport(p, trip.build());
        return r.status() == TravelApi.Status.DENIED ? r.message().getString() : null;
    }

    /** «Переставить»: игрок вне сети окажется у оператора при следующем входе. */
    public static @Nullable String move(ServerPlayer op, UUID target, String name) {
        if (op.server.getPlayerList().getPlayer(target) != null) return Texts.t(op, "msg.move.online", name);
        HelmData.PlayerInfo info = Helm.data().player(target, name);
        info.moveTo = Helm.spot(op);
        info.moveBy = op.getGameProfile().getName();
        Helm.dirty();
        Helm.log("move", op, target, name, "", Sync.where(op));
        return null;
    }

    static void login(ServerPlayer p, HelmData.PlayerInfo info) {
        HelmData.Spot to = info.moveTo;
        if (to != null) {
            info.moveTo = null;
            Helm.dirty();
            ServerLevel level = level(p.server, to.dim);
            if (level != null) {
                TravelApi.get().teleport(p, TravelApi.Trip.to(TravelApi.Spot.of(level, to.x, to.y, to.z)).reason(TravelApi.Reason.STAFF)
                    .skipCooldown().skipWarmup().skipClaims().build());
            }
        }
        // заморозка переживает перезаход, если модератор ещё в сети
        Frozen f = FROZEN.get(p.getUUID());
        if (f != null) FROZEN.put(p.getUUID(), new Frozen(f.by, f.byName, p.level().dimension(), p.getX(), p.getY(), p.getZ()));
    }

    static void logout(ServerPlayer p) {
        // модератор вышел: его заморозки снимаются
        Iterator<Map.Entry<UUID, Frozen>> it = FROZEN.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Frozen> e = it.next();
            if (!e.getValue().by.equals(p.getUUID())) continue;
            it.remove();
            ServerPlayer target = p.server.getPlayerList().getPlayer(e.getKey());
            if (target != null) {
                Sync.notice(target, "freeze", "row", "SNOW", Texts.t(target, "msg.unfrozen"), "", false);
                Sync.hello(target);
            }
            Helm.log("unfreeze", p.getUUID(), p.getGameProfile().getName(), e.getKey(), Helm.data().name(e.getKey()), Said.NONE, Said.of("log.mod_left"));
        }
    }

    static @Nullable ServerLevel level(MinecraftServer server, String dim) {
        ResourceLocation id = ResourceLocation.tryParse(dim);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    // ---- наблюдение ----

    public static boolean spectating(UUID id) {
        return Helm.data().spectating.containsKey(id);
    }

    /** «Наблюдать»: режим наблюдателя рядом с игроком, «Вернуться» ставит назад (план 5.3). */
    public static @Nullable String spectate(ServerPlayer mod, ServerPlayer target) {
        if (mod == target) return Texts.t(mod, "msg.spectate.self");
        HelmData data = Helm.data();
        if (!data.spectating.containsKey(mod.getUUID())) {
            HelmData.Spot back = Helm.spot(mod);
            back.mode = mod.gameMode.getGameModeForPlayer().getName();
            back.since = System.currentTimeMillis();
            data.spectating.put(mod.getUUID(), back);
        }
        HelmData.Spot s = data.spectating.get(mod.getUUID());
        s.target = target.getUUID();
        s.targetName = target.getGameProfile().getName();
        Helm.dirty();
        mod.setGameMode(GameType.SPECTATOR);
        mod.teleportTo(target.serverLevel(), target.getX(), target.getY() + 1.5, target.getZ(), target.getYRot(), mod.getXRot());
        Helm.log("spectate_start", mod, target.getUUID(), target.getGameProfile().getName(), "", Sync.where(target));
        Sync.hello(mod);
        return null;
    }

    /** «Вернуться»: на место и в прежний режим игры; в журнал строка «наблюдал за X · 4 мин · вернулся на место». */
    public static @Nullable String unspectate(ServerPlayer mod) {
        HelmData.Spot back = Helm.data().spectating.remove(mod.getUUID());
        if (back == null) return Texts.t(mod, "ui.wheel.not_spectating");
        Helm.dirty();
        ServerLevel level = level(mod.server, back.dim);
        if (level == null) level = mod.server.overworld();
        mod.teleportTo(level, back.x, back.y, back.z, back.yRot, back.xRot);
        mod.setGameMode(GameType.byName(back.mode, GameType.SURVIVAL));
        long took = System.currentTimeMillis() - back.since;
        Helm.log("spectate", mod, back.target, back.targetName, Said.NONE, Said.of("log.spectated", Said.term(Math.max(Term.MINUTE, took))));
        Sync.hello(mod);
        return null;
    }

    /** Сервер упал, пока кто-то наблюдал: вернуть при входе. */
    static void restoreAfterCrash(MinecraftServer server) {
        if (!Helm.data().spectating.isEmpty()) RYSHelm.LOG.info("[ryshelm] spectators left from the last run: {}, they return with the button or command", Helm.data().spectating.size());
    }

    // ---- заморозка ----

    public static boolean frozen(UUID id) {
        return FROZEN.containsKey(id);
    }

    /** Игрок переехал на новый UUID: заморозка держит его и там. */
    static void moved(UUID from, UUID to) {
        Frozen f = FROZEN.remove(from);
        if (f != null) FROZEN.putIfAbsent(to, f);
    }

    /** Почему нельзя заморозить или разморозить: себя, равного или старшего по роли. Null, если можно. */
    static @Nullable String cannotFreeze(ServerPlayer mod, ServerPlayer target) {
        if (mod == target) return Texts.t(mod, "msg.freeze.self");
        return Punish.outranks(mod.server, mod, target.getUUID()) ? null : Texts.t(mod, "msg.staff_only_op");
    }

    /** Заморозить или разморозить; можно ли, решает {@link #cannotFreeze}. */
    public static String freeze(ServerPlayer mod, ServerPlayer target) {
        String name = target.getGameProfile().getName();
        if (FROZEN.remove(target.getUUID()) != null) {
            Helm.log("unfreeze", mod, target.getUUID(), name, "", "");
            Sync.notice(target, "freeze", "row", "SNOW", Texts.t(target, "msg.unfrozen"), "", false);
            Sync.hello(target);
            return Texts.t(mod, "msg.freeze.off", name);
        }
        FROZEN.put(target.getUUID(), new Frozen(mod.getUUID(), mod.getGameProfile().getName(), target.level().dimension(), target.getX(), target.getY(), target.getZ()));
        Helm.log("freeze", mod, target.getUUID(), name, "", Sync.where(target));
        Sync.notice(target, "freeze", "card", "SNOW", Texts.t(target, "msg.frozen"), Texts.t(target, "msg.frozen.line", mod.getGameProfile().getName()), true);
        Sync.hello(target);
        return Texts.t(mod, "msg.freeze.on", name);
    }

    static void tick(MinecraftServer server) {
        if (FROZEN.isEmpty()) return;
        for (Map.Entry<UUID, Frozen> e : FROZEN.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) continue;
            Frozen f = e.getValue();
            boolean away = p.level().dimension() != f.dim || p.distanceToSqr(f.x, f.y, f.z) > 0.04;
            if (away) {
                ServerLevel level = server.getLevel(f.dim);
                if (level != null) p.teleportTo(level, f.x, f.y, f.z, p.getYRot(), p.getXRot());
            }
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        }
    }

    // ---- инвентарь, сундук Края, корзина ----

    public static @Nullable String invsee(ServerPlayer mod, ServerPlayer target) {
        // в своём инвентаре одна стопка видна в двух слотах, и перенос с Shift её удваивает
        if (mod == target) return Texts.t(mod, "msg.invsee.self");
        boolean edit = HelmPerms.INVSEE_EDIT.test(mod);
        mod.openMenu(new SimpleMenuProvider((id, inv, p) -> Peek.inventory(id, inv, target, edit),
            Texts.c(mod, edit ? "msg.menu.inventory" : "msg.menu.inventory.view", target.getGameProfile().getName())));
        Helm.log(edit ? "invsee_edit" : "invsee", mod, target.getUUID(), target.getGameProfile().getName(), Said.NONE, Said.of(edit ? "log.could_edit" : "log.view_only"));
        return null;
    }

    /** Свой сундук Края всем, чужой модератору (смотреть) и оператору (менять). */
    public static void enderChest(ServerPlayer viewer, ServerPlayer target) {
        if (viewer == target) {
            viewer.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, target.getEnderChestInventory()),
                Component.translatable("container.enderchest")));
            return;
        }
        boolean edit = HelmPerms.INVSEE_EDIT.test(viewer);
        viewer.openMenu(new SimpleMenuProvider((id, inv, p) -> Peek.ender(id, inv, target, edit),
            Texts.c(viewer, edit ? "msg.menu.ender" : "msg.menu.ender.view", target.getGameProfile().getName())));
        Helm.log("enderchest", viewer, target.getUUID(), target.getGameProfile().getName(), Said.NONE, Said.of(edit ? "log.could_edit" : "log.view_only"));
    }

    /** Корзина: что положил, пропадает при закрытии. */
    public static void trash(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, new SimpleContainer(27)), Texts.c(p, "msg.menu.trash")));
    }

    // ---- оператор ----

    public static String heal(ServerPlayer op, ServerPlayer target) {
        target.setHealth(target.getMaxHealth());
        target.clearFire();
        target.getFoodData().setFoodLevel(20);
        log(op, target, "heal", "");
        return Texts.t(op, "msg.cheat.heal", target.getGameProfile().getName());
    }

    public static String feed(ServerPlayer op, ServerPlayer target) {
        target.getFoodData().setFoodLevel(20);
        target.getFoodData().setSaturation(20f);
        log(op, target, "feed", "");
        return Texts.t(op, "msg.cheat.feed", target.getGameProfile().getName());
    }

    public static String extinguish(ServerPlayer op, ServerPlayer target) {
        target.clearFire();
        log(op, target, "extinguish", "");
        return Texts.t(op, "msg.cheat.extinguish", target.getGameProfile().getName());
    }

    public static String fly(ServerPlayer op, ServerPlayer target) {
        var a = target.getAbilities();
        a.mayfly = !a.mayfly;
        if (!a.mayfly) a.flying = false;
        target.onUpdateAbilities();
        log(op, target, "fly", a.mayfly ? Journal.D_ON : Journal.D_OFF);
        Sync.hello(target);
        return Texts.t(op, a.mayfly ? "msg.cheat.fly.on" : "msg.cheat.fly.off", target.getGameProfile().getName());
    }

    public static String god(ServerPlayer op, ServerPlayer target) {
        var a = target.getAbilities();
        a.invulnerable = !a.invulnerable;
        target.onUpdateAbilities();
        log(op, target, "god", a.invulnerable ? Journal.D_ON : Journal.D_OFF);
        Sync.hello(target);
        return Texts.t(op, a.invulnerable ? "msg.cheat.god.on" : "msg.cheat.god.off", target.getGameProfile().getName());
    }

    /** Скорость ходьбы и полёта: 1 обычная, до 10. */
    public static String speed(ServerPlayer op, ServerPlayer target, float times) {
        float k = Math.max(0.1f, Math.min(10f, times));
        AttributeInstance attr = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null) {
            attr.removeModifier(SPEED_ID);
            if (Math.abs(k - 1f) > 0.01f) attr.addPermanentModifier(new AttributeModifier(SPEED_ID, k - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        target.getAbilities().setFlyingSpeed(0.05f * k);
        target.onUpdateAbilities();
        log(op, target, "speed", "×" + (k == Math.round(k) ? Integer.toString(Math.round(k)) : Float.toString(k)));
        return Texts.t(op, "msg.cheat.speed", target.getGameProfile().getName(), k);
    }

    private static void log(ServerPlayer op, ServerPlayer target, String type, String detail) {
        Helm.log(type, op, op == target ? null : target.getUUID(), op == target ? "" : target.getGameProfile().getName(), Said.lit(detail), op == target ? Said.of("log.self") : Said.NONE);
    }

    public static boolean flying(ServerPlayer p) {
        return p.getAbilities().mayfly && !p.isCreative() && !p.isSpectator();
    }

    public static boolean god(ServerPlayer p) {
        return p.getAbilities().invulnerable && !p.isCreative() && !p.isSpectator();
    }
}
