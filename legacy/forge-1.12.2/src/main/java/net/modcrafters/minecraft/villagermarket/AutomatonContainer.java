package net.modcrafters.minecraft.villagermarket;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import java.util.List;

final class AutomatonContainer extends Container {
    static final int MODE = -1, POWER = -2, SIMILAR = -3, COLLECT = -4, LOCK = -5;
    static final int MACHINE_Y = 130;
    private final EntityPlayer owner;
    private final AutomatonTile tile;
    private boolean watching;
    private NBTTagCompound last;
    int revision;
    MerchantRecipe armed;

    AutomatonContainer(EntityPlayer player, AutomatonTile tile) {
        owner = player;
        this.tile = tile;
        ItemStackHandler slots = tile == null ? new ItemStackHandler(3) : tile.items;
        for (int i = 0; i < 3; i++) {
            final int index = i;
            addSlotToContainer(new SlotItemHandler(slots, i, i == 2 ? 151 : 85 + i * 18, MACHINE_Y) {
                @Override public void onSlotChanged() {
                    if (tile != null) tile.markDirty();
                }
                @Override public boolean isItemValid(ItemStack stack) {
                    return AutomatonTile.accepts(tile == null ? armed : tile.armed, index, stack);
                }
            });
        }
        for (int i = 0; i < 36; i++) {
            addSlotToContainer(new Slot(player.inventory, (i + 9) % 36, 48 + i % 9 * 18,
                    i < 27 ? MACHINE_Y + 23 + i / 9 * 18 : MACHINE_Y + 81));
        }
    }

    @Override public boolean canInteractWith(EntityPlayer player) {
        if (owner != player) return false;
        if (tile == null) return player.world.isRemote;
        BlockPos pos = tile.getPos();
        return !tile.isInvalid() && player.world == tile.getWorld() && player.world.isBlockLoaded(pos)
                && player.world.getTileEntity(pos) == tile && player.world.getBlockState(pos).getBlock() == VillagerMarket.AUTOMATON
                && player.getDistanceSq(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64;
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        ItemStack stack = slot.getStack();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (index < 3) {
            if (!mergeItemStack(stack, 3, 39, true)) return ItemStack.EMPTY;
        } else {
            for (int i = 0; i < 2 && !stack.isEmpty(); i++) {
                if (getSlot(i).isItemValid(stack)) mergeItemStack(stack, i, i + 1, false);
            }
        }
        if (before.getCount() == stack.getCount()) return ItemStack.EMPTY;
        slot.putStack(stack.isEmpty() ? ItemStack.EMPTY : stack);
        slot.onTake(player, stack);
        return before;
    }

    void startWatching() {
        watching = true;
        detectAndSendChanges();
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (!watching) return;
        NBTTagCompound state = changes();
        if (state != null) MarketNetwork.state((EntityPlayerMP) owner, windowId, revision, state);
    }

    NBTTagCompound changes() {
        if (owner.openContainer != this || !canInteractWith(owner)) return null;
        NBTTagCompound state = snapshot(tile.offers());
        if (state.equals(last)) return null;
        last = state;
        revision++;
        return state;
    }

    private NBTTagCompound snapshot(List<MarketOffer> rows) {
        NBTTagCompound state = tile.settings();
        state.setInteger("OrbCount", tile.orbCount());
        NBTTagList offers = new NBTTagList();
        for (MarketOffer row : rows) offers.appendTag(row.save());
        state.setTag("offers", offers);
        return state;
    }

    // An offer index is meaningful only for this viewer's exact snapshot.
    void act(EntityPlayerMP player, int seen, int action) {
        if (player.openContainer != this || !canInteractWith(player) || last == null || seen != revision) return;
        if (action == COLLECT) {
            if (!player.isSpectator()) tile.releaseOrbs(player.posX, player.posY, player.posZ);
        } else if (action >= 0) {
            List<MarketOffer> live = tile.offers();
            if (action >= live.size() || !last.equals(snapshot(live))) return;
            tile.arm(live.get(action).recipe);
        } else {
            if (player.isSpectator() || tile.stall != "stall".equals(last.getString("Mode"))) return;
            if (action == MODE) {
                tile.stall = !tile.stall;
                if (!tile.stall) tile.setLock(false);
            } else if (action == LOCK && tile.stall) {
                if (tile.lockEnabled != last.getBoolean("LockEnabled")) return;
                tile.setLock(!tile.lockEnabled);
            } else if (action == POWER) {
                AutomatonTile.Power[] values = AutomatonTile.Power.values();
                tile.power = values[(tile.power.ordinal() + 1) % values.length];
            } else if (action == SIMILAR && !tile.stall) tile.similar = !tile.similar;
            else return;
            tile.markDirty();
        }
    }
}
