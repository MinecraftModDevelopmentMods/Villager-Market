package net.modcrafters.minecraft.villagermarket;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class AutomatonBlock extends Block {
    AutomatonBlock(CreativeTabs tab) {
        super(Material.WOOD);
        setRegistryName(VillagerMarket.ID, "market_automaton");
        setUnlocalizedName("villagermarket_market_automaton");
        setHardness(3);
        setHarvestLevel("axe", 0);
        setCreativeTab(tab);
    }

    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new AutomatonTile(); }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (player instanceof EntityPlayerMP) {
            player.openGui(VillagerMarket.instance, VillagerMarket.MACHINE_GUI, world, pos.getX(), pos.getY(), pos.getZ());
            if (player.openContainer instanceof AutomatonContainer) {
                ((AutomatonContainer) player.openContainer).startWatching();
            }
        }
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = world.getTileEntity(pos);
        if (!world.isRemote && tile instanceof AutomatonTile) {
            AutomatonTile machine = (AutomatonTile) tile;
            machine.releaseOrbs(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
            for (int i = 0; i < 3; i++) {
                InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(),
                        machine.items.extractItem(i, 64, false));
            }
        }
        super.breakBlock(world, pos, state);
    }
}
