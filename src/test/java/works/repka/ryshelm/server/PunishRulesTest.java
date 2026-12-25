package works.repka.ryshelm.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import works.repka.ryshelm.data.HelmData;
import works.repka.ryshelm.logic.Kind;
import works.repka.ryshelm.logic.Term;

/** Короткое наказание не заменяет чужое более строгое (24.12): иначе «бан на минуту» снимал вечный бан оператора. */
class PunishRulesTest {
    static final long NOW = 1_800_000_000_000L;
    final UUID op = UUID.randomUUID(), mod = UUID.randomUUID(), player = UUID.randomUUID();

    HelmData with(Kind kind, UUID by, long expires) {
        HelmData d = new HelmData();
        HelmData.Punishment p = new HelmData.Punishment();
        p.id = d.id();
        p.kind = kind;
        p.target = player;
        p.by = by;
        p.created = NOW - Term.HOUR;
        p.expires = expires;
        d.punishments.add(p);
        return d;
    }

    @Test
    void shorterDoesNotReplaceSomeoneElses() {
        HelmData ban = with(Kind.BAN, op, 0);
        assertTrue(Punish.softens(ban, mod, player, Kind.BAN, NOW + Term.MINUTE, NOW), "минута вместо вечного");
        assertFalse(Punish.softens(ban, mod, player, Kind.BAN, 0, NOW), "вечный вместо вечного");
        assertFalse(Punish.softens(ban, mod, player, Kind.MUTE, NOW + Term.MINUTE, NOW), "другой вид не мешает");
        HelmData mute = with(Kind.MUTE, op, NOW + 7 * Term.DAY);
        assertTrue(Punish.softens(mute, mod, player, Kind.MUTE, NOW + Term.HOUR, NOW));
        assertFalse(Punish.softens(mute, mod, player, Kind.MUTE, NOW + 8 * Term.DAY, NOW), "длиннее можно");
        assertTrue(Punish.softens(with(Kind.MUTE, null, NOW + Term.DAY), mod, player, Kind.MUTE, NOW + Term.HOUR, NOW), "данное консолью тоже чужое");
    }

    /** Модератор продлил чужой мут: теперь действует его наказание, но чужой срок под ним остаётся в силе. */
    @Test
    void extendingSomeoneElsesDoesNotMakeItOwn() {
        HelmData d = with(Kind.MUTE, op, NOW + 7 * Term.DAY);
        HelmData.Punishment longer = extend(d, NOW + 8 * Term.DAY, NOW);
        assertTrue(Punish.overOthers(d, mod, longer, NOW + 1), "снять продлённое чужое нельзя");
        assertTrue(Punish.softens(d, mod, player, Kind.MUTE, NOW + Term.HOUR, NOW + 1), "и укоротить ниже чужого срока");
        assertFalse(Punish.softens(d, mod, player, Kind.MUTE, NOW + 7 * Term.DAY, NOW + 1), "до чужого срока можно");
        assertFalse(Punish.overOthers(d, mod, longer, NOW + 7 * Term.DAY + 1), "чужой срок вышел, дальше своё");
        HelmData.Punishment again = extend(d, NOW + 9 * Term.DAY, NOW + 5);
        assertTrue(Punish.overOthers(d, mod, again, NOW + 6), "и через два продления");
    }

    @Test
    void liftedByOperatorDoesNotHold() {
        HelmData d = with(Kind.MUTE, op, NOW + 7 * Term.DAY);
        d.punishments.get(0).revoked = NOW;
        HelmData.Punishment own = add(d, NOW + Term.DAY, NOW + 100);
        assertFalse(Punish.overOthers(d, mod, own, NOW + 101), "снятое раньше новому не мешает");
    }

    /** Снятое и выданное новое в одну миллисекунду: это не замена. Замена с номером держит, у старых записей номера нет. */
    @Test
    void liftedInTheSameMillisecondIsNotReplaced() {
        HelmData d = with(Kind.MUTE, op, NOW + 7 * Term.DAY);
        HelmData.Punishment theirs = d.punishments.get(0);
        theirs.revoked = NOW;
        HelmData.Punishment own = add(d, NOW + Term.DAY, NOW);
        assertTrue(Punish.overOthers(d, mod, own, NOW + 1), "старая запись: связь по времени");
        theirs.replacedBy = HelmData.LIFTED;
        assertFalse(Punish.overOthers(d, mod, own, NOW + 1), "снято");
        assertFalse(Punish.softens(d, mod, player, Kind.MUTE, NOW + Term.HOUR, NOW + 1), "свой можно укоротить");
        theirs.replacedBy = own.id;
        assertTrue(Punish.overOthers(d, mod, own, NOW + 1), "заменено");
    }

    HelmData.Punishment extend(HelmData d, long expires, long at) {
        d.punishments.get(d.punishments.size() - 1).revoked = at;
        return add(d, expires, at);
    }

    HelmData.Punishment add(HelmData d, long expires, long at) {
        HelmData.Punishment p = new HelmData.Punishment();
        p.id = d.id();
        p.kind = Kind.MUTE;
        p.target = player;
        p.by = mod;
        p.created = at;
        p.expires = expires;
        d.punishments.add(p);
        return p;
    }

    @Test
    void ownAndExpiredCanBeReplaced() {
        assertFalse(Punish.softens(with(Kind.MUTE, mod, NOW + Term.DAY), mod, player, Kind.MUTE, NOW + Term.HOUR, NOW), "своё укоротить можно");
        assertFalse(Punish.softens(with(Kind.MUTE, op, NOW - 1), mod, player, Kind.MUTE, NOW + Term.HOUR, NOW), "истёкшее не мешает");
        assertFalse(Punish.softens(new HelmData(), mod, player, Kind.MUTE, NOW + Term.HOUR, NOW));
    }
}
