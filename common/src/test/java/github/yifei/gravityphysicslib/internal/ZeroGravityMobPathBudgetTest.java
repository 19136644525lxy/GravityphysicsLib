package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityMobPathBudgetTest {
    @Test
    void sharedSearchAllowanceIsBoundedAndRenewsOnlyOnTheNextTick() {
        ZeroGravityMobPathBudget budget = new ZeroGravityMobPathBudget();
        assertFalse(budget.tryAcquireSearch(), "no search may be reserved before the server tick starts");
        budget.beginTick();
        for (int search = 0; search < ZeroGravityMobPathBudget.MAX_SEARCHES_PER_TICK; search++) {
            assertTrue(budget.tryAcquireSearch(), "reservation " + search + " fits this tick's allowance");
        }
        assertFalse(budget.tryAcquireSearch(), "the per-tick cap cannot be exceeded");
        assertFalse(budget.tryAcquireSearch(), "rejected requests do not create extra allowance");

        budget.beginTick();
        assertTrue(budget.tryAcquireSearch(), "a new tick restores the shared allowance");
    }

    @Test
    void sameTargetPlanStaysFreshForTheRefreshWindowEvenWhileItMoves() {
        assertFalse(ZeroGravityMobPathBudget.isPlanFresh(false, 0),
                "a missing plan or a different owner/target needs an immediate search");
        assertTrue(ZeroGravityMobPathBudget.isPlanFresh(true, 0));
        assertTrue(ZeroGravityMobPathBudget.isPlanFresh(true, ZeroGravityMobPathBudget.REFRESH_TICKS - 1));
        assertFalse(ZeroGravityMobPathBudget.isPlanFresh(true, ZeroGravityMobPathBudget.REFRESH_TICKS),
                "the plan expires after ten ticks");
        assertFalse(ZeroGravityMobPathBudget.isPlanFresh(true, -1),
                "a negative age is not a reusable plan");
    }
}
