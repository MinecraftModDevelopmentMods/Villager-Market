package net.modcrafters.minecraft.villagermarket.trade;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntPredicate;

// Also compiled by the standalone Java 8 build. Store one pair per denomination, not per trade.
public final class StoredOrbs {
    private final Map<Integer, Integer> counts = new HashMap<>();
    private int size;

    public int size() {
        return size;
    }

    public boolean add(int value) {
        if (value <= 0 || size == Integer.MAX_VALUE) return false;
        counts.merge(value, 1, Integer::sum);
        size++;
        return true;
    }

    public int[] save() {
        int[] pairs = new int[counts.size() * 2];
        int i = 0;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            pairs[i++] = entry.getKey();
            pairs[i++] = entry.getValue();
        }
        return pairs;
    }

    public void load(int[] pairs) {
        counts.clear();
        size = 0;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            int value = pairs[i], count = pairs[i + 1];
            if (value > 0 && count > 0 && count <= Integer.MAX_VALUE - size) {
                counts.merge(value, count, Integer::sum);
                size += count;
            }
        }
    }

    public void release(IntPredicate spawn) {
        // Large unattended farms must not create thousands of entities in one tick.
        // Group equal orbs while keeping their full XP within the legacy signed short.
        int batch = 1 + (size - 1) / 256;
        int[] pending = save();
        counts.clear();
        size = 0;
        for (int i = 0; i < pending.length; i += 2) {
            int value = pending[i], left = pending[i + 1];
            int limit = Math.max(1, Math.min(batch, Short.MAX_VALUE / value));
            while (left > 0) {
                int n = Math.min(limit, left);
                if (!spawn.test(value * n)) {
                    counts.merge(value, left, Integer::sum);
                    size += left;
                    break;
                }
                left -= n;
            }
        }
    }
}
