package net.modcrafters.minecraft.villagermarket.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class ForgeTestPlayer {
    private ForgeTestPlayer() {
    }

    public static ServerPlayer create(ServerLevel level) {
        UUID id = UUID.randomUUID();
        GameProfile profile = new GameProfile(id, "market-" + id.toString().substring(0, 8));
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile);
        // Forge initializes the player's channel during login. Vanilla's mock has no channel on 1.20.1.
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        return player;
    }
}
