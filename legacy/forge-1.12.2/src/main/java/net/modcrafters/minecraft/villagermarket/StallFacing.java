package net.modcrafters.minecraft.villagermarket;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = VillagerMarket.ID, value = Side.CLIENT)
public final class StallFacing {
    private StallFacing() {}

    @SubscribeEvent
    public static void faceViewer(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityVillager)) return;
        EntityVillager villager = (EntityVillager) event.getEntityLiving();
        if (!villager.world.isRemote) return;
        EntityPlayer viewer = Minecraft.getMinecraft().player;
        if (viewer == null || viewer.getDistanceSq(villager) > 64) return;
        BlockPos feet = new BlockPos(villager);
        for (int i = 1; i <= 3; i++) {
            TileEntity tile = villager.world.getTileEntity(feet.down(i));
            if (tile instanceof AutomatonTile && ((AutomatonTile) tile).holds(villager)) {
                float yaw = (float) Math.toDegrees(Math.atan2(viewer.posZ - villager.posZ, viewer.posX - villager.posX)) - 90;
                villager.rotationYawHead = villager.renderYawOffset = yaw;
                return;
            }
        }
    }
}
