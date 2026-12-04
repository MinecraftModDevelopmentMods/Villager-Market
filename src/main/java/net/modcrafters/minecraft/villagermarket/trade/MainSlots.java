package net.modcrafters.minecraft.villagermarket.trade;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class MainSlots {
    private MainSlots() {
    }

    public static int count(Inventory inventory, ItemStack cost) {
        int have = 0;
        for (ItemStack stack : of(inventory)) {
            if (ItemStack.isSameItemSameComponents(stack, cost)) {
                have += stack.getCount();
            }
        }
        return have;
    }

    public static int affordableUses(Inventory inventory, ItemStack costA, ItemStack costB, int usesLeft) {
        boolean shared = !costB.isEmpty() && ItemStack.isSameItemSameComponents(costA, costB);
        boolean separate = !costB.isEmpty() && !shared;
        int perA = costA.getCount() + (shared ? costB.getCount() : 0);
        return TradeMath.affordableUses(count(inventory, costA), perA,
                separate ? count(inventory, costB) : 0, costB.getCount(), separate, usesLeft);
    }

    public static Iterable<ItemStack> of(Inventory inventory) {
        //? if >=26.1 {
        return inventory.getNonEquipmentItems();
        //?} else
        //return inventory.items;
    }
}
