package net.modcrafters.minecraft.villagermarket;

import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

public final class MarketContainer extends Container {
    private final World world;
    private final BlockPos pos;
    List<MarketOffer> offers = new ArrayList<>();

    MarketContainer(World world, BlockPos pos) {
        this.world = world;
        this.pos = pos;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player.world == world && world.isBlockLoaded(pos)
                && world.getBlockState(pos).getBlock() == VillagerMarket.MARKET
                && player.getDistanceSq(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64;
    }

    List<MarketOffer> scan(EntityPlayer player) {
        return MarketSearch.offers(world, pos, false, player);
    }

    int buy(EntityPlayerMP player, int id, int index, int requested) {
        if (player.openContainer != this || !canInteractWith(player) || requested <= 0) return 0;
        if (!(world.getEntityByID(id) instanceof EntityVillager)) return 0;
        EntityVillager villager = (EntityVillager) world.getEntityByID(id);
        if (!villager.isEntityAlive() || !world.isBlockLoaded(villager.getPosition())
                || world.getEntitiesWithinAABB(EntityVillager.class, MarketSearch.villageBounds(world, pos), v -> v == villager).isEmpty()) return 0;
        MerchantRecipeList recipes = villager.getRecipes(player);
        if (recipes == null || index < 0 || index >= recipes.size()) return 0;
        MerchantRecipe recipe = recipes.get(index);
        MarketOffer live = new MarketOffer(id, index, "", recipe);
        int uses = Math.min(requested, live.affordable(player.inventory));
        for (int i = 0; i < uses; i++) {
            spend(player.inventory, recipe.getItemToBuy());
            spend(player.inventory, recipe.getSecondItemToBuy());
            give(player, recipe.getItemToSell().copy());
            MarketSearch.complete(villager, recipe, orb -> orb.setPosition(player.posX, player.posY, player.posZ));
        }
        if (uses > 0) player.inventory.markDirty();
        return uses;
    }

    private static void spend(InventoryPlayer inventory, ItemStack cost) {
        int left = cost.getCount();
        for (ItemStack stack : inventory.mainInventory) {
            if (left == 0) break;
            if (!MarketOffer.same(stack, cost)) continue;
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
    }

    private static void give(EntityPlayerMP player, ItemStack result) {
        InventoryPlayer inventory = player.inventory;
        for (ItemStack stack : inventory.mainInventory) {
            if (!MarketOffer.same(stack, result)) continue;
            int room = Math.min(stack.getMaxStackSize(), inventory.getInventoryStackLimit()) - stack.getCount();
            if (room <= 0) continue;
            int transfer = Math.min(room, result.getCount());
            stack.grow(transfer);
            result.shrink(transfer);
            if (result.isEmpty()) return;
        }
        for (int i = 0; i < inventory.mainInventory.size(); i++) {
            if (inventory.mainInventory.get(i).isEmpty()) {
                int limit = Math.min(result.getMaxStackSize(), inventory.getInventoryStackLimit());
                inventory.mainInventory.set(i, result.splitStack(Math.min(limit, result.getCount())));
                if (result.isEmpty()) return;
            }
        }
        player.dropItem(result, false);
    }
}
