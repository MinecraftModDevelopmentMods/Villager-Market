package net.modcrafters.minecraft.villagermarket;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod(modid = VillagerMarket.ID, name = "Villager Market", useMetadata = true, acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = VillagerMarket.ID)
public final class VillagerMarket implements IGuiHandler {
    public static final String ID = "villagermarket";
    private static final int GUI = 5;
    @Mod.Instance(ID) public static VillagerMarket instance;
    static final int MACHINE_GUI = 6;
    private static final CreativeTabs TAB = new CreativeTabs("villager_market") {
        @Override public ItemStack getTabIconItem() { return new ItemStack(VillagerMarket.MARKET); }
    };
    public static final Block MARKET = new MarketBlock();
    public static final Block AUTOMATON = new AutomatonBlock(TAB);

    @Mod.EventHandler
    public void init(FMLPreInitializationEvent event) {
        NetworkRegistry.INSTANCE.registerGuiHandler(this, this);
        MarketNetwork.register();
        GameRegistry.registerTileEntity(AutomatonTile.class, new ResourceLocation(ID, "market_automaton"));
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(MARKET);
        event.getRegistry().register(AUTOMATON);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(new ItemBlock(MARKET).setRegistryName(MARKET.getRegistryName()));
        event.getRegistry().register(new ItemBlock(AUTOMATON).setRegistryName(AUTOMATON.getRegistryName()));
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void models(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(AUTOMATON), 0,
                new ModelResourceLocation(AUTOMATON.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(MARKET), 0,
                new ModelResourceLocation(MARKET.getRegistryName(), "inventory"));
    }

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == MACHINE_GUI && player instanceof EntityPlayerMP) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!world.isBlockLoaded(pos) || !(world.getTileEntity(pos) instanceof AutomatonTile)) return null;
            return new AutomatonContainer(player, (AutomatonTile) world.getTileEntity(pos));
        }
        return id == GUI ? new MarketContainer(world, new BlockPos(x, y, z)) : null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == MACHINE_GUI) return new AutomatonScreen(new AutomatonContainer(player, null));
        return id == GUI ? new MarketScreen(new MarketContainer(world, new BlockPos(x, y, z))) : null;
    }

    // Keep the original metadata-zero block and ItemBlock. No facing or stored tile data.
    private static final class MarketBlock extends Block {
        MarketBlock() {
            super(Material.WOOD, MapColor.BROWN);
            setRegistryName(ID, "villager_market");
            setUnlocalizedName("villagermarket_villager_market");
            setHarvestLevel("axe", 0);
            setHardness(3.0F);
            setCreativeTab(TAB);
        }

        @Override
        public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (player instanceof EntityPlayerMP) {
                player.openGui(instance, GUI, world, pos.getX(), pos.getY(), pos.getZ());
                if (player.openContainer instanceof MarketContainer) {
                    MarketNetwork.refresh((EntityPlayerMP) player, (MarketContainer) player.openContainer);
                }
            }
            return true;
        }
    }
}
