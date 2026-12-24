package works.repka.ryshelm.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** До принятия правил из команд семьи свободны только сами правила и выход: «Места» карты и наборы живут под тем же /rys. */
class RulesFreeTest {
    @Test
    void rulesAndLeavingAreFree() {
        for (String c : new String[] {"rys rules", "/rys rules accept", "rys admin kickme", "kickme", "help", "list", "minecraft:list", "RULES"})
            assertTrue(Chat.rulesFree(c), c);
    }

    @Test
    void otherFamilyCommandsWait() {
        for (String c : new String[] {"rys", "rys place home", "/rys place rtp", "rys kit start", "rys afk", "rys admin open", "rys admin", "rys place rules", "home", "tpa Beta"})
            assertFalse(Chat.rulesFree(c), c);
    }
}
