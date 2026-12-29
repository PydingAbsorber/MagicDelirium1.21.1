package dev.pyding.delirium.network;

import dev.pyding.delirium.brewing.*;
import dev.pyding.delirium.mushroom.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** Pours a little of one number into another in the kettle's book. */
public record Decant(BlockPos kettle,int from,int to) implements CustomPacketPayload {
    private static final Type<Decant> TYPE=new Type<>(id("decant"));
    @Override public Type<Decant> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,StreamCodec.<RegistryFriendlyByteBuf,Decant,BlockPos,Integer,Integer>composite(
            BlockPos.STREAM_CODEC,Decant::kettle,ByteBufCodecs.VAR_INT,Decant::from,ByteBufCodecs.VAR_INT,Decant::to,Decant::new),(msg,ctx) -> {
            var p=ctx.player();
            if (msg.from<0 || msg.from>2 || msg.to<0 || msg.to>2 || msg.from==msg.to || p.distanceToSqr(msg.kettle.getCenter())>81
                || !p.level().isLoaded(msg.kettle) || dev.pyding.delirium.item.Hat.brewer(p.level(),msg.kettle)!=Kind.MINT
                || !(p.level().getBlockEntity(msg.kettle) instanceof Stitching pot)) return;
            pot.decant(msg.from,msg.to);
        });
    }
}
