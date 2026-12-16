package dev.pyding.delirium.network;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.client.Dialogue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record Whisper(net.minecraft.core.BlockPos pos,String key) implements CustomPacketPayload {
    private static final Type<Whisper> TYPE = new Type<>(MagicDelirium.id("whisper"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Whisper> CODEC =
        StreamCodec.composite(net.minecraft.core.BlockPos.STREAM_CODEC, Whisper::pos, ByteBufCodecs.STRING_UTF8, Whisper::key, Whisper::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (packet, context) -> Dialogue.offer(packet));
    }
    @Override public Type<Whisper> type() { return TYPE; }
}
