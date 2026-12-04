package net.modcrafters.minecraft.villagermarket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;

final class MarketScreen extends GuiContainer {
    private static final int ROWS = 6, ROW = 20, LIST_Y = 18, LIST_H = ROWS * ROW;
    private static final int BAR_X = 246, BAR_W = 6;
    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
    private static final ResourceLocation FURNACE = new ResourceLocation("textures/gui/container/furnace.png");
    private int barGrab = -1;
    private final MarketContainer menu;
    private final List<String> groups = new ArrayList<>();
    private String group = "";
    private int groupScroll, offerScroll;
    private boolean showAll = true;
    private MarketOffer selected;
    private GuiButton filter, once, max;
    private ItemStack hovered = ItemStack.EMPTY;

    MarketScreen(MarketContainer menu) {
        super(menu);
        this.menu = menu;
        xSize = 256;
        ySize = 180;
    }

    void replace(NBTTagList rows) {
        MarketOffer old = selected;
        selected = null;
        menu.offers.clear();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (int i = 0; i < rows.tagCount(); i++) {
            MarketOffer row = new MarketOffer(rows.getCompoundTagAt(i));
            menu.offers.add(row);
            names.add(row.group);
            if (old != null && row.villager == old.villager && row.index == old.index && row.remaining() > 0) selected = row;
        }
        groups.clear();
        groups.add("");
        groups.addAll(names);
        if (!names.contains(group)) group = "";
        groupScroll = clamp(groupScroll, groups.size());
    }

    @Override public void initGui() {
        super.initGui();
        barGrab = -1;
        filter = addButton(new MarketButton(0, 8, 152, 88, 20, ""));
        once = addButton(new MarketButton(1, 164, 154, 40, 16, "x 1"));
        max = addButton(new MarketButton(2, 208, 154, 40, 16, ""));
    }

    private final class MarketButton extends GuiButton {
        MarketButton(int id, int x, int y, int width, int height, String text) {
            super(id, MarketScreen.this.guiLeft + x, MarketScreen.this.guiTop + y, width, height, text);
        }

        @Override public void drawButton(Minecraft client, int mx, int my, float partialTicks) {
            if (!visible) return;
            hovered = mx >= x && mx < x + width && my >= y && my < y + height;
            buttonFace(x, y, width, height, enabled, hovered || this == filter && showAll);
            drawCenteredString(client.fontRenderer, displayString, x + width / 2, y + (height - 8) / 2, 0xffffff);
        }
    }

    private List<MarketOffer> visible() {
        List<MarketOffer> result = new ArrayList<>();
        for (MarketOffer row : menu.offers) {
            if (!group.isEmpty() && !group.equals(row.group)) continue;
            if (showAll || row.affordable(mc.player.inventory) > 0) result.add(row);
        }
        offerScroll = clamp(offerScroll, result.size());
        return result;
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button == filter) {
            showAll = !showAll;
            offerScroll = 0;
            if (!visible().contains(selected)) selected = null;
        } else if (selected != null) {
            int count = selected.affordable(mc.player.inventory);
            if (count > 0) MarketNetwork.buy(menu.windowId, selected, button == once ? 1 : count);
        }
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        int local = x - guiLeft, top = y - guiTop - LIST_Y;
        if (button == 0 && top >= 0 && top < ROWS * ROW) {
            int row = top / ROW;
            if (local >= 8 && local < 96 && row + groupScroll < groups.size()) {
                group = groups.get(row + groupScroll);
                offerScroll = 0;
                selected = null;
                return;
            }
            if (local >= 100) {
                List<MarketOffer> shown = visible();
                if (shown.size() > ROWS && local >= BAR_X && local < BAR_X + BAR_W) {
                    int thumb = thumbHeight(shown.size());
                    int offset = top - thumbTop(shown.size());
                    barGrab = offset >= 0 && offset < thumb ? offset : thumb / 2;
                    dragBar(top, shown.size());
                    return;
                }
                if (local < 100 + offerWidth(shown.size())) {
                    selected = row + offerScroll < shown.size() ? shown.get(row + offerScroll) : null;
                    return;
                }
            }
        }
        super.mouseClicked(x, y, button);
    }

    private static int offerWidth(int count) {
        return count > ROWS ? BAR_X - 2 - 100 : 148;
    }

    private static int thumbHeight(int count) {
        return Math.max(BAR_W * 2, LIST_H * ROWS / count);
    }

    private int thumbTop(int count) {
        return offerScroll * (LIST_H - thumbHeight(count)) / (count - ROWS);
    }

    private void dragBar(int y, int count) {
        if (count <= ROWS) return;
        int travel = LIST_H - thumbHeight(count);
        offerScroll = Math.max(0, Math.min(y - barGrab, travel)) * (count - ROWS) / travel;
    }

    @Override protected void mouseClickMove(int x, int y, int button, long elapsed) {
        if (barGrab >= 0) dragBar(y - guiTop - LIST_Y, visible().size());
        else super.mouseClickMove(x, y, button, elapsed);
    }

    @Override protected void mouseReleased(int x, int y, int button) {
        barGrab = -1;
        super.mouseReleased(x, y, button);
    }

    private static int clamp(int start, int size) {
        return Math.max(0, Math.min(start, size - ROWS));
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int delta = Integer.signum(Mouse.getEventDWheel());
        int x = Mouse.getEventX() * width / mc.displayWidth - guiLeft;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1 - guiTop;
        if (delta == 0 || y < LIST_Y || y >= LIST_Y + LIST_H) return;
        if (x >= 8 && x < 96) groupScroll = clamp(groupScroll - delta, groups.size());
        if (x >= 100 && x < BAR_X + BAR_W) offerScroll = clamp(offerScroll - delta, visible().size());
    }

    @Override public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        hovered = ItemStack.EMPTY;
        filter.displayString = I18n.format(showAll ? "gui.villagermarket.show_all" : "gui.villagermarket.available");
        int count = selected == null ? 0 : selected.affordable(mc.player.inventory);
        once.visible = max.visible = selected != null;
        once.enabled = max.enabled = count > 0;
        max.displayString = "x " + count;
        super.drawScreen(x, y, partialTicks);
        if (!hovered.isEmpty()) renderToolTip(hovered, x, y);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float ticks, int mx, int my) {
        int x = guiLeft, y = guiTop;
        int right = x + xSize, bottom = y + ySize;
        drawRect(x, y, right, bottom, 0xff000000);
        drawRect(x + 1, y + 1, right - 1, bottom - 1, 0xffc6c6c6);
        drawRect(x + 1, y + 1, right - 1, y + 3, 0xffffffff);
        drawRect(x + 1, y + 1, x + 3, bottom - 1, 0xffffffff);
        drawRect(x + 3, bottom - 3, right - 1, bottom - 1, 0xff555555);
        drawRect(right - 3, y + 3, right - 1, bottom - 1, 0xff555555);
        fontRenderer.drawString(I18n.format("tile.villagermarket_villager_market.name"), x + 8, y + 6, 0x404040);
        List<MarketOffer> shown = visible();
        for (int i = 0; i < ROWS; i++) {
            int top = y + LIST_Y + i * ROW;
            if (groupScroll + i < groups.size()) {
                String key = groups.get(groupScroll + i);
                row(x + 8, top, 88, group.equals(key), mx, my);
                String name = groupName(key);
                fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(name, 81), x + 12, top + 6, 0xffffff);
            }
            if (offerScroll + i < shown.size()) {
                MarketOffer offer = shown.get(offerScroll + i);
                row(x + 100, top, offerWidth(shown.size()), selected == offer, mx, my);
                stack(offer.recipe.getItemToBuy(), x + 103, top + 2, mx, my);
                stack(offer.recipe.getSecondItemToBuy(), x + 122, top + 2, mx, my);
                tradeArrow(x + 141, top + 5, offer.remaining() == 0);
                stack(offer.recipe.getItemToSell(), x + 154, top + 2, mx, my);
                String label = "[" + offer.affordable(mc.player.inventory) + " / " + offer.remaining() + "]";
                fontRenderer.drawStringWithShadow(label, x + 174, top + 6, 0xffffff);
            }
        }
        if (shown.size() > ROWS) {
            int left = x + BAR_X, top = y + LIST_Y;
            drawRect(left, top, left + BAR_W, top + LIST_H, 0xff000000);
            top += thumbTop(shown.size());
            int end = top + thumbHeight(shown.size());
            drawRect(left, top, left + BAR_W, end, 0xff808080);
            drawRect(left, top, left + BAR_W - 1, end - 1, 0xffc0c0c0);
        }
        fontRenderer.drawString(I18n.format("gui.villagermarket.offer_count"), x + 100, y + 140, 0x404040);
        if (selected != null) {
            ItemStack second = selected.recipe.getSecondItemToBuy();
            held(selected.recipe.getItemToBuy(), x + (second.isEmpty() ? 142 : 124), y + 153, mx, my);
            if (!second.isEmpty()) held(second, x + 142, y + 153, mx, my);
        }
    }

    private void held(ItemStack cost, int x, int y, int mx, int my) {
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(FURNACE);
        drawTexturedModalRect(x, y, 7, 83, 18, 18);
        stack(cost, x + 1, y + 1, mx, my, Integer.toString(MarketOffer.count(mc.player.inventory, cost)));
        if (mx >= x && mx < x + 18 && my >= y && my < y + 18) hovered = cost;
    }

    static String groupName(String key) {
        if (key.isEmpty()) return I18n.format("gui.villagermarket.all");
        if (key.startsWith("name:")) return key.substring(5);
        String translation = "gui.villagermarket.profession." + key.replace(':', '.');
        return I18n.hasKey(translation) ? I18n.format(translation) : key;
    }

    private void row(int x, int y, int w, boolean active, int mx, int my) {
        boolean hot = mx >= x && mx < x + w && my >= y && my < y + ROW;
        buttonFace(x, y, w, ROW, true, active || hot);
    }

    // Preserve both beveled edges when fitting the 200x20 vanilla widget to a shorter button.
    private void buttonFace(int x, int y, int w, int h, boolean enabled, boolean hot) {
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(WIDGETS);
        int v = enabled ? 66 : 46;
        int half = w / 2;
        drawTexturedModalRect(x, y, 0, v, half, h - 3);
        drawTexturedModalRect(x + half, y, 200 - half, v, half, h - 3);
        drawTexturedModalRect(x, y + h - 3, 0, v + 17, half, 3);
        drawTexturedModalRect(x + half, y + h - 3, 200 - half, v + 17, half, 3);
        if (enabled && hot) {
            drawRect(x, y, x + w, y + 1, 0xffffffff);
            drawRect(x, y + h - 1, x + w, y + h, 0xffffffff);
            drawRect(x, y + 1, x + 1, y + h - 1, 0xffffffff);
            drawRect(x + w - 1, y + 1, x + w, y + h - 1, 0xffffffff);
            drawRect(x + 1, y + 1, x + w - 1, y + h - 1, 0x0affffff);
        }
    }

    // 1.12 has no merchant row sprites. Draw the arrow and the out-of-stock cross.
    private void tradeArrow(int x, int y, boolean locked) {
        drawRect(x, y + 3, x + 5, y + 6, 0xffc6c6c6);
        for (int i = 0; i < 5; i++) {
            drawRect(x + 5 + i, y + i, x + 6 + i, y + 9 - i, 0xffc6c6c6);
        }
        if (locked) {
            for (int i = 0; i < 9; i++) {
                int r = Math.min(i, 8 - i);
                drawRect(x + 1 + r, y + i, x + 3 + r, y + i + 1, 0xff962300);
                drawRect(x + 8 - r, y + i, x + 10 - r, y + i + 1, 0xff962300);
            }
        }
    }

    private void stack(ItemStack stack, int x, int y, int mx, int my) {
        stack(stack, x, y, mx, my, null);
    }

    private void stack(ItemStack stack, int x, int y, int mx, int my, String count) {
        if (stack.isEmpty()) return;
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, x, y);
        itemRender.renderItemOverlayIntoGUI(fontRenderer, stack, x, y, count);
        RenderHelper.disableStandardItemLighting();
        if (mx >= x && mx < x + 16 && my >= y && my < y + 16) hovered = stack;
    }
}
