package dev.pyding.delirium;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record Whisper(String key) implements CustomPacketPayload {
    private static final Type<Whisper> TYPE = new Type<>(Magic.id("whisper"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Whisper> CODEC =
        StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Whisper::key, Whisper::new);

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, context) -> Dialogue.offer(packet.key()));
    }
    @Override public Type<Whisper> type() { return TYPE; }
}
