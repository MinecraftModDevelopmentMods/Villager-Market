package net.modcrafters.minecraft.villagermarket;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.village.Village;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class MarketSearch {
    private MarketSearch() {}

    static AxisAlignedBB villageBounds(World world, BlockPos pos) {
        Village village = world.getVillageCollection().getNearestVillage(pos, 16);
        BlockPos center = village == null ? pos : village.getCenter();
        int r = village == null ? 16 : village.getVillageRadius();
        return new AxisAlignedBB(center.add(-r, -r, -r), center.add(r, r, r));
    }

    static List<MarketOffer> offers(World world, BlockPos pos, boolean stall, EntityPlayer customer) {
        return offers(world, pos, stall, customer, null);
    }

    static List<MarketOffer> offers(World world, BlockPos pos, boolean stall, EntityPlayer customer,
            java.util.UUID occupant) {
        AxisAlignedBB area = stall ? new AxisAlignedBB(pos.up(), pos.add(1, 4, 1)) : villageBounds(world, pos);
        List<EntityVillager> candidates = world.getEntitiesWithinAABB(EntityVillager.class, area,
                v -> v != null && v.isEntityAlive() && world.isBlockLoaded(v.getPosition())
                        && (!stall || inColumn(pos, v) && (occupant == null || occupant.equals(v.getUniqueID()))));
        if (stall) {
            candidates.sort(Comparator.comparingInt((EntityVillager v) -> MathHelper.floor(v.posY))
                    .thenComparingDouble(v -> v.getDistanceSq(pos.getX() + .5, v.posY, pos.getZ() + .5))
                    .thenComparing(EntityVillager::getUniqueID));
        }
        List<MarketOffer> rows = new ArrayList<>();
        for (EntityVillager v : candidates) {
            MerchantRecipeList recipes = v.getRecipes(customer);
            if (recipes == null || recipes.isEmpty()) continue;
            String group = v.hasCustomName() && !v.getCustomNameTag().trim().isEmpty()
                    ? "name:" + v.getCustomNameTag() : v.getProfessionForge().getRegistryName().toString();
            for (int i = 0; i < recipes.size(); i++) {
                rows.add(new MarketOffer(v.getEntityId(), i, group, recipes.get(i)));
            }
            // Pick the occupant before considering price, stock or the armed trade.
            if (stall) break;
        }
        return rows;
    }

    private static boolean inColumn(BlockPos pos, EntityVillager v) {
        int height = MathHelper.floor(v.posY) - pos.getY();
        return height >= 1 && height <= 3 && MathHelper.floor(v.posX) == pos.getX()
                && MathHelper.floor(v.posZ) == pos.getZ();
    }

    static void complete(EntityVillager villager, MerchantRecipe recipe, java.util.function.Consumer<EntityXPOrb> reward) {
        AxisAlignedBB area = villager.getEntityBoundingBox().grow(1);
        List<EntityXPOrb> before = villager.world.getEntitiesWithinAABB(EntityXPOrb.class, area);
        villager.useRecipe(recipe);
        for (EntityXPOrb orb : villager.world.getEntitiesWithinAABB(EntityXPOrb.class, area)) {
            if (!before.contains(orb)) reward.accept(orb);
        }
    }
}
