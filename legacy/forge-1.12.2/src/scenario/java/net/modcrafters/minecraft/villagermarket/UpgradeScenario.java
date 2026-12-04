package net.modcrafters.minecraft.villagermarket;

import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;

// A separate test mod, also runnable beside the unmodified 1.0.2 distribution.
@Mod(modid = "marketfixture", name = "Market upgrade fixture", version = "1")
public final class UpgradeScenario {
    private static final ResourceLocation ID = new ResourceLocation("villagermarket:villager_market");
    static final BlockPos POS = new BlockPos(8, 100, 8);
    private static final BlockPos FAR = new BlockPos(1032, 100, 1032);
    private final String phase = System.getProperty("market.phase", "");
    private final String folder = System.getProperty("market.folder", "");
    private boolean launched, started, done;
    private volatile boolean stop, traded;
    private volatile Throwable error;
    private int ticks;
    private EntityPlayerMP player;
    private EntityVillager trader;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (phase.matches("seed|upgrade|reload|rules|machine|saved|stands|freshstands") && folder.matches("market-[a-z0-9-]+")) {
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!launched && mc.currentScreen instanceof GuiMainMenu) {
            launched = true;
            mc.gameSettings.pauseOnLostFocus = false;
            mc.launchIntegratedServer(folder, folder, new WorldSettings(42, GameType.SURVIVAL, false, false, WorldType.FLAT));
        } else if (stop) {
            stop = false;
            // loadWorld initiates integrated shutdown. Disconnecting first can stop the server before it queues the save.
            mc.loadWorld(null);
            mc.displayGuiScreen(new GuiMainMenu());
            mc.shutdown();
        } else if ((phase.equals("upgrade") || phase.equals("machine")) && mc.player != null && !traded) {
            try {
                traded = phase.equals("machine") ? StandChecks.click(mc) : MarketChecks.click(mc);
            } catch (Throwable t) {
                error = t;
            }
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        try {
            check(folder.equals(server.getFolderName()), "wrong save directory");
            check(++ticks < 900, "timeout");
            if (error != null) throw error;
            WorldServer world = server.getWorld(0);
            if (phase.equals("freshstands")) {
                check(server.isDedicatedServer(), "stand tests require dedicated server");
                StandChecks.rules(fake(server, world, 42), fake(server, world, 43));
                System.out.println("MARKET PASS " + phase);
                done = true;
                server.initiateShutdown();
                return;
            }
            if (!started) {
                if (!server.isDedicatedServer() && server.getPlayerList().getPlayers().isEmpty()) return;
                started = true;
                player = server.isDedicatedServer() ? fake(server, world, 42) : server.getPlayerList().getPlayers().get(0);
                boolean seed = phase.equals("seed");
                if (server.isDedicatedServer() && !seed) world.getSaveHandler().getPlayerNBTManager().readPlayerData(player);
                Block market = ForgeRegistries.BLOCKS.getValue(ID);
                check(market != null && ForgeRegistries.ITEMS.getValue(ID) instanceof ItemBlock
                        && Item.getItemFromBlock(market) == ForgeRegistries.ITEMS.getValue(ID), "registries");
                check(!world.isBlockLoaded(FAR), "far chunk already loaded");
                site(world, POS, market, seed, 3);
                site(world, FAR, market, seed, 5);
                site(server.getWorld(-1), POS, market, seed, 7);
                if (seed) {
                    for (int x = -2; x <= 5; x++) for (int z = -3; z <= 3; z++)
                        world.setBlockState(POS.add(x, -1, z), Blocks.STONE.getDefaultState());
                    player.setPositionAndUpdate(8.5, 100, 10.5);
                    player.inventory.mainInventory.set(9, named(market, 11));
                    player.inventory.mainInventory.set(10, new ItemStack(Items.EMERALD, 8));
                    trader = new EntityVillager(world, 0);
                    trader.setPosition(12.5, 100, 8.5);
                    trader.setNoAI(true);
                    trader.enablePersistence();
                    trader.setCustomNameTag("Ada");
                    check(world.spawnEntity(trader), "villager spawn");
                    trader.getRecipes(player);
                    NBTTagCompound tag = trader.writeToNBT(new NBTTagCompound());
                    net.minecraft.village.MerchantRecipeList recipes = new net.minecraft.village.MerchantRecipeList();
                    recipes.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.APPLE)));
                    tag.setTag("Offers", recipes.getRecipiesAsTags());
                    trader.readFromNBT(tag);
                    originalOffer(world);
                } else {
                    trader = world.getEntitiesWithinAABB(EntityVillager.class, new AxisAlignedBB(POS).grow(6))
                            .stream().filter(v -> "Ada".equals(v.getCustomNameTag())).findFirst().get();
                }
                verify(market, phase.equals("reload") ? 4 : 0);
                if (phase.equals("upgrade")) {
                    if (server.isDedicatedServer()) MarketChecks.purchase(player, trader);
                    else {
                        market.onBlockActivated(world, POS, world.getBlockState(POS), player, EnumHand.MAIN_HAND,
                                EnumFacing.UP, 0, 0, 0);
                        return;
                    }
                }
                if (phase.equals("stands")) {
                    check(server.isDedicatedServer(), "stand tests require dedicated server");
                    StandChecks.rules(player, fake(server, world, 43));
                }
                if (phase.equals("saved")) StandChecks.saved(world);
                if (phase.equals("machine")) {
                    StandChecks.place(player);
                    if (!server.isDedicatedServer()) return;
                }
                if (phase.equals("rules")) {
                    check(server.isDedicatedServer(), "rules require dedicated server");
                    MarketChecks.rules(player, trader);
                }
            }
            if (phase.equals("machine")) {
                if (!server.isDedicatedServer() && !traded) {
                    StandChecks.occupancy(world);
                    return;
                }
                StandChecks.fill(world);
            }
            if (phase.equals("upgrade")) {
                if (!server.isDedicatedServer() && !traded) return;
                Block market = ForgeRegistries.BLOCKS.getValue(ID);
                verify(market, 4);
                replaceAndCraft(world, market);
            }
            if (server.isDedicatedServer()) world.getSaveHandler().getPlayerNBTManager().writePlayerData(player);
            System.out.println("MARKET PASS " + phase);
        } catch (Throwable t) {
            System.err.println("MARKET FAIL " + phase);
            t.printStackTrace();
        }
        done = true;
        if (server.isDedicatedServer()) server.initiateShutdown();
        else stop = true;
    }

    private EntityPlayerMP fake(MinecraftServer server, WorldServer world, int id) {
        EntityPlayerMP p = FakePlayerFactory.get(world, new GameProfile(new UUID(0, id), id == 42 ? "MarketTest" : "Observer"));
        new NetHandlerPlayServer(server, new NetworkManager(EnumPacketDirection.SERVERBOUND), p) {
            @Override public void sendPacket(Packet<?> packet) {}
        };
        return p;
    }

    private static ItemStack named(Block block, int count) {
        ItemStack stack = new ItemStack(block, count, 0).setStackDisplayName("Market #" + count);
        stack.getTagCompound().setInteger("fixture", 42);
        return stack;
    }

    private static void site(WorldServer world, BlockPos pos, Block market, boolean seed, int count) {
        world.getChunkFromBlockCoords(pos);
        if (seed) {
            check(world.getBlockState(pos).getBlock() != market, "refuse to reseed");
            world.setBlockState(pos, market.getDefaultState());
            world.setBlockState(pos.east(), Blocks.CHEST.getDefaultState());
        }
        TileEntityChest chest = (TileEntityChest) world.getTileEntity(pos.east());
        if (seed) {
            chest.setInventorySlotContents(0, named(market, count));
            chest.setInventorySlotContents(1, new ItemStack(market, count + 1));
            chest.markDirty();
        }
        check(world.getBlockState(pos).getBlock() == market && market.getMetaFromState(world.getBlockState(pos)) == 0
                && world.getTileEntity(pos) == null, "block " + pos);
        check(ItemStack.areItemStacksEqual(chest.getStackInSlot(0), named(market, count))
                && ItemStack.areItemStacksEqual(chest.getStackInSlot(1), new ItemStack(market, count + 1)), "chest " + pos);
        System.out.println("MARKET site " + world.provider.getDimension() + " " + pos + " " + named(market, count).serializeNBT());
    }

    private void originalOffer(World world) throws Exception {
        Class<?> type = Class.forName("net.ndrei.villagermarket.VillagerMarketContainer");
        Constructor<?> ctor = type.getDeclaredConstructor(World.class, BlockPos.class, net.minecraft.entity.player.EntityPlayer.class);
        ctor.setAccessible(true);
        Method list = type.getDeclaredMethod("getNBTForMessage");
        list.setAccessible(true);
        NBTTagCompound data = (NBTTagCompound) list.invoke(ctor.newInstance(world, POS, player));
        System.out.println("MARKET original " + data);
        check(data.getTagList("villagers", 10).tagCount() == 1 && data.toString().contains("minecraft:apple"), "original offer");
    }

    private void verify(Block market, int uses) {
        check(ItemStack.areItemStacksEqual(player.inventory.mainInventory.get(9), named(market, 11)), "player stack");
        MerchantRecipe recipe = trader.getRecipes(player).get(0);
        check(recipe.getToolUses() == uses && recipe.getItemToBuy().getItem() == Items.EMERALD
                && recipe.getItemToBuy().getCount() == 2 && recipe.getItemToSell().getItem() == Items.APPLE, "trade");
        check(player.inventory.getItemStack().isEmpty() && (uses == 4 || player.inventory.getStackInSlot(10).getItem() == Items.EMERALD)
                && player.inventory.getStackInSlot(10).getCount() == 8 - uses * 2, "payment");
        check(player.inventory.mainInventory.stream().filter(s -> s.getItem() == Items.APPLE)
                .mapToInt(ItemStack::getCount).sum() == uses, "result");
    }

    private void replaceAndCraft(WorldServer world, Block market) {
        check(world.destroyBlock(FAR, true), "break");
        check(world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityItem.class, new AxisAlignedBB(FAR).grow(1))
                .stream().anyMatch(e -> ItemStack.areItemStacksEqual(e.getItem(), new ItemStack(market))), "drop");
        check(world.setBlockState(FAR, market.getDefaultState()), "replace");
        Container container = player.inventoryContainer;
        InventoryCrafting grid = new InventoryCrafting(container, 3, 3);
        for (int i = 0; i < 9; i++) grid.setInventorySlotContents(i,
                i == 4 ? new ItemStack(Blocks.EMERALD_BLOCK) : new ItemStack(Blocks.PLANKS, 1, i % 6));
        check(ItemStack.areItemStacksEqual(CraftingManager.findMatchingResult(grid, world), new ItemStack(market)), "recipe");
    }

    static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }
}
