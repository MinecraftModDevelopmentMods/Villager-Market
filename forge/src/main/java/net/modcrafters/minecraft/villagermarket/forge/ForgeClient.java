package net.modcrafters.minecraft.villagermarket.forge;

import net.modcrafters.minecraft.villagermarket.Constants;
import net.modcrafters.minecraft.villagermarket.ModContent;
import net.modcrafters.minecraft.villagermarket.client.MarketAutomatonScreen;
import net.modcrafters.minecraft.villagermarket.client.VillagerMarketScreen;
import net.modcrafters.minecraft.villagermarket.network.AutomatonPayloads;
import net.modcrafters.minecraft.villagermarket.network.CustomPacketPayload;
import net.modcrafters.minecraft.villagermarket.network.MarketPayloads;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForgeClient {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModContent.menu(), VillagerMarketScreen::new);
            MenuScreens.register(ModContent.automatonMenu(), MarketAutomatonScreen::new);
        });
    }

    static void receive(CustomPacketPayload payload) {
        if (payload instanceof MarketPayloads.Offers offers) {
            VillagerMarketScreen.apply(offers);
            MarketAutomatonScreen.applyOffers(offers);
        } else if (payload instanceof AutomatonPayloads.Recipe recipe) {
            MarketAutomatonScreen.apply(recipe);
        } else if (payload instanceof AutomatonPayloads.Mode mode) {
            MarketAutomatonScreen.applyMode(mode);
        } else if (payload instanceof AutomatonPayloads.SimilarState similar) {
            MarketAutomatonScreen.applySimilar(similar);
        }
    }
}
