package dev.pyding.delirium.client;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.MushroomField;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

@EventBusSubscriber(modid=MagicDelirium.ID,value=Dist.CLIENT)
public final class FieldOutline {
    private static final DustParticleOptions GREEN=new DustParticleOptions(new org.joml.Vector3f(.28f,1,.34f),.84f);
    private static BlockPos pos;
    private static int ticks;
    public static void show(BlockPos origin) { pos=origin.immutable(); ticks=60; }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || ticks==0) return;
        var l=Minecraft.getInstance().level;
        if(l==null || !l.getBlockState(pos).is(MagicDelirium.POT.get())) { ticks=0; return; }
        if(--ticks%5!=4) return;
        int radius=MushroomField.radius(l,pos);
        double edge=radius+.5;
        for(int i=0;i<(2*radius+1)*2;i++) {
            double t=i*.5-edge+(ticks%2)*.25;
            for(int sign:new int[]{-1,1}) {
                l.addParticle(GREEN,pos.getX()+.5+sign*edge,pos.getY()+.14,pos.getZ()+.5+sign*t,0,0,0);
                l.addParticle(GREEN,pos.getX()+.5-sign*t,pos.getY()+.14,pos.getZ()+.5+sign*edge,0,0,0);
            }
        }
    }
}
