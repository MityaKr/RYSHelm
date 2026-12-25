package works.repka.ryshelm.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import works.repka.ryscore.player.PlayerMoves;
import works.repka.ryscore.testkit.PlayerMovesKit;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.data.Journal;
import works.repka.ryshelm.logic.Kind;
import works.repka.ryshelm.logic.Lang;

/** Перенос игрока ядром без игры: в журнале персонала ровно одна запись, знал ли RYSHelm прежний UUID или нет. */
class HelmMoveJournalTest {
    @TempDir Path world;
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), op = UUID.randomUUID();
    final HelmData data = new HelmData();
    /** Сосед: переносит всегда или падает. */
    boolean neighbourFails;
    /** Ядро перенесло бан из списка игры. */
    boolean banned;

    @BeforeEach
    void open() throws Exception {
        set("data", data);
        set("journal", new Journal(world.resolve("ryshelm"), 90, ZoneId.of("Europe/Chisinau")));
        HelmMove.register();
        PlayerMoves.register(new PlayerMoves.Provider() {
            @Override public String modId() { return "neighbour"; }
            @Override public PlayerMoves.Findings preview(PlayerMoves.Context c) { return PlayerMoves.Findings.found(Component.literal("x")); }
            @Override public PlayerMoves.Report move(PlayerMoves.Context c) {
                if (neighbourFails) throw new IllegalStateException("broken");
                return null;
            }
        });
    }

    /** Своих записей об игроке нет, а бан был: снятие потом должно найти оба UUID. */
    @Test
    void gameBanLinksBothUuids() {
        PlayerMoves.register(new PlayerMoves.Provider() {
            @Override public String modId() { return "minecraft"; }
            @Override public String id() { return "minecraft:bans"; }
            @Override public PlayerMoves.Findings preview(PlayerMoves.Context c) {
                return banned ? PlayerMoves.Findings.found(Component.literal("x")) : PlayerMoves.Findings.nothing();
            }
            @Override public PlayerMoves.Report move(PlayerMoves.Context c) { return null; }
        });
        run(op, "Dev");
        assertTrue(data.moved.isEmpty());
        banned = true;
        List<Journal.Entry> lines = run(op, "Dev");
        banned = false;
        assertEquals("ещё переехало: bans, neighbour", lines.get(0).n);
        assertEquals(List.of(a), works.repka.ryshelm.data.PlayerCarry.before(data, b));
    }

    @AfterEach
    void close() throws Exception {
        Helm.journal().close();
        set("data", new HelmData());
        set("journal", null);
    }

    /** Сервера нет: данные и журнал кладём сами. */
    static void set(String field, Object value) throws Exception {
        var f = Helm.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(null, value);
    }

    List<Journal.Entry> run(UUID by, String name) {
        PlayerMovesKit.run(PlayerMovesKit.context(world, a, "Old", b, "New", false), by, name);
        return Helm.journal().query(e -> true, 10);
    }

    @Test
    void knownPlayer() {
        data.player(a, "Old");
        data.moderators.put(a, "Old");
        HelmData.Punishment warn = new HelmData.Punishment();
        warn.id = data.id();
        warn.kind = Kind.WARN;
        warn.target = a;
        data.punishments.add(warn);
        List<Journal.Entry> lines = run(op, "Dev");
        assertEquals(1, lines.size());
        Journal.Entry e = lines.get(0);
        assertEquals("player_move", e.type);
        assertEquals(op, e.a);
        assertEquals("Dev", e.an);
        assertEquals(b, e.p);
        assertEquals("New", e.pn);
        assertEquals("со старого: Old (" + a + ")", e.d);
        assertEquals("модератор · наказаний: 1 · время в игре и последнее место · ещё переехало: neighbour", e.n);
        assertEquals("moderator · punishments: 1 · play time and last place · also moved: neighbour", e.note(Lang.en()));
        assertTrue(data.moderators.containsKey(b) && data.history(b).size() == 1);
    }

    @Test
    void unknownPlayer() {
        List<Journal.Entry> lines = run(null, "Server");
        assertEquals(1, lines.size());
        assertEquals(null, lines.get(0).a);
        assertEquals(Helm.CONSOLE, lines.get(0).an);
        assertEquals("ещё переехало: neighbour", lines.get(0).n);
        assertTrue(data.players.isEmpty(), "лишних сведений не завелось");
    }

    @Test
    void failureIsWritten() {
        neighbourFails = true;
        List<Journal.Entry> lines = run(op, "Dev");
        assertEquals(1, lines.size());
        assertEquals("не переехало полностью: neighbour", lines.get(0).n);
    }
}
