package net.modcrafters.minecraft.villagermarket;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

final class MarketNetwork {
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("villagermarket");

    static void register() {
        CHANNEL.registerMessage((Buy request, MessageContext context) -> {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (!(player.openContainer instanceof MarketContainer)) return;
                MarketContainer menu = (MarketContainer) player.openContainer;
                if (request.window != menu.windowId || !menu.canInteractWith(player)) return;
                if (menu.buy(player, request.villager, request.index, request.count) > 0) {
                    player.sendContainerToPlayer(player.inventoryContainer);
                }
                refresh(player, menu);
            });
            return null;
        }, Buy.class, 0, Side.SERVER);
        CHANNEL.registerMessage((Control request, MessageContext context) -> {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (!(player.openContainer instanceof AutomatonContainer)) return;
                AutomatonContainer menu = (AutomatonContainer) player.openContainer;
                if (request.window == menu.windowId) menu.act(player, request.revision, request.action);
            });
            return null;
        }, Control.class, 2, Side.SERVER);
        CHANNEL.registerMessage((Offers message, MessageContext context) -> {
            receive(message);
            return null;
        }, Offers.class, 1, Side.CLIENT);
    }

    @SideOnly(Side.CLIENT)
    private static void receive(Offers message) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.player == null || client.player.openContainer.windowId != message.window) return;
            if (client.currentScreen instanceof AutomatonScreen) {
                ((AutomatonScreen) client.currentScreen).replace(message.data, message.revision);
            } else if (client.currentScreen instanceof MarketScreen) {
                ((MarketScreen) client.currentScreen).replace(message.data.getTagList("offers", 10));
            }
        });
    }

    static void refresh(EntityPlayerMP player, MarketContainer menu) {
        Offers message = new Offers();
        message.window = menu.windowId;
        NBTTagList rows = new NBTTagList();
        for (MarketOffer row : menu.scan(player)) rows.appendTag(row.save());
        message.data = new NBTTagCompound();
        message.data.setTag("offers", rows);
        CHANNEL.sendTo(message, player);
    }

    static void state(EntityPlayerMP player, int window, int revision, NBTTagCompound data) {
        Offers message = new Offers();
        message.window = window;
        message.revision = revision;
        message.data = data;
        CHANNEL.sendTo(message, player);
    }

    static void control(AutomatonContainer menu, int action) {
        Control request = new Control();
        request.window = menu.windowId;
        request.revision = menu.revision;
        request.action = action;
        CHANNEL.sendToServer(request);
    }

    public static final class Control implements IMessage {
        int window, revision, action;

        @Override public void toBytes(ByteBuf buf) {
            buf.writeInt(window).writeInt(revision).writeInt(action);
        }

        @Override public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            revision = buf.readInt();
            action = buf.readInt();
        }
    }

    static void buy(int window, MarketOffer offer, int count) {
        Buy request = new Buy();
        request.window = window;
        request.villager = offer.villager;
        request.index = offer.index;
        request.count = count;
        CHANNEL.sendToServer(request);
    }

    public static final class Buy implements IMessage {
        int window, villager, index, count;

        @Override public void toBytes(ByteBuf buf) {
            buf.writeInt(window).writeInt(villager).writeInt(index).writeInt(count);
        }

        @Override public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            villager = buf.readInt();
            index = buf.readInt();
            count = buf.readInt();
        }
    }

    public static final class Offers implements IMessage {
        int window, revision;
        NBTTagCompound data;

        @Override public void toBytes(ByteBuf buf) {
            buf.writeInt(window).writeInt(revision);
            ByteBufUtils.writeTag(buf, data);
        }

        @Override public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            revision = buf.readInt();
            data = ByteBufUtils.readTag(buf);
        }
    }
}
