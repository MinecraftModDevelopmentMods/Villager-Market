package net.modcrafters.minecraft.villagermarket;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityXPOrb;
import net.modcrafters.minecraft.villagermarket.trade.StoredOrbs;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class AutomatonTile extends TileEntity implements ITickable {
    enum Power { IGNORED, POWERED, UNPOWERED }

    boolean stall;
    boolean similar;
    boolean lockEnabled;
    private UUID occupant;
    private double feetY;
    Power power = Power.IGNORED;
    MerchantRecipe armed;
    private int cooldown;
    private final StoredOrbs orbs = new StoredOrbs();

    final ItemStackHandler items = new ItemStackHandler(3) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return accepts(armed, slot, stack);
        }
        @Override protected void onContentsChanged(int slot) { markDirty(); }
    };

    static boolean accepts(MerchantRecipe recipe, int slot, ItemStack stack) {
        return recipe != null && (slot == 0 && MarketOffer.same(stack, recipe.getItemToBuy())
                || slot == 1 && MarketOffer.same(stack, recipe.getSecondItemToBuy()));
    }

    // Expose only the operations a hopper on this face can perform.
    private final class Port implements IItemHandler {
        private final boolean output;
        Port(boolean output) { this.output = output; }
        @Override public int getSlots() { return output ? 1 : 2; }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(output ? 2 : slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return !output && items.isItemValid(slot, stack);
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? items.insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return output && slot == 0 ? items.extractItem(2, amount, simulate) : ItemStack.EMPTY;
        }
    }

    private final Port input = new Port(false), output = new Port(true);

    @Override public boolean hasCapability(Capability<?> cap, EnumFacing face) {
        return cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(cap, face);
    }

    @Override public <T> T getCapability(Capability<T> cap, EnumFacing face) {
        if (cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(face == EnumFacing.DOWN ? output : input);
        }
        return super.getCapability(cap, face);
    }

    List<MarketOffer> offers() {
        return MarketSearch.offers(world, pos, stall, FakePlayerFactory.getMinecraft((WorldServer) world), occupant);
    }

    void setLock(boolean enabled) {
        lockEnabled = stall && enabled;
        if (!lockEnabled) bind(null);
        else holdOccupant();
        markDirty();
    }

    boolean holds(EntityVillager villager) {
        return villager.getUniqueID().equals(occupant);
    }

    private void bind(EntityVillager villager) {
        UUID next = villager == null ? null : villager.getUniqueID();
        if (Objects.equals(occupant, next)) return;
        occupant = next;
        feetY = villager == null ? 0 : villager.posY;
        markDirty();
        world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 2);
    }

    // The machine holds the position. Never persist NoAI or movement changes on the villager.
    private void holdOccupant() {
        Entity candidate;
        if (occupant == null) {
            List<MarketOffer> rows = offers();
            if (rows.isEmpty()) return;
            candidate = world.getEntityByID(rows.get(0).villager);
        } else {
            candidate = ((WorldServer) world).getEntityFromUuid(occupant);
        }
        if (!(candidate instanceof EntityVillager) || !candidate.isEntityAlive() || candidate.isRiding()) {
            bind(null);
            return;
        }
        EntityVillager v = (EntityVillager) candidate;
        double x = pos.getX() + .5, z = pos.getZ() + .5;
        double y = occupant == null ? v.posY : feetY;
        if (!(y >= pos.getY() + 1 && y < pos.getY() + 4) || v.getDistanceSq(x, y, z) > 1) {
            bind(null);
            return;
        }
        AxisAlignedBB box = v.getEntityBoundingBox().offset(x - v.posX, y - v.posY, z - v.posZ);
        // A new obstruction or a removed counter must not trap a villager in midair.
        if (world.collidesWithAnyBlock(box) || !world.collidesWithAnyBlock(box.offset(0, -.01, 0))) {
            bind(null);
            return;
        }
        bind(v);
        v.getNavigator().clearPath();
        v.motionX = v.motionY = v.motionZ = 0;
        v.setPosition(x, y, z);
    }

    // Tracking clients only need the identity for the local look-at effect.
    @Override public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        if (occupant != null) tag.setUniqueId("Occupant", occupant);
        return tag;
    }

    @Override public void handleUpdateTag(NBTTagCompound tag) {
        occupant = tag.hasUniqueId("Occupant") ? tag.getUniqueId("Occupant") : null;
    }

    @Override public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        handleUpdateTag(packet.getNbtCompound());
    }

    void arm(MerchantRecipe live) {
        armed = new MerchantRecipe(live.writeToTags());
        markDirty();
    }

    @Override public void update() {
        if (world.isRemote) return;
        if (stall && lockEnabled) {
            holdOccupant();
            if (occupant == null) return;
        }
        if (armed == null) return;
        if (power != Power.IGNORED && world.isBlockPowered(pos) != (power == Power.POWERED)) return;
        if (cooldown > 0) {
            cooldown--;
            markDirty();
            if (cooldown > 0) return;
        }
        ItemStack a = items.getStackInSlot(0), b = items.getStackInSlot(1), out = items.getStackInSlot(2);
        if (!accepts(armed, 0, a) || (armed.hasSecondItemToBuy() && !accepts(armed, 1, b))) return;
        if (!out.isEmpty() && (!MarketOffer.same(out, armed.getItemToSell()) || out.getCount() >= out.getMaxStackSize())) return;

        MarketOffer best = null;
        for (MarketOffer row : offers()) {
            MerchantRecipe r = row.recipe;
            if (row.remaining() == 0 || !MarketOffer.same(armed.getItemToBuy(), r.getItemToBuy())
                    || armed.hasSecondItemToBuy() != r.hasSecondItemToBuy()
                    || (r.hasSecondItemToBuy() && !MarketOffer.same(b, r.getSecondItemToBuy()))
                    || !MarketOffer.same(armed.getItemToSell(), r.getItemToSell())
                    || a.getCount() < r.getItemToBuy().getCount() || b.getCount() < r.getSecondItemToBuy().getCount()
                    || out.getCount() + r.getItemToSell().getCount() > Math.min(64, r.getItemToSell().getMaxStackSize())) continue;
            if (best == null || cheaper(r, best.recipe)) best = row;
            if (stall || !similar) break;
        }
        if (best == null) return;
        Entity merchant = world.getEntityByID(best.villager);
        if (!(merchant instanceof EntityVillager) || !merchant.isEntityAlive()) return;
        MerchantRecipe recipe = best.recipe;
        items.extractItem(0, recipe.getItemToBuy().getCount(), false);
        if (recipe.hasSecondItemToBuy()) items.extractItem(1, recipe.getSecondItemToBuy().getCount(), false);
        ItemStack result = recipe.getItemToSell().copy();
        result.grow(out.getCount());
        items.setStackInSlot(2, result);
        cooldown = 8;
        MarketSearch.complete((EntityVillager) merchant, recipe, orb -> {
            if (orbs.add(orb.getXpValue())) {
                orb.setDead();
                markDirty();
            }
        });
    }

    int orbCount() {
        return orbs.size();
    }

    void releaseOrbs(double x, double y, double z) {
        if (!world.isRemote && orbs.size() > 0) {
            orbs.release(value -> world.spawnEntity(new EntityXPOrb(world, x, y, z, value)));
            markDirty();
        }
    }

    private static boolean cheaper(MerchantRecipe a, MerchantRecipe b) {
        int first = Integer.compare(a.getItemToBuy().getCount(), b.getItemToBuy().getCount());
        return first < 0 || first == 0 && a.getSecondItemToBuy().getCount() < b.getSecondItemToBuy().getCount();
    }

    NBTTagCompound settings() {
        NBTTagCompound data = new NBTTagCompound();
        data.setString("Mode", stall ? "stall" : "village");
        data.setString("Redstone", power.name());
        data.setBoolean("Similar", similar);
        data.setBoolean("LockEnabled", lockEnabled);
        if (armed != null) data.setTag("Armed", armed.writeToTags());
        return data;
    }

    static Power readPower(NBTTagCompound data) {
        for (Power p : Power.values()) if (p.name().equals(data.getString("Redstone"))) return p;
        return Power.IGNORED;
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.merge(settings());
        if (occupant != null) {
            tag.setUniqueId("Occupant", occupant);
            tag.setDouble("FeetY", feetY);
        }
        tag.setIntArray("StoredOrbs", orbs.save());
        tag.setTag("Inventory", items.serializeNBT());
        tag.setInteger("Cooldown", cooldown);
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        stall = "stall".equals(tag.getString("Mode"));
        similar = tag.getBoolean("Similar");
        lockEnabled = stall && tag.getBoolean("LockEnabled");
        occupant = lockEnabled && tag.hasUniqueId("Occupant") ? tag.getUniqueId("Occupant") : null;
        feetY = tag.getDouble("FeetY");
        orbs.load(tag.getIntArray("StoredOrbs"));
        power = readPower(tag);
        armed = tag.hasKey("Armed", 10) ? new MerchantRecipe(tag.getCompoundTag("Armed")) : null;
        cooldown = Math.max(0, Math.min(8, tag.getInteger("Cooldown")));
        NBTTagCompound inventory = tag.getCompoundTag("Inventory");
        inventory.setInteger("Size", 3);
        items.deserializeNBT(inventory);
    }
}
