package works.repka.ryshelm.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mojang.authlib.GameProfile;
import java.nio.file.Path;
import java.util.Date;
import java.util.UUID;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import works.repka.ryshelm.logic.Term;

/** Бан в списке игры при переносе: появляется у нового с тем же сроком, у старого остаётся, строгий не смягчается. */
class HelmMoveBanTest {
    @TempDir Path dir;
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID();
    // список игры хранит срок до секунды
    final Date day = new Date((System.currentTimeMillis() + Term.DAY) / 1000 * 1000), week = new Date(day.getTime() + 6 * Term.DAY);
    UserBanList bans;

    @BeforeEach
    void open() {
        bans = new UserBanList(dir.resolve("banned-players.json").toFile());
    }

    void ban(UUID id, Date until) {
        bans.add(new UserBanListEntry(new GameProfile(id, "Old"), new Date(1_000_000), "Dev", until, "griefing"));
    }

    @Test
    void termAndReasonSurviveRestart() throws Exception {
        ban(a, week);
        assertNotNull(HelmMove.carryBan(bans, a, b, "New"));
        bans.load();
        UserBanListEntry now = HelmMove.entry(bans, b);
        assertEquals(week, now.getExpires());
        assertEquals("griefing", now.getReason());
        assertEquals("Dev", now.getSource());
        assertEquals(new Date(1_000_000), now.getCreated());
        assertNotNull(HelmMove.entry(bans, a), "под старым UUID бан остаётся");
        assertNull(HelmMove.carryBan(bans, a, b, "New"), "повтор ничего не меняет");
    }

    @Test
    void stricterWins() {
        ban(a, null);
        ban(b, day);
        assertNotNull(HelmMove.carryBan(bans, a, b, "New"));
        assertNull(HelmMove.entry(bans, b).getExpires(), "навсегда строже дня");
        ban(a, day);
        assertNull(HelmMove.carryBan(bans, a, b, "New"));
        assertNull(HelmMove.entry(bans, b).getExpires(), "свой более строгий бан не смягчается");
    }

    @Test
    void expiredOrAbsentIsNotCarried() {
        assertNull(HelmMove.carryBan(bans, a, b, "New"));
        ban(a, new Date(System.currentTimeMillis() - Term.MINUTE));
        assertNull(HelmMove.carryBan(bans, a, b, "New"));
        assertNull(HelmMove.entry(bans, b));
    }
}
