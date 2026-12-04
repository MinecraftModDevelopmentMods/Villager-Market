package net.modcrafters.minecraft.villagermarket.forge;

import net.modcrafters.minecraft.villagermarket.ModContent;
import net.modcrafters.minecraft.villagermarket.block.entity.MarketAutomatonBlockEntity;
import net.modcrafters.minecraft.villagermarket.menu.AutomatonOpening;
import net.modcrafters.minecraft.villagermarket.menu.MarketAutomatonMenu;
import net.modcrafters.minecraft.villagermarket.menu.OpeningData;
import net.modcrafters.minecraft.villagermarket.menu.VillagerMarketMenu;
import net.modcrafters.minecraft.villagermarket.platform.services.PlatformHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.modcrafters.minecraft.villagermarket.network.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

public class ForgePlatformHelper implements PlatformHelper {
    @Override
    public String platformName() {
        return "Forge";
    }

    @Override
    public MenuType<VillagerMarketMenu> marketMenu() {
        return IForgeMenuType.create((containerId, inventory, buf) ->
                new VillagerMarketMenu(containerId, inventory, ForgeNetwork.readMarket(buf)));
    }

    @Override
    public MenuType<MarketAutomatonMenu> automatonMenu() {
        return IForgeMenuType.create((containerId, inventory, buf) ->
                new MarketAutomatonMenu(containerId, inventory, ForgeNetwork.readAutomaton(buf)));
    }

    @Override
    public BlockEntityType<MarketAutomatonBlockEntity> automatonType() {
        return BlockEntityType.Builder.of(MarketAutomatonBlockEntity::new, ModContent.automatonBlock()).build(null);
    }

    @Override
    public void openMarket(ServerPlayer player, BlockPos pos) {
        OpeningData data = VillagerMarketMenu.opening((ServerLevel) player.level(), pos);
        NetworkHooks.openScreen(player, new net.minecraft.world.MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable("block.villagermarket.villager_market");
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
                return new VillagerMarketMenu(containerId, inventory, data);
            }
        }, buf -> ForgeNetwork.write(buf, data));
    }

    @Override
    public void openAutomaton(ServerPlayer player, BlockPos pos) {
        AutomatonOpening data = MarketAutomatonMenu.opening((ServerLevel) player.level(), pos);
        NetworkHooks.openScreen(player, new net.minecraft.world.MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable("block.villagermarket.market_automaton");
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
                return new MarketAutomatonMenu(containerId, inventory, data);
            }
        }, buf -> ForgeNetwork.write(buf, data));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ForgeNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ForgeNetwork.CHANNEL.sendToServer(payload);
    }
}
