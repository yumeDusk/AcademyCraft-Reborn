package org.academy.internal.server.ability;

import org.academy.api.common.damage.DamageComposition;
import org.academy.internal.common.ability.electromaster.skills.lv5.ForcedEvolution.Phase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForcedEvolutionTest {
    @Test
    void onlyOnePhaseAppliesAndOnlyFixedDamageIsBoosted() {
        assertEquals(Phase.OFF, Phase.at(-1));
        assertEquals(Phase.SASH, Phase.at(0));
        assertEquals(Phase.SASH, Phase.at(239));
        assertEquals(Phase.WING, Phase.at(240));
        assertEquals(Phase.WING, Phase.at(439));
        assertEquals(Phase.ABYSS, Phase.at(440));
        assertEquals(Phase.ABYSS, Phase.at(599));
        assertEquals(Phase.OFF, Phase.at(600));
        assertEquals(40, DamageComposition.scaleFixedPart(25, 5, Phase.ABYSS.damage));
        assertEquals(21, 14 * Phase.ABYSS.range);
        assertEquals(9, 6 * Phase.ABYSS.range);
        assertEquals(3, 2 * Phase.ABYSS.range);
    }

    @Test
    void ironSandRampsWithoutCompounding() {
        assertEquals(1, Phase.SASH.capacity(0));
        assertEquals(1.125f, Phase.SASH.capacity(10));
        assertEquals(1.25f, Phase.SASH.capacity(239));
        assertEquals(1.25f, Phase.WING.capacity(240));
        assertEquals(1.5f, Phase.WING.capacity(260));
        assertEquals(1.5f, Phase.ABYSS.capacity(440));
        assertEquals(2, Phase.ABYSS.capacity(460));
        assertEquals(1.5f, Phase.SASH.recovery(20));
        assertEquals(2, Phase.WING.recovery(260));
        assertEquals(3, Phase.ABYSS.recovery(460));
        assertEquals(1, Phase.at(600).recovery(600));
    }

    @Test
    void intrinsicCapIsAPriceNotAnAbsorptionLimit() {
        var hit = IronSandResourceManager.guardHit(100, -1_000_000, 1000, 1, 200, 0);
        assertTrue(hit.fullyAbsorbed());
        assertEquals(100, hit.health());
        assertEquals(60, hit.cost());
        assertEquals(9, IronSandResourceManager.guardHit(100, 90, 500, .9, 200, 0).cost());
        var shortage = IronSandResourceManager.guardHit(100, 0, 25, 1, 200, 0);
        assertFalse(shortage.fullyAbsorbed());
        assertEquals(25, shortage.health());
        assertEquals(25, shortage.cost());
        assertFalse(IronSandResourceManager.guardHit(100, 0, 0, 1, 200, 0).fullyAbsorbed());
        assertFalse(IronSandResourceManager.guardHit(100, 0, 0, 1, 0, 0).fullyAbsorbed());
    }

    @Test
    void onlyCommittedPaymentsOfTheSameHitReduceItsRemainingPrice() {
        var first = IronSandResourceManager.guardHit(100, 60, 60, 1, 200, 0);
        var second = IronSandResourceManager.guardHit(100, 60, 20, 1, 200, first.cost());
        assertEquals(40, first.cost());
        assertEquals(20, second.cost());
        assertTrue(second.fullyAbsorbed());
        var covered = IronSandResourceManager.guardHit(100, 0, 0, 1, 200, first.cost() + second.cost());
        assertEquals(0, covered.cost());
        assertTrue(covered.fullyAbsorbed());
        var independent = IronSandResourceManager.guardHit(100, 60, 20, 1, 200, 0);
        assertFalse(independent.fullyAbsorbed());
        assertEquals(80, independent.health());
    }
}
