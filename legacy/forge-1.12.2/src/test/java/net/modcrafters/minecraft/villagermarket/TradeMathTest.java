package net.modcrafters.minecraft.villagermarket;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMathTest {
    @Test void combinesIdenticalCosts() {
        assertEquals(1, TradeMath.uses(9, 2, 9, 3, true, 8));
        assertEquals(0, TradeMath.uses(4, 2, 4, 3, true, 8));
    }

    @Test void capsByStockAndSecondPayment() {
        assertEquals(2, TradeMath.uses(64, 1, 4, 2, false, 8));
        assertEquals(3, TradeMath.uses(64, 1, 0, 0, false, 3));
    }

    @Test void rejectsLockedOrInvalidOffers() {
        assertEquals(0, TradeMath.uses(64, 1, 0, 0, false, 0));
        assertEquals(0, TradeMath.uses(64, 0, 0, 0, false, 8));
    }
}
