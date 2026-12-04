package net.modcrafters.minecraft.villagermarket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import java.lang.reflect.Method;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.Blocks;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import static net.modcrafters.minecraft.villagermarket.UpgradeScenario.*;

final class MarketChecks {
    private static int stage;

    @SideOnly(Side.CLIENT)
    static boolean click(Minecraft mc) throws Exception {
        if (!(mc.currentScreen instanceof MarketScreen)) return false;
        MarketScreen screen = (MarketScreen) mc.currentScreen;
        MarketContainer menu = (MarketContainer) mc.player.openContainer;
        if (menu.offers.isEmpty()) return false;
        MarketOffer row = menu.offers.get(0);
        check(row.group.equals("name:Ada"), "custom group");
        // The scenario jar is reobfuscated independently of the screen subclass.
        Method click = ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_73864_a",
                void.class, int.class, int.class, int.class);
        int x = screen.getGuiLeft(), y = screen.getGuiTop();
        if (stage == 0 && row.affordable(mc.player.inventory) == 4) {
            click.invoke(screen, x + 20, y + 45, 0);
            click.invoke(screen, x + 20, y + 160, 0);
            click.invoke(screen, x + 110, y + 25, 0);
            stage++;
        } else if (stage == 1) {
            click.invoke(screen, x + 175, y + 160, 0);
            stage++;
        } else if (stage == 2 && row.recipe.getToolUses() == 1 && row.affordable(mc.player.inventory) == 3) {
            click.invoke(screen, x + 220, y + 160, 0);
            stage++;
        }
        return row.recipe.getToolUses() == 4 && mc.player.inventory.mainInventory.stream()
                .anyMatch(s -> s.getItem() == Items.APPLE && s.getCount() == 4);
    }

    static void purchase(EntityPlayerMP player, EntityVillager trader) {
        MarketContainer menu = new MarketContainer(player.world, POS);
        player.openContainer = menu;
        check(menu.scan(player).get(0).group.equals("name:Ada"), "custom group");
        check(menu.buy(player, trader.getEntityId(), 0, 1) == 1, "single");
        check(menu.buy(player, trader.getEntityId(), 0, 100) == 3, "bulk");
    }

    // Run on a separate throwaway copy. These checks deliberately change the inventory and world.
    static void rules(EntityPlayerMP player, EntityVillager trader) throws Exception {
        WorldServer world = player.getServerWorld();
        MarketContainer menu = new MarketContainer(world, POS);
        int id = trader.getEntityId();
        check(menu.buy(player, id, 0, 1) == 0, "closed menu");
        player.openContainer = menu;
        check(menu.scan(player).size() == 1 && menu.buy(player, id, -1, 1) == 0
                && menu.buy(player, id, 1, 1) == 0 && menu.buy(player, id, 0, -1) == 0, "invalid request");
        Chunk chunk = world.getChunkFromBlockCoords(POS);
        chunk.removeEntity(trader);
        check(menu.scan(player).isEmpty() && menu.buy(player, id, 0, 1) == 0, "removed from chunk");
        chunk.addEntity(trader);
        world.getChunkFromBlockCoords(POS.east(40));
        trader.setPosition(48.5, 100, 8.5);
        world.updateEntityWithOptionalForce(trader, false);
        check(menu.scan(player).isEmpty() && menu.buy(player, id, 0, 1) == 0, "moved outside fallback");
        Village village = new Village(world);
        village.addVillageDoorInfo(new VillageDoorInfo(POS.east(20), EnumFacing.NORTH, 0));
        world.getVillageCollection().getVillageList().add(village);
        check(world.getVillageCollection().getNearestVillage(POS, 16) == village, "village lookup");
        check(world.isBlockLoaded(trader.getPosition()), "destination unloaded " + trader.getPosition());
        check(trader.isEntityAlive(), "trader dead");
        check(menu.scan(player).size() == 1, "village center and radius " + village.getCenter()
                + " r=" + village.getVillageRadius() + " trader=" + trader + " rows=" + menu.scan(player).size());
        world.getVillageCollection().getVillageList().remove(village);
        trader.setPosition(12.5, 100, 8.5);
        world.updateEntityWithOptionalForce(trader, false);
        player.setPosition(18, 100, 8);
        check(!player.openContainer.canInteractWith(player) && menu.buy(player, id, 0, 1) == 0, "player range");
        player.setPosition(8.5, 100, 10.5);

        ItemStack cost = new ItemStack(Blocks.WOOL, 2, 4).setStackDisplayName("Payment");
        MerchantRecipeList list = new MerchantRecipeList();
        list.add(new MerchantRecipe(cost, cost.copy(), new ItemStack(Items.APPLE), 0, 2));
        NBTTagCompound tag = trader.writeToNBT(new NBTTagCompound());
        tag.setTag("Offers", list.getRecipiesAsTags());
        trader.readFromNBT(tag);
        player.inventory.clear();
        player.inventory.offHandInventory.set(0, cost.copy());
        player.inventory.mainInventory.set(0, new ItemStack(Blocks.WOOL, 16, 4));
        player.inventory.mainInventory.set(1, new ItemStack(Blocks.WOOL, 16, 5).setStackDisplayName("Payment"));
        player.inventory.mainInventory.set(2, cost.copy());
        check(menu.buy(player, id, 0, 1) == 0, "metadata, NBT, offhand and shared cost");
        for (int i = 3; i < 36; i++) player.inventory.mainInventory.set(i, new ItemStack(Blocks.STONE, 64));
        player.inventory.mainInventory.get(2).setCount(13);
        EntityXPOrb existing = new EntityXPOrb(world, trader.posX, trader.posY, trader.posZ, 1);
        world.spawnEntity(existing);
        check(menu.buy(player, id, 0, Integer.MAX_VALUE) == 2, "stock cap");
        check(player.inventory.mainInventory.get(2).getCount() == 5 && menu.buy(player, id, 0, 1) == 0, "locked");
        AxisAlignedBB area = new AxisAlignedBB(POS).grow(10);
        check(world.getEntitiesWithinAABB(EntityItem.class, area).stream().filter(e -> e.getItem().getItem() == Items.APPLE)
                .mapToInt(e -> e.getItem().getCount()).sum() == 2, "overflow");
        check(existing.posX == trader.posX && world.getEntitiesWithinAABB(EntityXPOrb.class, area).stream()
                .filter(e -> e.posX == player.posX && e.posZ == player.posZ).count() == 2, "native XP");
        Method update = ObfuscationReflectionHelper.findMethod(EntityVillager.class, "func_70619_bc", void.class);
        for (int i = 0; i < 41; i++) update.invoke(trader);
        check(!trader.getRecipes(player).get(0).isRecipeDisabled(), "native restock");
        world.setBlockToAir(POS);
        check(!player.openContainer.canInteractWith(player) && menu.buy(player, id, 0, 1) == 0, "market removed");
    }
}
