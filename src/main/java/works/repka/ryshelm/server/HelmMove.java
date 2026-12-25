package works.repka.ryshelm.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.player.PlayerMoves;
import works.repka.ryshelm.RYSHelm;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.data.PlayerCarry;
import works.repka.ryshelm.logic.Said;

/**
 * Перенос игрока на новый UUID (0.2.25, {@code /rys player move} ядра): роль, наказания с историей, заметки, жалобы,
 * принятые правила, наиграно до переноса, паузы наборов, заморозка. Бан в списке игры переносит ядро
 * (1.34.2), под старым UUID он остаётся; здесь только связь двух UUID, по ней снятие действует на оба ({@link Punish#pardon}).
 * Старые строки журнала не меняются.
 * Запись о переносе одна, по событию ядра: она нужна и тогда, когда RYSHelm о прежнем UUID ничего не знал.
 */
public final class HelmMove implements PlayerMoves.Provider, PlayerMoves.Listener {
    private static final HelmMove INSTANCE = new HelmMove();

    private HelmMove() {}

    public static void register() {
        PlayerMoves.register(INSTANCE);
        PlayerMoves.listen(INSTANCE);
    }

    private static String actor(PlayerMoves.Context c) {
        return c.operator() == null ? Helm.CONSOLE : c.operatorName();
    }

    @Override
    public String modId() {
        return RYSHelm.MODID;
    }

    @Override
    public Component name() {
        return Texts.c(null, "move.name");
    }

    @Override
    public List<String> files(PlayerMoves.Context c) {
        return List.of("ryshelm/helm.json", "ryshelm/players.json");
    }

    @Override
    public void flush(PlayerMoves.Context c) {
        Helm.flush();
    }

    @Override
    public Map<UUID, String> names(MinecraftServer server) {
        Map<UUID, String> out = new java.util.LinkedHashMap<>(Helm.data().moderators);
        Helm.data().players.forEach((id, p) -> {
            if (p.name != null && !p.name.isEmpty()) out.put(id, p.name);
        });
        return out;
    }

    @Override
    public PlayerMoves.Findings preview(PlayerMoves.Context c) {
        PlayerCarry.Trace a = PlayerCarry.trace(Helm.data(), c.from()), b = PlayerCarry.trace(Helm.data(), c.to());
        PlayerMoves.Findings out = PlayerMoves.Findings.nothing();
        if (a.empty() && !Staff.frozen(c.from())) return out;
        describe(a, Staff.frozen(c.from()), (k, args) -> out.andFound(Texts.c(null, k, args)));
        describe(b, false, (k, args) -> out.kept(Texts.c(null, k, args)));
        return out;
    }

    @Override
    public @Nullable PlayerMoves.Report move(PlayerMoves.Context c) {
        String name = c.toName().equals(c.to().toString().substring(0, 8)) ? "" : c.toName();
        PlayerCarry.move(Helm.data(), c.from(), c.to(), name, actor(c), System.currentTimeMillis());
        Staff.moved(c.from(), c.to());
        Helm.dirty();
        Helm.flush();
        Sync.staffChanged();
        return null;
    }

    /** Строка журнала персонала: кто, кого, с какого UUID; справа что переехало у «Сервера», у кого ещё и у кого не вышло. */
    @Override
    public void onMoved(PlayerMoves.Done done) {
        PlayerMoves.Context c = done.context();
        List<Said> note = new ArrayList<>();
        List<String> others = new ArrayList<>(), left = new ArrayList<>();
        for (PlayerMoves.Part p : done.moved()) {
            if (p.modId().equals(RYSHelm.MODID)) for (Component line : p.lines()) note.add(said(line));
            else others.add(label(p));
            // бан перенесло ядро и у старого он остался: снятие должно найти оба, даже если своих записей об игроке нет
            if (p.id().equals("minecraft:bans") && !PlayerCarry.before(Helm.data(), c.to()).contains(c.from())) {
                PlayerCarry.link(Helm.data(), c.from(), c.to());
                Helm.dirty();
                Helm.flush();
            }
        }
        for (List<PlayerMoves.Part> list : List.of(done.partial(), done.skipped(), done.failed())) for (PlayerMoves.Part p : list) left.add(label(p));
        if (!others.isEmpty()) note.add(Said.of("log.player_move.others", String.join(", ", others)));
        if (!left.isEmpty()) note.add(Said.of("log.player_move.left", String.join(", ", left)));
        Helm.log("player_move", c.operator(), actor(c), c.to(), c.toName(), Said.of("log.player_move", c.fromName(), c.from()), Said.join(" · ", note));
        Helm.flushJournal();
    }

    /** Своя строка показа обратно ключом: журнал читают на разных языках. */
    private static Said said(Component line) {
        if (line.getContents() instanceof TranslatableContents t && t.getKey().startsWith("ryshelm.")) return Said.of(t.getKey().substring("ryshelm.".length()), t.getArgs());
        return Said.lit(line.getString());
    }

    /** Имя мода, у части мода или игры её короткое имя: {@code stats}. Одно на всех языках. */
    private static String label(PlayerMoves.Part p) {
        int colon = p.id().indexOf(':');
        if (colon >= 0) return p.id().substring(colon + 1);
        ModList mods = ModList.get();
        return mods == null ? p.modId() : mods.getModContainerById(p.modId()).map(m -> m.getModInfo().getDisplayName()).orElse(p.modId());
    }

    private static void describe(PlayerCarry.Trace t, boolean frozen, BiConsumer<String, Object[]> out) {
        if (t.moderator()) out.accept("move.moderator", new Object[0]);
        if (t.punishments() > 0) out.accept("move.punishments", new Object[] {t.punishments()});
        if (t.notes() > 0) out.accept("move.notes", new Object[] {t.notes()});
        if (t.reports() > 0) out.accept("move.reports", new Object[] {t.reports()});
        if (t.given() > 0) out.accept("move.given", new Object[] {t.given()});
        if (t.rules()) out.accept("move.rules", new Object[0]);
        if (t.kits() > 0) out.accept("move.kits", new Object[] {t.kits()});
        if (frozen) out.accept("move.frozen", new Object[0]);
        if (t.known()) out.accept("move.known", new Object[0]);
    }
}
