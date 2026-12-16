package dev.pyding.delirium.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public record Mark(int entity, int mask) implements CustomPacketPayload {
    private static final Type<Mark> TYPE=new Type<>(id("coat"));
    private static final StreamCodec<RegistryFriendlyByteBuf,Mark> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,Mark::entity,ByteBufCodecs.VAR_INT,Mark::mask,Mark::new);
    @Override public Type<Mark> type(){ return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE,CODEC,(msg,ctx)->{
            var entity=ctx.player().level().getEntity(msg.entity());
            if (entity!=null) entity.setData(COAT,msg.mask);
        });
    }
    public static int mask(LivingEntity e) {
        return (e.hasEffect(STUCK)?1:0) | (e.hasEffect(NEEDLES)?2:0) | (e.hasEffect(DREAM)?4:0);
    }
    public static void sync(LivingEntity e) {
        int current=mask(e);
        if (current==0 && !e.hasData(COAT) || current==e.getData(COAT)) return;
        if (current==0) e.removeData(COAT);
        else e.setData(COAT,current);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e,new Mark(e.getId(),current));
    }
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity e && event.getEntity() instanceof ServerPlayer p && mask(e)!=0)
            PacketDistributor.sendToPlayer(p,new Mark(e.getId(),mask(e)));
    }
}
