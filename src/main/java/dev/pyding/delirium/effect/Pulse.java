package dev.pyding.delirium.effect;

import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.mushroom.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.LlamaSpit;

/** The moments right before and right after an entity ticks. Forge 1.20.1 has an event only for the start of a living entity's tick. */
public final class Pulse {
    private Pulse() {}

    public static void before(Entity e) {
        if (e instanceof LlamaSpit shot && e.level() instanceof ServerLevel l) Spores.crossing(l,shot);
    }
    public static void after(Entity e) {
        if (e instanceof LivingEntity living) {
            Elixir.tick(living);
            HatPowers.thaw(living);
            Allies.tick(living);
        } else if (e instanceof ItemEntity item && e.level() instanceof ServerLevel l) Thicket.eat(l,item);
    }
}
