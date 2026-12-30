package dev.pyding.delirium.client;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.client.screen.TrailScreen;
import dev.pyding.delirium.network.*;
import net.minecraft.client.Minecraft;

/** Client side of the packets. Kept apart, so a dedicated server never loads client classes. */
public final class Inbox {
    private Inbox() {}
    public static void whisper(Whisper message) { Dialogue.offer(message); }
    public static void trails(Paths message) { TrailScreen.show(message); }
    public static void mark(Mark message) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        var entity=level.getEntity(message.entity());
        if (entity!=null) MagicDelirium.COAT.put(entity,message.mask());
    }
}
