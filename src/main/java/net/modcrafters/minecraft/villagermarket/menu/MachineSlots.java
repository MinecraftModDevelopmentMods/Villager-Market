package net.modcrafters.minecraft.villagermarket.menu;

public final class MachineSlots {
    public static final int INPUT_A = 0;
    public static final int INPUT_B = 1;
    public static final int OUTPUT = 2;
    public static final int COUNT = 3;
    public static final int COOLDOWN = 8;
    public static final int LIST_H = 80;
    public static final int LIST_Y = 24;
    public static final int SHOW_Y = LIST_Y + LIST_H + 2;
    public static final int INPUT_X = 85;
    public static final int INPUT_Y = SHOW_Y + 24;
    public static final int ARROW_X = 123;
    public static final int ARROW_W = 24;
    public static final int ARROW_H = 17;
    public static final int OUTPUT_X = 151;
    public static final int OUTPUT_Y = INPUT_Y;
    public static final int REDSTONE_X = 228;
    public static final int REDSTONE_Y = SHOW_Y;
    public static final int REDSTONE_SIZE = 20;
    public static final int SIMILAR_SIZE = 20;
    public static final int SIMILAR_X = REDSTONE_X - 2 - SIMILAR_SIZE;
    public static final int SIMILAR_Y = REDSTONE_Y;
    public static final int INV_X = 48;
    public static final int INV_Y = INPUT_Y + 23;
    public static final int HOTBAR_Y = INV_Y + 58;
    public static final int XP_X = 100;
    public static final int XP_Y = SHOW_Y;
    public static final int XP_WIDTH = 102;
    public static final int HEIGHT = HOTBAR_Y + 22;

    private MachineSlots() {
    }
}
