package net.modcrafters.minecraft.villagermarket;

final class TradeMath {
    private TradeMath() {}

    static int uses(int haveA, int perA, int haveB, int perB, boolean shared, int remaining) {
        if (perA <= 0 || perB < 0 || remaining <= 0) return 0;
        int count = Math.max(0, haveA) / (shared ? perA + perB : perA);
        if (!shared && perB > 0) count = Math.min(count, Math.max(0, haveB) / perB);
        return Math.min(count, remaining);
    }
}
