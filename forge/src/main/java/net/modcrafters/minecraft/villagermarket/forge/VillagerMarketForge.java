package net.modcrafters.minecraft.villagermarket.forge;

import net.modcrafters.minecraft.villagermarket.Constants;
import net.modcrafters.minecraft.villagermarket.ModContent;
import net.modcrafters.minecraft.villagermarket.VillagerMarket;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

@Mod(Constants.MOD_ID)
public final class VillagerMarketForge {
    public VillagerMarketForge() {
        VillagerMarket.init();
        FMLJavaModLoadingContext.get().getModEventBus().addListener(VillagerMarketForge::registerContent);
        ForgeNetwork.register();
    }

    private static void registerContent(RegisterEvent event) {
        event.register(Registries.BLOCK, ModContent.MARKET_ID.location(), ModContent::marketBlock);
        event.register(Registries.ITEM, ModContent.MARKET_ITEM_ID.location(), ModContent::marketItem);
        event.register(Registries.MENU, ModContent.MENU_ID.location(), ModContent::menu);
        event.register(Registries.BLOCK, ModContent.AUTOMATON_ID.location(), ModContent::automatonBlock);
        event.register(Registries.ITEM, ModContent.AUTOMATON_ITEM_ID.location(), ModContent::automatonItem);
        event.register(Registries.BLOCK_ENTITY_TYPE, ModContent.AUTOMATON_ID.location(), ModContent::automatonType);
        event.register(Registries.MENU, ModContent.AUTOMATON_MENU_ID.location(), ModContent::automatonMenu);
        event.register(Registries.CREATIVE_MODE_TAB, ModContent.TAB_ID.location(), () ->
                ModContent.titled(CreativeModeTab.builder())
                        .displayItems((parameters, output) -> {
                            output.accept(ModContent.MARKET_ITEM);
                            output.accept(ModContent.AUTOMATON_ITEM);
                        })
                        .build());
    }
}
