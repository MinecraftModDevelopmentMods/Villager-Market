package net.modcrafters.minecraft.villagermarket;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.village.MerchantRecipe;

final class MarketOffer {
    final int villager, index;
    final String group;
    final MerchantRecipe recipe;

    MarketOffer(int villager, int index, String group, MerchantRecipe recipe) {
        this.villager = villager;
        this.index = index;
        this.group = group;
        this.recipe = recipe;
    }

    MarketOffer(NBTTagCompound tag) {
        this(tag.getInteger("villager"), tag.getInteger("index"), tag.getString("group"),
                new MerchantRecipe(tag.getCompoundTag("recipe")));
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("villager", villager);
        tag.setInteger("index", index);
        tag.setString("group", group);
        tag.setTag("recipe", recipe.writeToTags());
        return tag;
    }

    int remaining() {
        return recipe.isRecipeDisabled() ? 0 : Math.max(0, recipe.getMaxTradeUses() - recipe.getToolUses());
    }

    static boolean same(ItemStack a, ItemStack b) {
        return !a.isEmpty() && !b.isEmpty() && a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b);
    }

    static int count(InventoryPlayer inventory, ItemStack cost) {
        int total = 0;
        for (ItemStack stack : inventory.mainInventory) {
            if (same(stack, cost)) total += stack.getCount();
        }
        return total;
    }

    int affordable(InventoryPlayer inventory) {
        ItemStack a = recipe.getItemToBuy();
        ItemStack b = recipe.getSecondItemToBuy();
        if (a.isEmpty() || recipe.getItemToSell().isEmpty()) return 0;
        boolean shared = same(a, b);
        return TradeMath.uses(count(inventory, a), a.getCount(), b.isEmpty() || shared ? 0 : count(inventory, b),
                b.getCount(), shared, remaining());
    }
}
