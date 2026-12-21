package dev.ftb.mods.ftbultimine.net;

import dev.architectury.networking.NetworkManager;
import dev.ftb.mods.ftbultimine.FTBUltimine;
import dev.ftb.mods.ftbultimine.api.FTBUltimineAPI;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sent by the client when a per-shape hotkey is pressed, to directly select a shape by index.
 */
public record SelectShapePacket(int shapeIndex) implements CustomPacketPayload {
    public static final Type<SelectShapePacket> TYPE = new Type<>(FTBUltimineAPI.id("select_shape_packet"));

    public static final StreamCodec<FriendlyByteBuf, SelectShapePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SelectShapePacket::shapeIndex,
            SelectShapePacket::new
    );

    @Override
    public Type<SelectShapePacket> type() {
        return TYPE;
    }

    public static void handle(SelectShapePacket message, NetworkManager.PacketContext context) {
        context.queue(() -> FTBUltimine.getInstance().shapeSelected((ServerPlayer) context.getPlayer(), message.shapeIndex));
    }
}
