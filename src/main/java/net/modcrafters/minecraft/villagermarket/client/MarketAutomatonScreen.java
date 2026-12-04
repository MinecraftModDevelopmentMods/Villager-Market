package net.modcrafters.minecraft.villagermarket.client;

import net.modcrafters.minecraft.villagermarket.block.entity.RedstoneMode;
import net.modcrafters.minecraft.villagermarket.menu.MachineSlots;
import net.modcrafters.minecraft.villagermarket.search.JobSites;
import net.modcrafters.minecraft.villagermarket.menu.MarketAutomatonMenu;
import net.modcrafters.minecraft.villagermarket.network.AutomatonPayloads;
import net.modcrafters.minecraft.villagermarket.network.MarketPayloads;
import net.modcrafters.minecraft.villagermarket.platform.Services;
import net.modcrafters.minecraft.villagermarket.trade.ListedOffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public class MarketAutomatonScreen extends AbstractContainerScreen<MarketAutomatonMenu> {
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier FURNACE = Identifier.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final Identifier SIMILAR = Identifier.fromNamespaceAndPath("villagermarket", "similar");
    private static final Identifier SCROLLER = Identifier.withDefaultNamespace("widget/scroller");
    private static final Identifier SCROLLER_BACKGROUND = Identifier.withDefaultNamespace("widget/scroller_background");
    private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final int PANEL = 0xFFC6C6C6;
    private static final int BORDER = 0xFF222222;
    private static final int ROW = 0xFF656565;
    private static final int LABEL = 0xFF404040;
    private static final int BUTTON_TEXT = 0xFFFFFFFF;
    private static final int SLASH = 0xFFCC3333;
    private static final ItemStack REDSTONE_DUST = new ItemStack(Items.REDSTONE);
    private static final ItemStack REDSTONE_TORCH = new ItemStack(Items.REDSTONE_TORCH);
    private final MarketScreenLogic logic = new MarketScreenLogic();
    private ItemStack hovered = ItemStack.EMPTY;
    private Component tip = Component.empty();

    public MarketAutomatonScreen(MarketAutomatonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MarketScreenLogic.WIDTH, MachineSlots.HEIGHT);
        logic.listY = MachineSlots.LIST_Y;
        logic.listHeight = MachineSlots.LIST_H;
        logic.showY = MachineSlots.SHOW_Y;
    }

    public static void apply(AutomatonPayloads.Recipe payload) {
        if (Minecraft.getInstance().gui.screen() instanceof MarketAutomatonScreen screen) {
            screen.getMenu().arm(payload.costA(), payload.costB(), payload.result());
        }
    }

    public static void applyMode(AutomatonPayloads.Mode payload) {
        if (Minecraft.getInstance().gui.screen() instanceof MarketAutomatonScreen screen) {
            screen.getMenu().redstone(RedstoneMode.byId(payload.mode()));
        }
    }

    public static void applySimilar(AutomatonPayloads.SimilarState payload) {
        if (Minecraft.getInstance().gui.screen() instanceof MarketAutomatonScreen screen) {
            screen.getMenu().similar(payload.similar());
        }
    }

    public static void applyOffers(MarketPayloads.Offers payload) {
        if (Minecraft.getInstance().gui.screen() instanceof MarketAutomatonScreen screen) {
            screen.getMenu().replace(payload.offers());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        bind();
        int left = this.leftPos;
        int top = this.topPos;
        hovered = ItemStack.EMPTY;
        tip = Component.empty();
        drawPanel(graphics, left, top);
        graphics.text(font, font.plainSubstrByWidth(title.getString(), 168), left + 8, top + 8, LABEL, false);
        String mode = logic.singleVillager ? "workstation" : "village";
        drawButton(graphics, left + 178, top + 2, 70, Component.translatable("gui.villagermarket." + mode), BUTTON);
        if (inside(mouseX, mouseY, left + 178, top + 2, 70, 20)) {
            tip = Component.translatable("gui.villagermarket." + mode + ".tip");
        }
        if (!logic.singleVillager) {
            List<String> groups = logic.groups(this.menu.offers());
            graphics.enableScissor(left + MarketScreenLogic.GROUP_X, top + logic.listY,
                    left + MarketScreenLogic.GROUP_X + MarketScreenLogic.GROUP_W, top + logic.listY + logic.listHeight);
            drawGroup(graphics, left, top, 0, logic.selectedGroup.isEmpty(), Component.translatable("gui.villagermarket.all"));
            for (int i = 0; i < groups.size(); i++) {
                drawGroup(graphics, left, top, i + 1, groups.get(i).equals(logic.selectedGroup), VillagerMarketScreen.groupLabel(groups.get(i)));
            }
            graphics.disableScissor();
        }
        Inventory inventory = this.minecraft.player.getInventory();
        List<ListedOffer> shown = logic.visible(this.menu.offers(), inventory);
        logic.fitOffer(shown.size());
        int offerX = logic.offerX();
        int offerW = logic.offerWidth(shown.size());
        graphics.enableScissor(left + offerX, top + logic.listY,
                left + offerX + offerW, top + logic.listY + logic.listHeight);
        for (int i = logic.offerScroll; i < shown.size(); i++) {
            int y = top + logic.listY + (i - logic.offerScroll) * MarketScreenLogic.OFFER_ROW;
            if (y + MarketScreenLogic.OFFER_ROW > top + logic.listY + logic.listHeight) {
                break;
            }
            drawOffer(graphics, shown.get(i), left + offerX, y, offerW, mouseX, mouseY);
        }
        graphics.disableScissor();
        drawOfferBar(graphics, left, top, shown.size());
        if (!logic.singleVillager) {
            drawSimilar(graphics, left, top, mouseX, mouseY);
        }
        Component show = Component.translatable(logic.showAll ? "gui.villagermarket.show_all" : "gui.villagermarket.available");
        int buttonY = top + MachineSlots.SHOW_Y;
        boolean showHot = inside(mouseX, mouseY, left + MarketScreenLogic.SHOW_X, buttonY, MarketScreenLogic.SHOW_W, 20);
        drawButton(graphics, left + MarketScreenLogic.SHOW_X, buttonY, MarketScreenLogic.SHOW_W, show,
                showHot ? BUTTON_HIGHLIGHTED : BUTTON);
        int count = menu.orbCount();
        Component collect = Component.translatable(count == 1 ? "gui.villagermarket.collect_one" : "gui.villagermarket.collect", count);
        if (font.width(collect) > MachineSlots.XP_WIDTH - 4) {
            collect = Component.translatable("gui.villagermarket.collect_short", count);
        }
        boolean xpHot = inside(mouseX, mouseY, left + MachineSlots.XP_X, buttonY, MachineSlots.XP_WIDTH, 20);
        drawButton(graphics, left + MachineSlots.XP_X, buttonY, MachineSlots.XP_WIDTH, collect,
                count == 0 ? BUTTON_DISABLED : xpHot ? BUTTON_HIGHLIGHTED : BUTTON);
        if (!menu.result().isEmpty()) {
            drawRecipe(graphics, menu.costA(), menu.costB(), menu.result(), left + 8, top + MachineSlots.INPUT_Y, mouseX, mouseY);
        }
        for (var slot : menu.slots) {
            drawSlot(graphics, left + slot.x - 1, top + slot.y - 1);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, FURNACE, left + MachineSlots.ARROW_X, top + MachineSlots.INPUT_Y, 79, 34, MachineSlots.ARROW_W, MachineSlots.ARROW_H, 256, 256);
        drawRedstone(graphics, left, top, mouseX, mouseY);
    }

    private void drawPanel(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, PANEL);
    }

    private void drawGroup(GuiGraphicsExtractor graphics, int left, int top, int index, boolean selected, Component label) {
        int x = left + MarketScreenLogic.GROUP_X;
        int y = top + logic.listY + (index - logic.groupScroll) * MarketScreenLogic.GROUP_ROW;
        if (y + MarketScreenLogic.GROUP_ROW <= top + logic.listY || y >= top + logic.listY + logic.listHeight) {
            return;
        }
        graphics.fill(x, y, x + MarketScreenLogic.GROUP_W, y + 19, selected ? 0xFF41624B : ROW);
        graphics.text(font, font.plainSubstrByWidth(label.getString(), 81), x + 3, y + 6, BUTTON_TEXT, true);
    }

    private void drawRecipe(GuiGraphicsExtractor graphics, ItemStack a, ItemStack b, ItemStack result, int x, int y, int mouseX, int mouseY) {
        drawStack(graphics, a, x, y, mouseX, mouseY);
        drawStack(graphics, b, x + 19, y, mouseX, mouseY);
        graphics.text(font, ">", x + 38, y + 4, BUTTON_TEXT, true);
        drawStack(graphics, result, x + 47, y, mouseX, mouseY);
    }

    private void drawOffer(GuiGraphicsExtractor graphics, ListedOffer offer, int x, int y, int width, int mouseX, int mouseY) {
        boolean hot = inside(mouseX, mouseY, x, y, width, 19);
        graphics.fill(x, y, x + width, y + 19, hot ? 0xFF555577 : ROW);
        drawRecipe(graphics, offer.costA(), offer.costB(), offer.result(), x + 3, y + 2, mouseX, mouseY);
        Component uses = offer.usesLeft() > 0
                ? Component.translatable("gui.villagermarket.max_uses", offer.usesLeft())
                : Component.translatable("gui.villagermarket.locked");
        graphics.text(this.font, uses, x + width - 4 - font.width(uses), y + 6, BUTTON_TEXT, true);
    }

    private void drawOfferBar(GuiGraphicsExtractor graphics, int left, int top, int count) {
        if (!logic.offerBar(count)) {
            return;
        }
        int x = left + MarketScreenLogic.BAR_X;
        int y = top + logic.listY;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER_BACKGROUND, x, y, MarketScreenLogic.BAR_W, logic.listHeight);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER, x, top + logic.offerThumbY(count), MarketScreenLogic.BAR_W, logic.offerThumbH(count));
    }

    private void blitButton(GuiGraphicsExtractor graphics, Identifier state, int x, int y, int width) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, state == BUTTON_DISABLED ? BUTTON_DISABLED : BUTTON, x, y, width, 20);
        if (state == BUTTON_HIGHLIGHTED) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + 19, 0x66596ED6);
        }
    }

    private void drawButton(GuiGraphicsExtractor graphics, int x, int y, int width, Component label, Identifier state) {
        blitButton(graphics, state, x, y, width);
        int color = state == BUTTON_DISABLED ? 0xFFA0A0A0 : state == BUTTON_HIGHLIGHTED ? 0xFFFFFFA0 : BUTTON_TEXT;
        graphics.text(font, label, x + (width - font.width(label)) / 2, y + 6, color, true);
    }

    private void drawSimilar(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        int x = left + MachineSlots.SIMILAR_X;
        int y = top + MachineSlots.SIMILAR_Y;
        boolean hot = this.menu.similar() || inside(mouseX, mouseY, x, y, MachineSlots.SIMILAR_SIZE, MachineSlots.SIMILAR_SIZE);
        blitButton(graphics, hot ? BUTTON_HIGHLIGHTED : BUTTON, x, y, MachineSlots.SIMILAR_SIZE);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SIMILAR, x + 2, y + 2, 16, 16);
        if (inside(mouseX, mouseY, x, y, MachineSlots.SIMILAR_SIZE, MachineSlots.SIMILAR_SIZE)) {
            tip = Component.translatable(this.menu.similar() ? "gui.villagermarket.similar.on" : "gui.villagermarket.similar.off");
        }
    }

    private void drawRedstone(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        int x = left + MachineSlots.REDSTONE_X;
        int y = top + MachineSlots.REDSTONE_Y;
        int size = MachineSlots.REDSTONE_SIZE;
        boolean hot = inside(mouseX, mouseY, x, y, size, size);
        blitButton(graphics, hot ? BUTTON_HIGHLIGHTED : BUTTON, x, y, size);
        RedstoneMode mode = this.menu.redstone();
        graphics.item(mode == RedstoneMode.UNPOWERED ? REDSTONE_TORCH : REDSTONE_DUST, x + 2, y + 2);
        if (mode == RedstoneMode.IGNORED) {
            graphics.nextStratum();
            for (int step = 0; step < 12; step++) {
                graphics.fill(x + 3 + step, y + 4 + step, x + 6 + step, y + 7 + step, SLASH);
            }
        }
        if (hot) {
            tip = mode.label();
        }
    }

    private void drawSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, x, y, 18, 18);
    }

    private void drawStack(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.item(stack, x, y);
        graphics.itemDecorations(this.font, stack, x, y);
        if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            hovered = stack;
        }
    }

    private void bind() {
        logic.singleVillager = this.minecraft.level != null
                && JobSites.workstation(this.minecraft.level.getBlockState(this.menu.pos().above()));
    }

    private boolean similarHit(double mouseX, double mouseY) {
        return !logic.singleVillager && inside((int) mouseX, (int) mouseY, this.leftPos + MachineSlots.SIMILAR_X, this.topPos + MachineSlots.SIMILAR_Y, MachineSlots.SIMILAR_SIZE, MachineSlots.SIMILAR_SIZE);
    }

    private boolean redstoneHit(double mouseX, double mouseY) {
        return inside((int) mouseX, (int) mouseY, this.leftPos + MachineSlots.REDSTONE_X, this.topPos + MachineSlots.REDSTONE_Y, MachineSlots.REDSTONE_SIZE, MachineSlots.REDSTONE_SIZE);
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, hovered, mouseX, mouseY);
        } else if (!tip.getString().isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        bind();
        if (event.button() == 0 && inside(event.x(), event.y(), leftPos + MachineSlots.XP_X, topPos + MachineSlots.XP_Y, MachineSlots.XP_WIDTH, 20)) {
            if (menu.orbCount() > 0) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MarketAutomatonMenu.COLLECT);
            return true;
        }
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        if (similarHit(event.x(), event.y())) {
            Services.PLATFORM.sendToServer(new AutomatonPayloads.Similar());
            return true;
        }
        if (redstoneHit(event.x(), event.y())) {
            Services.PLATFORM.sendToServer(new AutomatonPayloads.Redstone());
            return true;
        }
        MarketScreenLogic.Click click = logic.browse(event.x(), event.y(), this.leftPos, this.topPos, this.menu.offers(), this.minecraft.player.getInventory());
        if (click == MarketScreenLogic.Click.GROUP || click == MarketScreenLogic.Click.TOGGLE) logic.offerScroll = 0;
        if (click == MarketScreenLogic.Click.OFFER && logic.selected != null) {
            Services.PLATFORM.sendToServer(new AutomatonPayloads.Select(logic.selected.villagerId(), logic.selected.offerIndex()));
        }
        return click != MarketScreenLogic.Click.NONE || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        logic.dragBar((int) event.y() - this.topPos, logic.visible(this.menu.offers(), this.minecraft.player.getInventory()).size());
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        logic.releaseBar();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        bind();
        List<ListedOffer> shown = logic.visible(this.menu.offers(), this.minecraft.player.getInventory());
        logic.scroll(mouseX, mouseY, this.leftPos, this.topPos, scrollY, shown.size(), logic.groups(this.menu.offers()).size());
        return true;
    }
}
