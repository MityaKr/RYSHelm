package works.repka.ryshelm.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import works.repka.ryshelm.logic.Kind;
import works.repka.ryshelm.logic.Ladder;
import works.repka.ryshelm.logic.Term;

/** Перенос сведений об игроке на новый UUID (0.2.25): ничего не теряется, строгое остаётся в силе, повтор пустой. */
class PlayerCarryTest {
    static final long NOW = HelmDataTest.NOW;
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), other = UUID.randomUUID();
    final HelmData d = new HelmData();

    void move() {
        PlayerCarry.move(d, a, b, "New", "Dev", NOW);
    }

    @Test
    void punishmentsKeepHistoryAndLadder() {
        HelmDataTest.p(d, a, Kind.WARN, NOW - Term.DAY, 0);
        HelmData.Punishment mute = HelmDataTest.p(d, a, Kind.MUTE, NOW - Term.HOUR, NOW + Term.DAY);
        HelmData.Punishment given = HelmDataTest.p(d, other, Kind.MUTE, NOW - Term.HOUR, NOW + Term.DAY);
        given.by = a;
        Ladder.Hint before = Ladder.defaults().next(d.past(a), NOW);
        assertEquals(2, d.history(a).size());
        move();
        assertTrue(d.history(a).isEmpty(), "индекс построен заново");
        assertEquals(2, d.history(b).size());
        assertSame(mute, d.active(b, Kind.MUTE, NOW));
        assertEquals(NOW + Term.DAY, mute.expires);
        assertEquals("New", mute.targetName);
        assertEquals(before, Ladder.defaults().next(d.past(b), NOW), "лестница продолжается");
        assertEquals(b, given.by, "свои наказания модератор по-прежнему может снять");
        assertEquals(other, given.target);
    }

    @Test
    void oldNameFindsThePunishmentThatMoved() {
        HelmData.Punishment ban = HelmDataTest.p(d, a, Kind.BAN, NOW, NOW + Term.DAY);
        assertNull(PlayerCarry.active(d, b, Kind.BAN, NOW), "до переноса это разные люди");
        move();
        assertNull(d.active(a, Kind.BAN, NOW));
        assertSame(ban, PlayerCarry.active(d, a, Kind.BAN, NOW));
        assertNull(PlayerCarry.active(d, a, Kind.MUTE, NOW));
        assertNull(PlayerCarry.active(d, a, Kind.BAN, NOW + 2 * Term.DAY), "срок вышел");
        PlayerCarry.move(d, b, other, "Third", "Dev", NOW);
        assertSame(ban, PlayerCarry.active(d, a, Kind.BAN, NOW), "второй переезд не теряет след");
    }

    @Test
    void onePersonUnderAllUuids() {
        assertEquals(List.of(a), PlayerCarry.all(d, a), "без переноса только он сам");
        move();
        PlayerCarry.move(d, b, other, "Third", "Dev", NOW);
        for (UUID id : List.of(a, b, other)) {
            assertEquals(other, PlayerCarry.current(d, id));
            assertEquals(other, PlayerCarry.all(d, id).get(0), "нынешний первым");
            assertEquals(java.util.Set.of(a, b, other), java.util.Set.copyOf(PlayerCarry.all(d, id)));
        }
        HelmData.Punishment mute = HelmDataTest.p(d, other, Kind.MUTE, NOW, NOW + Term.HOUR);
        assertSame(mute, PlayerCarry.active(d, a, Kind.MUTE, NOW), "новое заглушение видно и под самым старым UUID");
        HelmData.Punishment own = HelmDataTest.p(d, a, Kind.MUTE, NOW, NOW + Term.DAY);
        assertSame(own, PlayerCarry.active(d, a, Kind.MUTE, NOW), "своя запись главнее");
        assertSame(mute, PlayerCarry.active(d, b, Kind.MUTE, NOW));
        PlayerCarry.move(d, other, a, "Old", "Dev", NOW);
        assertEquals(a, PlayerCarry.current(d, other), "вернулся на первый UUID");
        assertEquals(a, PlayerCarry.current(d, a));
    }

    @Test
    void strictestOfTwoActiveStays() {
        HelmData.Punishment forever = HelmDataTest.p(d, a, Kind.BAN, NOW - Term.DAY, 0);
        HelmData.Punishment day = HelmDataTest.p(d, b, Kind.BAN, NOW - Term.HOUR, NOW + Term.DAY);
        HelmData.Punishment shortMute = HelmDataTest.p(d, a, Kind.MUTE, NOW, NOW + Term.HOUR);
        HelmData.Punishment longMute = HelmDataTest.p(d, b, Kind.MUTE, NOW, NOW + Term.DAY);
        move();
        assertSame(forever, d.active(b, Kind.BAN, NOW));
        assertEquals(0, forever.revoked);
        assertEquals(forever.id, day.replacedBy);
        assertSame(longMute, d.active(b, Kind.MUTE, NOW));
        assertEquals(longMute.id, shortMute.replacedBy);
        assertEquals("Dev", shortMute.revokedBy);
    }

    @Test
    void roleNotesReportsMail() {
        d.moderators.put(a, "Old");
        HelmData.Note n = new HelmData.Note();
        n.target = a;
        n.by = other;
        d.notes.add(n);
        HelmData.Report r = new HelmData.Report();
        r.from = a;
        r.fromName = "Old";
        r.target = other;
        r.targetName = "Other";
        r.takenBy = a;
        d.reports.add(r);
        d.mail.put(a, new ArrayList<>(List.of("warn|1")));
        d.mail.put(b, new ArrayList<>(List.of("warn|0")));
        PlayerCarry.Trace t = PlayerCarry.trace(d, a);
        assertTrue(t.moderator() && t.notes() == 1 && t.reports() == 1 && t.given() == 1);
        move();
        assertEquals(Map.of(b, "New"), d.moderators);
        assertEquals(b, n.target);
        assertEquals(other, n.by);
        assertEquals(b, r.from);
        assertEquals("New", r.fromName);
        assertEquals("Other", r.targetName);
        assertEquals(b, r.takenBy);
        assertEquals(List.of("warn|0", "warn|1"), d.mail.get(b));
        assertTrue(PlayerCarry.trace(d, a).empty(), "у старого пусто");
    }

    @Test
    void infoMerges() {
        HelmData.PlayerInfo x = d.player(a, "Old"), y = d.player(b, "New");
        x.firstSeen = 100;
        x.lastSeen = 500;
        x.played = 50 * Term.HOUR;
        x.rules = "v2";
        x.rulesAt = 400;
        x.kits.putAll(Map.of("start", 300L, "food", 450L));
        x.lastReport = 480;
        y.firstSeen = 600;
        y.lastSeen = 700;
        y.played = Term.HOUR;
        y.rules = "v1";
        y.rulesAt = 200;
        y.kits.put("food", 650L);
        y.lastPos = HelmData.Spot.of("minecraft:overworld", 1, 2, 3);
        x.lastPos = HelmData.Spot.of("minecraft:the_nether", 4, 5, 6);
        move();
        assertNull(d.players.get(a));
        assertSame(y, d.players.get(b));
        assertEquals("New", y.name);
        assertEquals(100, y.firstSeen);
        assertEquals(700, y.lastSeen);
        assertEquals("v2", y.rules);
        assertEquals(50 * Term.HOUR, y.playedBefore, "не новичок и без переноса статистики игры");
        assertEquals(Map.of("start", 300L, "food", 650L), y.kits, "пауза набора не сбрасывается");
        assertEquals(480, y.lastReport);
        assertEquals(1, y.lastPos.x);
    }

    @Test
    void unknownNameKeepsOldLabels() {
        d.player(a, "Old");
        HelmData.Punishment warn = HelmDataTest.p(d, a, Kind.WARN, NOW, 0);
        warn.targetName = "Old";
        PlayerCarry.move(d, a, b, "", "Dev", NOW);
        assertEquals("Old", d.name(b));
        assertEquals("Old", warn.targetName);
    }

    @Test
    void repeatAndChainOfMoves() {
        HelmDataTest.p(d, a, Kind.WARN, NOW, 0);
        move();
        String once = new com.google.gson.Gson().toJson(d);
        move();
        assertEquals(once, new com.google.gson.Gson().toJson(d), "повтор ничего не меняет");
        PlayerCarry.move(d, b, other, "Third", "Dev", NOW);
        assertEquals(java.util.Set.of(a, b), java.util.Set.copyOf(PlayerCarry.before(d, other)));
        assertTrue(PlayerCarry.before(d, b).isEmpty());
        PlayerCarry.move(d, other, a, "Old", "Dev", NOW);
        assertEquals(java.util.Set.of(b, other), java.util.Set.copyOf(PlayerCarry.before(d, a)), "вернулся на прежний UUID");
        assertFalse(d.moved.containsKey(a));
        assertEquals(1, d.history(a).size());
    }
}
