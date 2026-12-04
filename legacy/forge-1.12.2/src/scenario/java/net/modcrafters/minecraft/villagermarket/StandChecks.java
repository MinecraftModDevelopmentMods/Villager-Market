package net.modcrafters.minecraft.villagermarket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.village.MerchantTradeOffersEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

import java.lang.reflect.Method;
import java.util.Collections;

import static net.modcrafters.minecraft.villagermarket.UpgradeScenario.*;

final class StandChecks {
    private static final BlockPos STAND = POS.west();
    private static volatile int stage;
    private static boolean moved, returned;

    private static MerchantRecipe deal(int price) {
        return new MerchantRecipe(new ItemStack(Items.EMERALD, price), new ItemStack(Items.PAPER),
                new ItemStack(Items.APPLE), 0, 20);
    }

    private static EntityVillager merchant(WorldServer world, BlockPos feet, String name, MerchantRecipe... deals) {
        EntityVillager v = new EntityVillager(world, 0);
        v.setPosition(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
        v.setNoAI(true);
        v.enablePersistence();
        v.setCustomNameTag(name);
        check(world.spawnEntity(v), "spawn " + name);
        NBTTagCompound tag = v.writeToNBT(new NBTTagCompound());
        MerchantRecipeList recipes = new MerchantRecipeList();
        Collections.addAll(recipes, deals);
        tag.setTag("Offers", recipes.getRecipiesAsTags());
        v.readFromNBT(tag);
        return v;
    }

    private static AutomatonTile install(WorldServer world, BlockPos pos) {
        world.getChunkFromBlockCoords(pos);
        check(world.setBlockState(pos, VillagerMarket.AUTOMATON.getDefaultState()), "place machine");
        AutomatonTile tile = (AutomatonTile) world.getTileEntity(pos);
        check(tile != null && !tile.stall && !tile.similar && tile.armed == null, "machine defaults");
        return tile;
    }

    private static AutomatonContainer view(EntityPlayerMP player, AutomatonTile tile) {
        AutomatonContainer menu = new AutomatonContainer(player, tile);
        player.openContainer = menu;
        return menu;
    }

    static void place(EntityPlayerMP player) {
        WorldServer world = player.getServerWorld();
        InventoryCrafting grid = new InventoryCrafting(player.inventoryContainer, 2, 2);
        grid.setInventorySlotContents(0, new ItemStack(VillagerMarket.MARKET));
        grid.setInventorySlotContents(2, new ItemStack(Blocks.HOPPER));
        check(ItemStack.areItemStacksEqual(CraftingManager.findMatchingResult(grid, world),
                new ItemStack(VillagerMarket.AUTOMATON)), "market over hopper");
        AutomatonTile tile = install(world, STAND);
        AutomatonTile village = install(world, STAND.west());
        village.power = AutomatonTile.Power.POWERED;
        village.arm(deal(2));
        world.setBlockState(STAND.up(), Blocks.STONE.getDefaultState());
        merchant(world, STAND.up(2), "Bea", deal(2));
        check(!tile.stall && tile.offers().size() == 2, "Village includes Ada and Bea");
        if (world.getMinecraftServer().isDedicatedServer()) {
            AutomatonContainer menu = view(player, tile);
            menu.changes();
            for (int action : new int[]{AutomatonContainer.SIMILAR, AutomatonContainer.POWER, AutomatonContainer.MODE, AutomatonContainer.LOCK, 0}) {
                menu.act(player, menu.revision, action);
                check(menu.changes() != null, "control " + action);
            }
        } else {
            VillagerMarket.AUTOMATON.onBlockActivated(world, STAND, world.getBlockState(STAND), player,
                    EnumHand.MAIN_HAND, EnumFacing.UP, 0, 0, 0);
        }
    }

    @SideOnly(Side.CLIENT)
    static boolean click(Minecraft mc) throws Exception {
        if (!(mc.currentScreen instanceof AutomatonScreen)) return false;
        AutomatonScreen screen = (AutomatonScreen) mc.currentScreen;
        AutomatonContainer menu = (AutomatonContainer) mc.player.openContainer;
        if (menu.revision <= stage) return false;
        Method click = ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_73864_a", void.class,
                int.class, int.class, int.class);
        int x = screen.getGuiLeft(), y = screen.getGuiTop();
        if (stage == 0) {
            click.invoke(screen, x + 24, y + 54, 0); // Ada filter must not hide Bea in Stall.
            click.invoke(screen, x + 216, y + 116, 0);
        } else if (stage == 1) click.invoke(screen, x + 238, y + 116, 0);
        else if (stage == 2) click.invoke(screen, x + 190, y + 8, 0);
        else if (stage == 3) {
            check("Bea".equals(screen.title()), "stall title");
            click.invoke(screen, x + 164, y + 12, 0);
        } else if (stage == 4) {
            AutomatonTile clientTile = (AutomatonTile) mc.world.getTileEntity(STAND);
            EntityVillager bea = mc.world.getEntitiesWithinAABB(EntityVillager.class,
                    new AxisAlignedBB(STAND.up(2))).stream().filter(v -> "Bea".equals(v.getCustomNameTag())).findFirst().orElse(null);
            if (bea == null || !clientTile.holds(bea)) return false;
            click.invoke(screen, x + 20, y + 34, 0);
        } else if (stage == 5) {
            if (!"No villager above".equals(screen.title()) || mc.player.openContainer.getSlot(0).getStack().getCount() != 7) return false;
            check(menu.armed != null && menu.armed.hasSecondItemToBuy(), "empty stall retained selection");
            click.invoke(screen, x + 190, y + 8, 0);
        } else if (stage == 6) {
            if (!"Market Automaton".equals(screen.title())) return false;
            click.invoke(screen, x + 190, y + 8, 0);
        } else return "Replacement".equals(screen.title()) && menu.armed != null;
        stage++;
        return false;
    }

    static void occupancy(WorldServer world) {
        AutomatonTile tile = (AutomatonTile) world.getTileEntity(STAND);
        if (tile.armed == null) return;
        if (!moved) {
            check(tile.lockEnabled, "Lock button");
            moved = true;
            tile.items.setStackInSlot(0, new ItemStack(Items.EMERALD, 7));
            world.getEntityByID(tile.offers().get(0).villager).setDead();
        } else if (stage == 7 && tile.stall && !returned) {
            check(!tile.lockEnabled, "Village mode must release lock");
            tile.setLock(true);
            returned = true;
            merchant(world, STAND.up(2), "Replacement", deal(2));
        }
    }

    static void fill(WorldServer world) {
        for (BlockPos pos : new BlockPos[]{STAND, STAND.west()}) {
            AutomatonTile tile = (AutomatonTile) world.getTileEntity(pos);
            tile.items.setStackInSlot(0, new ItemStack(Items.EMERALD, 7));
            tile.items.setStackInSlot(1, new ItemStack(Items.PAPER, 3));
            tile.items.setStackInSlot(2, new ItemStack(Items.APPLE, 5).setStackDisplayName("Saved"));
        }
        saved(world);
    }

    static void saved(WorldServer world) {
        for (BlockPos pos : new BlockPos[]{STAND, STAND.west()}) {
            AutomatonTile tile = (AutomatonTile) world.getTileEntity(pos);
            check(tile.stall == pos.equals(STAND) && tile.similar == tile.stall
                    && tile.power == AutomatonTile.Power.POWERED, "saved controls");
            check(tile.lockEnabled == tile.stall, "saved stall lock");
            check(tile.armed != null && tile.armed.writeToTags().equals(deal(2).writeToTags()), "saved recipe");
            check(ItemStack.areItemStacksEqual(tile.items.getStackInSlot(0), new ItemStack(Items.EMERALD, 7))
                    && ItemStack.areItemStacksEqual(tile.items.getStackInSlot(1), new ItemStack(Items.PAPER, 3))
                    && ItemStack.areItemStacksEqual(tile.items.getStackInSlot(2),
                            new ItemStack(Items.APPLE, 5).setStackDisplayName("Saved")), "saved inventory");
        }
        check(world.getTileEntity(POS) == null && world.getBlockState(POS).getBlock() == VillagerMarket.MARKET,
                "manual market unchanged");
    }

    private static void ticks(ITickable tile, int n) {
        for (int i = 0; i < n; i++) tile.update();
    }

    private static void winner(AutomatonTile tile, EntityVillager expected) {
        java.util.List<MarketOffer> list = tile.offers();
        check(expected == null ? list.isEmpty() : !list.isEmpty()
                && list.stream().allMatch(r -> r.villager == expected.getEntityId()), "occupant " + expected);
    }

    private static void viewers(AutomatonContainer first, AutomatonContainer second, String name) {
        NBTTagCompound state = first.changes();
        check(state != null && state.equals(second.changes()), "viewers disagree for " + name);
        NBTTagList rows = state.getTagList("offers", 10);
        check(name == null ? rows.tagCount() == 0 : rows.tagCount() == 1
                && rows.getCompoundTagAt(0).getString("group").equals("name:" + name), "viewer rows");
    }

    private static IItemHandler port(TileEntity tile, EnumFacing face) {
        return tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face);
    }

    public static final class OfferCounter {
        int queries;

        @SubscribeEvent public void queried(MerchantTradeOffersEvent event) {
            queries++;
        }
    }

    static void rules(EntityPlayerMP player, EntityPlayerMP other) {
        WorldServer world = player.getServerWorld();
        BlockPos pos = new BlockPos(-9, 110, -9);
        AutomatonTile tile = install(world, pos);
        TileEntity raw = tile;
        for (String value : new String[]{"", "unexpected"}) {
            NBTTagCompound data = raw.writeToNBT(new NBTTagCompound());
            if (value.isEmpty()) data.removeTag("Mode");
            else data.setString("Mode", value);
            tile.stall = true;
            raw.readFromNBT(data);
            check(!tile.stall, "mode fallback");
        }
        EntityVillager near = merchant(world, pos.up(), "Nearest", deal(1));
        EntityVillager neighbor = merchant(world, pos.east().up(), "Neighbor", deal(1));
        neighbor.setPosition(-7.99, 111, -8.5);
        check(!tile.stall && tile.offers().size() == 2, "unexpected automatic binding");
        tile.stall = true;
        near.setNoAI(false);
        near.setPosition(-8.2, 111, -8.7);
        tile.setLock(true);
        check(tile.holds(near) && near.posX == -8.5 && near.posZ == -8.5, "lock did not center");
        raw.readFromNBT(raw.writeToNBT(new NBTTagCompound()));
        near.setPosition(-8.8, 111, -8.5);
        ticks(tile, 1);
        check(tile.holds(near) && near.posX == -8.5 && !near.isAIDisabled(), "saved lock or AI");
        tile.setLock(false);
        near.setPosition(-8.2, 111, -8.5);
        ticks(tile, 1);
        check(!tile.holds(near) && near.posX == -8.2 && !near.isAIDisabled(), "unlock");
        near.setNoAI(true);
        near.setPosition(-8.5, 111, -8.5);
        AutomatonTile adjacent = install(world, pos.east());
        adjacent.stall = true;
        winner(adjacent, neighbor);
        for (int height : new int[]{0, 1, 2, 3, 4}) {
            near.setPosition(-8.5, 110 + height, -8.5);
            winner(tile, height == 0 || height == 4 ? null : near);
        }
        world.setBlockState(pos.up(), Blocks.STONE.getDefaultState());
        near.setPosition(-8.5, 112, -8.5);
        EntityVillager tie = merchant(world, pos.up(2), "Tie", deal(4));
        winner(tile, tie.getUniqueID().compareTo(near.getUniqueID()) < 0 ? tie : near);
        tie.setPosition(-8.85, 112, -8.5);
        winner(tile, near);
        tie.setPosition(-8.5, 113, -8.5);
        tile.arm(deal(6));
        for (EnumFacing face : EnumFacing.values()) {
            IItemHandler handler = port(raw, face);
            boolean down = face == EnumFacing.DOWN;
            check(handler.getSlots() == (down ? 1 : 2), "hopper faces");
            check(handler.insertItem(0, new ItemStack(Items.EMERALD), true).isEmpty() != down, "hopper insertion");
            check(!handler.insertItem(0, new ItemStack(Items.EMERALD).setStackDisplayName("Wrong"), true).isEmpty(), "NBT");
        }
        OfferCounter counter = new OfferCounter();
        MinecraftForge.EVENT_BUS.register(counter);
        try {
            winner(tile, near);
            check(counter.queries == 1, "queried a non-winner");
            ticks(tile, 16);
            check(counter.queries == 1, "idle offer scans with no payment");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(counter);
        }
        port(raw, EnumFacing.UP).insertItem(0, new ItemStack(Items.EMERALD, 16), false);
        port(raw, EnumFacing.WEST).insertItem(1, new ItemStack(Items.PAPER, 12), false);
        check(port(raw, EnumFacing.NORTH).extractItem(0, 1, false).isEmpty(), "side extraction");
        MerchantRecipe locked = near.getRecipes(player).get(0);
        for (int i = 0; i < locked.getMaxTradeUses(); i++) locked.incrementToolUses();
        ticks(tile, 10);
        check(tile.items.getStackInSlot(0).getCount() == 16, "locked winner bypassed");
        near.setDead();
        EntityVillager wrong = merchant(world, pos.up(2), "Wrong", new MerchantRecipe(new ItemStack(Items.EMERALD), Items.BREAD));
        ticks(tile, 10);
        check(tile.items.getStackInSlot(0).getCount() == 16, "nonmatching winner bypassed");
        player.setPosition(-8.5, 110, -6.5);
        other.setPosition(-8.5, 110, -6.5);
        AutomatonContainer first = view(player, tile), second = view(other, tile);
        tile.power = AutomatonTile.Power.POWERED;
        tile.similar = true;
        viewers(first, second, "Wrong");
        first.act(player, first.revision, AutomatonContainer.SIMILAR);
        check(tile.similar, "hidden Similar");
        wrong.setPosition(-9.5, 112, -8.5);
        first.act(player, first.revision, 0);
        check(tile.armed.getItemToBuy().getCount() == 6, "stale click");
        viewers(first, second, "Tie");
        Chunk chunk = world.getChunkFromBlockCoords(pos);
        chunk.removeEntity(tie);
        viewers(first, second, null);
        chunk.addEntity(tie);
        viewers(first, second, "Tie");
        tie.setDead();
        viewers(first, second, null);
        tile.power = AutomatonTile.Power.IGNORED;
        MinecraftForge.EVENT_BUS.register(counter);
        try {
            counter.queries = 0;
            ticks(tile, 24);
            check(counter.queries == 0, "empty Stall queried neighboring trades");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(counter);
        }
        check(tile.items.getStackInSlot(0).getCount() == 16 && tile.items.getStackInSlot(1).getCount() == 12
                && tile.items.getStackInSlot(2).isEmpty(), "empty stall consumed payment");
        tile.power = AutomatonTile.Power.POWERED;
        first.act(player, first.revision, AutomatonContainer.LOCK);
        second.act(other, second.revision, AutomatonContainer.LOCK);
        check(tile.lockEnabled, "stale second viewer unlocked an empty stall");
        EntityVillager next = merchant(world, pos.up(2), "Next", deal(2));
        ticks(tile, 1);
        check(tile.holds(next), "empty lock did not catch next villager");
        viewers(first, second, "Next");
        world.setBlockState(pos.down(), Blocks.REDSTONE_BLOCK.getDefaultState());
        tile.power = AutomatonTile.Power.UNPOWERED;
        ticks(tile, 10);
        check(tile.items.getStackInSlot(0).getCount() == 16, "unpowered setting ignored signal");
        tile.power = AutomatonTile.Power.POWERED;
        ticks(tile, 1);
        world.setBlockToAir(pos.down());
        check(tile.items.getStackInSlot(0).getCount() == 14 && tile.items.getStackInSlot(1).getCount() == 11
                && next.getRecipes(player).get(0).getToolUses() == 1, "live price and resumption");
        check(tile.orbCount() == 1, "automaton did not store XP");
        AutomatonTile restored = new AutomatonTile();
        // The scenario jar is reobfuscated separately. Resolve vanilla methods through TileEntity.
        TileEntity savedTile = restored;
        savedTile.readFromNBT(raw.writeToNBT(new NBTTagCompound()));
        check(restored.orbCount() == 1, "stored XP did not survive reload");
        viewers(first, second, "Next");
        first.act(player, first.revision, AutomatonContainer.COLLECT);
        second.act(other, second.revision, AutomatonContainer.COLLECT);
        check(tile.orbCount() == 0 && world.getEntitiesWithinAABB(EntityXPOrb.class,
                player.getEntityBoundingBox().grow(1)).stream().filter(o -> !o.isDead && o.posX == player.posX
                && o.posY == player.posY && o.posZ == player.posZ).count() == 1, "XP payout to one viewer");
        check(port(raw, EnumFacing.DOWN).extractItem(0, 1, true).getItem() == Items.APPLE, "bottom extraction");
        viewers(first, second, "Next");
        first.act(player, first.revision, AutomatonContainer.MODE);
        check(!tile.stall && !tile.lockEnabled && !tile.holds(next) && tile.similar
                && first.changes().equals(second.changes()), "return to Village");
        tile.power = AutomatonTile.Power.POWERED;
        ticks(tile, 12);
        tile.power = AutomatonTile.Power.IGNORED;
        ticks(tile, 7);
        check(tile.items.getStackInSlot(2).getCount() == 1, "cooldown preserved and paused");
        ticks(tile, 1);
        check(tile.items.getStackInSlot(2).getCount() == 2 && tile.items.getStackInSlot(0).getCount() == 13,
                "eighth tick and cheapest Village offer");
        tile.items.setStackInSlot(2, new ItemStack(Items.APPLE, 64));
        ticks(tile, 12);
        check(tile.items.getStackInSlot(0).getCount() == 13, "full output");
        check(tile.orbCount() == 1, "missing second trade XP");
        check(world.destroyBlock(pos, true), "break automaton");
        check(world.getEntitiesWithinAABB(EntityXPOrb.class, new AxisAlignedBB(pos)).stream()
                .anyMatch(o -> !o.isDead && o.posY == pos.getY() + .5), "unclaimed XP lost on break");
        for (Item item : new Item[]{Items.APPLE, Items.EMERALD, Items.PAPER, Item.getItemFromBlock(VillagerMarket.AUTOMATON)}) {
            int count = world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(pos).grow(2)).stream()
                    .filter(e -> e.getItem().getItem() == item).mapToInt(e -> e.getItem().getCount()).sum();
            check(count == (item == Items.APPLE ? 64 : item == Items.EMERALD ? 13 : item == Items.PAPER ? 10 : 1), "drops " + item);
        }
        install(world, pos);
        first.act(player, first.revision, AutomatonContainer.MODE);
        check(!tile.stall && first.changes() == null, "replaced menu");
    }
}
