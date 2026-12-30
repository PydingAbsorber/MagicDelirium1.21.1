package dev.pyding.delirium.network;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import static dev.pyding.delirium.MagicDelirium.*;

/** The list of a player's hopping mushrooms, opened at one of them. */
public record Paths(BlockPos here,List<Row> rows) {
    public static final int GO=0, NAME=1, STAR=2, LENGTH=24;

    public record Row(GlobalPos at,String name,String biome,int number,boolean star,int rest) {
        void write(FriendlyByteBuf b) {
            b.writeGlobalPos(at);
            b.writeUtf(name).writeUtf(biome).writeVarInt(number).writeBoolean(star);
            b.writeVarInt(rest);
        }
        static Row read(FriendlyByteBuf b) {
            return new Row(b.readGlobalPos(),b.readUtf(),b.readUtf(),b.readVarInt(),b.readBoolean(),b.readVarInt());
        }
        public Component title() { return Paths.name(name,biome,number); }
    }
    public record Act(BlockPos here,GlobalPos at,int what,String text) {}

    /** A mushroom without a name is called after its biome, like "Taiga 2". */
    public static Component name(String name,String biome,int number) {
        if (!name.isEmpty()) return Component.literal(name);
        return (biome.isEmpty()?tr("trail.unnamed").copy():Component.translatable(biome)).append(" "+number);
    }
}
