package net.modcrafters.minecraft.villagermarket.trade;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StoredOrbsTest {
    @Test void saveReloadAndCollectOnce() {
        StoredOrbs bank = new StoredOrbs();
        bank.load(new int[0]);
        assertEquals(0, bank.size());
        bank.add(5);
        bank.add(3);
        bank.add(5);
        StoredOrbs copy = new StoredOrbs();
        copy.load(bank.save());
        assertEquals(3, copy.size());
        List<Integer> paid = new ArrayList<>();
        copy.release(paid::add);
        copy.release(paid::add);
        assertEquals(List.of(3, 5, 5), paid.stream().sorted().toList());
        assertEquals(0, copy.size());
    }

    @Test void failedSpawnsRemainCollectible() {
        StoredOrbs bank = new StoredOrbs();
        bank.add(4);
        bank.add(6);
        bank.release(value -> value == 4);
        assertArrayEquals(new int[]{6, 1}, bank.save());
    }

    @Test void largePayoutPreservesPoints() {
        StoredOrbs bank = new StoredOrbs();
        bank.load(new int[]{3, 70000, 9, 30000});
        assertEquals(100000, bank.size());
        List<Integer> paid = new ArrayList<>();
        bank.release(paid::add);
        assertTrue(paid.size() < 260);
        assertEquals(480000, paid.stream().mapToInt(Integer::intValue).sum());
        assertTrue(paid.stream().allMatch(value -> value > 0 && value <= Short.MAX_VALUE));
    }
}
