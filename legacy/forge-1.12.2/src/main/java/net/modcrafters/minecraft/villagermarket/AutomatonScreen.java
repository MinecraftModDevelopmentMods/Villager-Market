package net.modcrafters.minecraft.villagermarket;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiLockIconButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.village.MerchantRecipe;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

final class AutomatonScreen extends GuiContainer {
    private static final ResourceLocation FURNACE = new ResourceLocation("textures/gui/container/furnace.png");
    private static final ResourceLocation SIMILAR = new ResourceLocation(VillagerMarket.ID, "textures/gui/sprites/similar.png");
    private static final ItemStack DUST = new ItemStack(Items.REDSTONE);
    private static final ItemStack TORCH = new ItemStack(Blocks.REDSTONE_TORCH);
    private static final int LIST_Y = 24, BUTTON_Y = LIST_Y + 82;
    private final AutomatonContainer menu;
    private final List<String> groups = new ArrayList<>();
    private final List<MarketOffer> offers = new ArrayList<>();
    private String group = "";
    private boolean stall, lockEnabled, similar, showAll = true;
    private int groupScroll, scroll;
    private AutomatonTile.Power redstone = AutomatonTile.Power.IGNORED;
    private GuiButton mode, filter, match, power, collect;
    private GuiLockIconButton lock;
    private int orbCount;
    private ItemStack hovered = ItemStack.EMPTY;

    AutomatonScreen(AutomatonContainer menu) {
        super(menu);
        this.menu = menu;
        xSize = 256;
        ySize = AutomatonContainer.MACHINE_Y + 103;
    }

    @Override public void initGui() {
        super.initGui();
        mode = addButton(new GuiButton(0, guiLeft + 178, guiTop + 2, 70, 20, ""));
        lock = addButton(new GuiLockIconButton(5, guiLeft + 154, guiTop + 2));
        lock.visible = stall;
        filter = addButton(new GuiButton(1, guiLeft + 8, guiTop + BUTTON_Y, 88, 20, ""));
        collect = addButton(new GuiButton(4, guiLeft + 100, guiTop + BUTTON_Y, 102, 20, ""));
        match = addButton(new GuiButton(2, guiLeft + 206, guiTop + BUTTON_Y, 20, 20, "") {
            @Override protected int getHoverState(boolean over) {
                return super.getHoverState(over || similar);
            }
        });
        power = addButton(new GuiButton(3, guiLeft + 228, guiTop + BUTTON_Y, 20, 20, ""));
    }

    private static String label(String key, Object... args) {
        return I18n.format("gui.villagermarket." + key, args);
    }

    void replace(NBTTagCompound data, int revision) {
        int previous = offers.isEmpty() ? -1 : offers.get(0).villager;
        boolean wasStall = stall;
        menu.revision = revision;
        stall = "stall".equals(data.getString("Mode"));
        lockEnabled = data.getBoolean("LockEnabled");
        similar = data.getBoolean("Similar");
        orbCount = data.getInteger("OrbCount");
        menu.armed = data.hasKey("Armed", 10) ? new MerchantRecipe(data.getCompoundTag("Armed")) : null;
        redstone = AutomatonTile.readPower(data);
        updateButtons();
        offers.clear();

        TreeSet<String> names = new TreeSet<>();
        NBTTagList rows = data.getTagList("offers", 10);
        for (int i = 0; i < rows.tagCount(); i++) {
            MarketOffer row = new MarketOffer(rows.getCompoundTagAt(i));
            offers.add(row);
            names.add(row.group);
        }
        if (wasStall != stall || stall && (offers.isEmpty() || previous != offers.get(0).villager)) scroll = 0;
        if (!stall) {
            groups.clear();
            groups.add("");
            groups.addAll(names);
            if (!names.contains(group)) group = "";
            groupScroll = clamp(groupScroll, groups.size());
        }
    }

    private void updateButtons() {
        mode.displayString = label(stall ? "stall" : "village");
        lock.visible = stall;
        lock.setLocked(lockEnabled);
        match.visible = !stall;
        collect.enabled = orbCount > 0;
        collect.displayString = label(orbCount == 1 ? "collect_one" : "collect", orbCount);
        if (fontRenderer.getStringWidth(collect.displayString) > 98) {
            collect.displayString = label("collect_short", orbCount);
        }
    }

    String title() {
        if (!stall) return I18n.format("tile.villagermarket_market_automaton.name");
        return offers.isEmpty() ? label("empty") : MarketScreen.groupName(offers.get(0).group);
    }

    private int left() { return stall ? 8 : 100; }
    private static int clamp(int n, int size) { return Math.max(0, Math.min(n, size - 4)); }

    private List<MarketOffer> visible() {
        List<MarketOffer> rows = new ArrayList<>();
        for (MarketOffer offer : offers) {
            if (!stall && !group.isEmpty() && !group.equals(offer.group)) continue;
            if (showAll || offer.affordable(mc.player.inventory) > 0) rows.add(offer);
        }
        scroll = clamp(scroll, rows.size());
        return rows;
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button == filter) {
            showAll = !showAll;
            scroll = 0;
        } else if (button == mode) MarketNetwork.control(menu, AutomatonContainer.MODE);
        else if (button == lock) MarketNetwork.control(menu, AutomatonContainer.LOCK);
        else if (button == match) MarketNetwork.control(menu, AutomatonContainer.SIMILAR);
        else if (button == collect) MarketNetwork.control(menu, AutomatonContainer.COLLECT);
        else if (button == power) MarketNetwork.control(menu, AutomatonContainer.POWER);
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        int local = x - guiLeft, top = y - guiTop - LIST_Y;
        if (button == 0 && top >= 0 && top < 80 && local >= 8 && local < 248) {
            int row = top / 20;
            if (!stall && local < 96 && row + groupScroll < groups.size()) {
                group = groups.get(row + groupScroll);
                scroll = 0;
            } else if (local >= left()) {
                List<MarketOffer> rows = visible();
                if (row + scroll < rows.size()) MarketNetwork.control(menu, offers.indexOf(rows.get(row + scroll)));
            }
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int delta = Integer.signum(Mouse.getEventDWheel());
        int x = Mouse.getEventX() * width / mc.displayWidth - guiLeft;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1 - guiTop;
        if (delta == 0 || y < LIST_Y || y >= LIST_Y + 80 || x < 8 || x >= 248) return;
        if (!stall && x < 96) groupScroll = clamp(groupScroll - delta, groups.size());
        if (x >= left()) scroll = clamp(scroll - delta, visible().size());
    }

    @Override public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        hovered = ItemStack.EMPTY;
        updateButtons();
        filter.displayString = label(showAll ? "show_all" : "available");
        super.drawScreen(x, y, ticks);
        renderHoveredToolTip(x, y);
        if (!hovered.isEmpty()) renderToolTip(hovered, x, y);
        if (power.isMouseOver()) drawHoveringText(label("redstone." + redstone.name().toLowerCase(Locale.ROOT)), x, y);
        if (lock.visible && isPointInRegion(lock.x - guiLeft, lock.y - guiTop, 20, 20, x, y)) {
            String action = lockEnabled ? "unlock" : "lock";
            drawHoveringText(java.util.Arrays.asList(label(action), label(action + ".tip")), x, y);
        }
        if (mode.isMouseOver()) drawHoveringText(label("column"), x, y);
        if (match.visible && match.isMouseOver()) drawHoveringText(label(similar ? "similar.on" : "similar.off"), x, y);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float ticks, int mx, int my) {
        int x = guiLeft, y = guiTop;
        drawRect(x, y, x + xSize, y + ySize, 0xff222222);
        drawRect(x + 1, y + 1, x + xSize - 1, y + ySize - 1, 0xffc6c6c6);
        fontRenderer.drawString(fontRenderer.trimStringToWidth(title(), stall ? 142 : 168), x + 8, y + 8, 0x404040);
        List<MarketOffer> rows = visible();
        for (int i = 0; i < 4; i++) {
            int t = y + LIST_Y + i * 20;
            if (!stall && groupScroll + i < groups.size()) {
                String key = groups.get(groupScroll + i);
                drawRect(x + 8, t, x + 96, t + 19, key.equals(group) ? 0xff41624b : 0xff656565);
                fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(MarketScreen.groupName(key), 81),
                        x + 11, t + 6, 0xffffff);
            }
            if (scroll + i >= rows.size()) continue;
            MarketOffer row = rows.get(scroll + i);
            int l = x + left();
            drawRect(l, t, x + 248, t + 19, mx >= l && mx < x + 248 && my >= t && my < t + 19 ? 0xff555577 : 0xff656565);
            recipe(row.recipe, l + 3, t + 2, mx, my);
            String count = row.remaining() == 0 ? label("locked") : label("max_uses", row.remaining());
            fontRenderer.drawStringWithShadow(count, x + 244 - fontRenderer.getStringWidth(count), t + 6, 0xffffff);
        }
        int machineY = y + AutomatonContainer.MACHINE_Y;
        if (menu.armed != null) recipe(menu.armed, x + 8, machineY, mx, my);
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(FURNACE);
        // First inventory slot in the vanilla furnace, including its recessed border.
        for (net.minecraft.inventory.Slot slot : menu.inventorySlots) {
            drawTexturedModalRect(x + slot.xPos - 1, y + slot.yPos - 1, 7, 83, 18, 18);
        }
        drawTexturedModalRect(x + 123, machineY, 79, 34, 24, 17);
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        int y = BUTTON_Y + 2;
        GlStateManager.disableLighting();
        GlStateManager.color(1, 1, 1, 1);
        if (match.visible) {
            mc.getTextureManager().bindTexture(SIMILAR);
            drawModalRectWithCustomSizedTexture(match.x + 2 - guiLeft, y, 0, 0, 16, 16, 16, 16);
        }
        int x = power.x + 2 - guiLeft;
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(redstone == AutomatonTile.Power.UNPOWERED ? TORCH : DUST, x, y);
        RenderHelper.disableStandardItemLighting();
        if (redstone == AutomatonTile.Power.IGNORED) {
            GlStateManager.disableDepth();
            for (int i = 0; i < 12; i++) {
                drawRect(x + 1 + i, y + 2 + i, x + 4 + i, y + 5 + i, 0xffcc3333);
            }
            GlStateManager.enableDepth();
        }
    }

    private void recipe(MerchantRecipe recipe, int x, int y, int mx, int my) {
        stack(recipe.getItemToBuy(), x, y, mx, my);
        stack(recipe.getSecondItemToBuy(), x + 19, y, mx, my);
        fontRenderer.drawStringWithShadow(">", x + 38, y + 4, 0xffffff);
        stack(recipe.getItemToSell(), x + 47, y, mx, my);
    }

    private void stack(ItemStack stack, int x, int y, int mx, int my) {
        if (stack.isEmpty()) return;
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, x, y);
        itemRender.renderItemOverlayIntoGUI(fontRenderer, stack, x, y, null);
        RenderHelper.disableStandardItemLighting();
        if (mx >= x && mx < x + 16 && my >= y && my < y + 16) hovered = stack;
    }
}
