package dev.pyding.delirium.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.player.PlayerEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public record Mark(int entity, int mask) {
    public static int mask(LivingEntity e) {
        return (e.hasEffect(STUCK.get())?1:0) | (e.hasEffect(NEEDLES.get())?2:0) | (e.hasEffect(DREAM.get())?4:0);
    }
    public static void sync(LivingEntity e) {
        int current=mask(e);
        if (current==0 && !COAT.containsKey(e) || current==COAT.getOrDefault(e,0)) return;
        if (current==0) COAT.remove(e);
        else COAT.put(e,current);
        Packets.around(e,new Mark(e.getId(),current));
    }
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity e && event.getEntity() instanceof ServerPlayer p && mask(e)!=0)
            Packets.send(p,new Mark(e.getId(),mask(e)));
    }
}
