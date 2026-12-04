package net.modcrafters.minecraft.villagermarket.forge;

import net.modcrafters.minecraft.villagermarket.Constants;
import net.modcrafters.minecraft.villagermarket.menu.AutomatonOpening;
import net.modcrafters.minecraft.villagermarket.menu.OpeningData;
import net.modcrafters.minecraft.villagermarket.network.AutomatonPayloads;
import net.modcrafters.minecraft.villagermarket.network.CustomPacketPayload;
import net.modcrafters.minecraft.villagermarket.network.MarketPayloads;
import net.modcrafters.minecraft.villagermarket.trade.ListedOffer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

final class ForgeNetwork {
    private static final String VERSION = "1";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Constants.MOD_ID, "market"), () -> VERSION, VERSION::equals, VERSION::equals);

    static void register() {
        CHANNEL.messageBuilder(MarketPayloads.Trade.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeInt(p.villagerId()).writeInt(p.offerIndex()).writeInt(p.uses()))
                .decoder(b -> new MarketPayloads.Trade(b.readInt(), b.readInt(), b.readInt()))
                .consumerMainThread((p, ctx) -> MarketPayloads.handleTrade(ctx.get().getSender(), p)).add();
        CHANNEL.messageBuilder(AutomatonPayloads.Select.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeInt(p.villagerId()).writeInt(p.offerIndex()))
                .decoder(b -> new AutomatonPayloads.Select(b.readInt(), b.readInt()))
                .consumerMainThread((p, ctx) -> AutomatonPayloads.handleSelect(ctx.get().getSender(), p)).add();
        CHANNEL.messageBuilder(AutomatonPayloads.Redstone.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> {}).decoder(b -> new AutomatonPayloads.Redstone())
                .consumerMainThread((p, ctx) -> AutomatonPayloads.handleRedstone(ctx.get().getSender(), p)).add();
        CHANNEL.messageBuilder(AutomatonPayloads.Similar.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> {}).decoder(b -> new AutomatonPayloads.Similar())
                .consumerMainThread((p, ctx) -> AutomatonPayloads.handleSimilar(ctx.get().getSender(), p)).add();

        client(4, MarketPayloads.Offers.class, (p, b) -> writeOffers(b, p.offers()),
                b -> new MarketPayloads.Offers(readOffers(b)));
        client(5, AutomatonPayloads.Recipe.class, (p, b) -> b.writeItem(p.costA()).writeItem(p.costB()).writeItem(p.result()),
                b -> new AutomatonPayloads.Recipe(b.readItem(), b.readItem(), b.readItem()));
        client(6, AutomatonPayloads.Mode.class, (p, b) -> b.writeInt(p.mode()), b -> new AutomatonPayloads.Mode(b.readInt()));
        client(7, AutomatonPayloads.SimilarState.class, (p, b) -> b.writeBoolean(p.similar()),
                b -> new AutomatonPayloads.SimilarState(b.readBoolean()));
    }

    private static <T extends CustomPacketPayload> void client(int id, Class<T> type,
            BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder) {
        CHANNEL.messageBuilder(type, id, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(encoder).decoder(decoder)
                .consumerMainThread((payload, ctx) -> ForgeClient.receive(payload)).add();
    }

    static void write(FriendlyByteBuf buf, OpeningData data) {
        buf.writeBlockPos(data.pos());
        writeOffers(buf, data.offers());
    }

    static OpeningData readMarket(FriendlyByteBuf buf) {
        return new OpeningData(buf.readBlockPos(), readOffers(buf));
    }

    static void write(FriendlyByteBuf buf, AutomatonOpening data) {
        buf.writeBlockPos(data.pos());
        writeOffers(buf, data.offers());
        buf.writeItem(data.costA()).writeItem(data.costB()).writeItem(data.result());
        buf.writeInt(data.redstone()).writeBoolean(data.similar());
    }

    static AutomatonOpening readAutomaton(FriendlyByteBuf buf) {
        return new AutomatonOpening(buf.readBlockPos(), readOffers(buf), buf.readItem(), buf.readItem(), buf.readItem(),
                buf.readInt(), buf.readBoolean());
    }

    private static void writeOffers(FriendlyByteBuf buf, List<ListedOffer> offers) {
        buf.writeCollection(offers, (b, offer) -> {
            b.writeInt(offer.villagerId()).writeInt(offer.offerIndex());
            b.writeUtf(offer.groupKey());
            b.writeItem(offer.costA()).writeItem(offer.costB()).writeItem(offer.result());
            b.writeInt(offer.usesLeft()).writeInt(offer.maxUses());
        });
    }

    private static List<ListedOffer> readOffers(FriendlyByteBuf buf) {
        return buf.readList(b -> new ListedOffer(b.readInt(), b.readInt(), b.readUtf(),
                b.readItem(), b.readItem(), b.readItem(), b.readInt(), b.readInt()));
    }
}
