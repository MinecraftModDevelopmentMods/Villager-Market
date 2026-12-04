package net.modcrafters.minecraft.villagermarket.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

// 1.20.1 predates the GUI sprite atlas. Draw scalable controls and use the original furnace texture.
enum ForgeWidgets {
    BUTTON, BUTTON_HIGHLIGHTED, BUTTON_DISABLED, TRADE_ARROW, TRADE_ARROW_OUT,
    SCROLLER, SCROLLER_BACKGROUND, FLOW_ARROW, INVENTORY_SLOT, SIMILAR;

    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
    private static final ResourceLocation TRADES = new ResourceLocation("textures/gui/container/villager2.png");
    private static final ResourceLocation FURNACE = new ResourceLocation("textures/gui/container/furnace.png");
    private static final ResourceLocation ICON = new ResourceLocation("villagermarket", "textures/gui/sprites/similar.png");

    static void drawVanillaButton(GuiGraphics graphics, ForgeWidgets state, int x, int y, int width) {
        int v = state == BUTTON_DISABLED ? 46 : 66;
        int half = width / 2;
        graphics.blit(WIDGETS, x, y, 0, v, half, 20);
        graphics.blit(WIDGETS, x + half, y, 200 - (width - half), v, width - half, 20);
        // 1.20.1 highlights with a white frame. Tint the face like the 1.12.2 controls.
        if (state == BUTTON_HIGHLIGHTED) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + 19, 0x66596ED6);
        }
    }

    static void draw(GuiGraphics graphics, ForgeWidgets sprite, int x, int y, int w, int h) {
        switch (sprite) {
            case INVENTORY_SLOT -> graphics.blit(FURNACE, x, y, 7, 83, w, h);
            case FLOW_ARROW -> graphics.blit(FURNACE, x, y, 79, 34, w, h);
            case SIMILAR -> graphics.blit(ICON, x, y, 0, 0, w, h, 16, 16);
            case TRADE_ARROW, TRADE_ARROW_OUT ->
                    graphics.blit(TRADES, x, y, sprite == TRADE_ARROW ? 15 : 25, 171, w, h, 512, 256);
            case BUTTON, BUTTON_HIGHLIGHTED, BUTTON_DISABLED -> {
                int v = sprite == BUTTON_DISABLED ? 46 : sprite == BUTTON_HIGHLIGHTED ? 86 : 66;
                graphics.blitNineSliced(WIDGETS, x, y, w, h, 3, 200, 20, 0, v);
            }
            case SCROLLER_BACKGROUND -> graphics.fill(x, y, x + w, y + h, 0xff000000);
            case SCROLLER -> {
                graphics.fill(x, y, x + w, y + h, 0xff808080);
                graphics.fill(x, y, x + w - 1, y + h - 1, 0xffc0c0c0);
            }
        }
    }
}
