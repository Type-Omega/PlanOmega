package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.typeomega.planomega.ui.card.CardRateMath;
import org.junit.jupiter.api.Test;

class TotalsAndCardRateTest {

    @Test
    void parallelThroughputScalesCardCraftsPerSecond() {
        final double ops = CardRateMath.effectiveMachines(false, null, 1.0, false, 1);
        // 50 ticks = 2.5s per craft; 16 parallels = 16 / 2.5 = 6.4 crafts/s
        final double cps = CardRateMath.craftsPerSecond(ops, 50.0, 16, false);
        assertEquals(6.4, cps, 1e-6);

        // Power nodes ignore throughputFactor and run 1x per machine
        assertEquals(1.0, CardRateMath.craftsPerSecond(1.0, 20.0, 16, true), 1e-6);
    }

    @Test
    void stalledMachineZeroesFallbackOperationsEvenBeforeSolverRuns() {
        assertEquals(0.0, CardRateMath.effectiveMachines(false, "TIER", null, true, 4));
        assertEquals(0.0, CardRateMath.effectiveMachines(false, "HEAT", 2.0, true, 4));
        assertEquals(4.0, CardRateMath.effectiveMachines(false, null, null, true, 4));
    }

    @Test
    void euInAndEuOutAreSeparatedBetweenConsumersAndGenerators() {
        assertEquals(240.0, CardRateMath.euIn(120L, 2.0), 1e-6);
        assertEquals(0.0, CardRateMath.euIn(0L, 2.0), 1e-6);
        assertEquals(1024.0, CardRateMath.euOut(512L, 0.0, 2.0), 1e-6);
        assertEquals(1536.0, CardRateMath.euOut(0L, 512.0, 3.0), 1e-6);
    }
}
