package dev.pyding.delirium.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.*;

/** Directs the splash of a thrown potion: throws out clouds, drops, flames and marks on the ground over a second or two. */
final class ImpactParticle extends NoRenderParticle {
    private static final ParticleGroup LIMIT=new ParticleGroup(20);
    private static final double TAU=Math.PI*2;

    /** A strip of frames in the sprite list of a potion. Keep it in the order of particles/splash_*.json. */
    private record Reel(int from,int count) {}
    private static final Reel MIST=new Reel(0,8), EYE=new Reel(8,7), SPIRAL=new Reel(15,8), SPORE=new Reel(23,4);
    private static final Reel DROP=new Reel(0,4), GUSH=new Reel(4,8), BUBBLE=new Reel(12,6), SPLAT=new Reel(18,4), SPECK=new Reel(22,4);
    private static final Reel BLAST=new Reel(0,10), SMOKE=new Reel(10,8), SPARK=new Reel(18,4), SCORCH=new Reel(22,6);
    private static final Reel HAZE=new Reel(0,8), SHARD=new Reel(8,4), VORTEX=new Reel(12,12), GLIM=new Reel(24,4);
    private static final Reel FLAME=new Reel(0,8), BLAZE=new Reel(8,8), EMBER=new Reel(16,4), SOOT=new Reel(20,8), CRACKS=new Reel(28,8);
    private static int total(Kind k) {
        return switch (k) { case ZOMBIUM -> 27; case SNOT -> 26; case FUSE -> 28; case HICCUP -> 28; default -> 36; };
    }

    private final Kind kind;
    private final SpriteSet sprites;
    private final double size;
    private final float share;

    ImpactParticle(ClientLevel world,double x,double y,double z,double radius,Kind kind,SpriteSet sprites) {
        super(world,x,y,z);
        this.kind=kind;
        this.sprites=sprites;
        size=Mth.clamp(radius/9,.6,1.7);
        lifetime=switch (kind) { case FUSE -> 9; case SNOT -> 46; case HICCUP -> 30; default -> 34; };
        share=switch (Minecraft.getInstance().options.particles().get()) { case ALL -> 1; case DECREASED -> .6f; case MINIMAL -> .3f; };
    }

    @Override public Optional<ParticleGroup> getParticleGroup() { return Optional.of(LIMIT); }
    @Override public void tick() {
        switch (kind) {
            case ZOMBIUM -> trance();
            case SNOT -> slime();
            case FUSE -> thunder();
            case HICCUP -> rift();
            case WICK -> eruption();
            default -> {}
        }
        if (++age>=lifetime) remove();
    }

    // ---- the five potions

    /** A hypnotic spiral turns on the ground, and eyes open in the crimson mist. */
    private void trance() {
        if (age==0) {
            mark(SPIRAL,2.3*size,64,.06f).loop(16).glow=true;
            many(30,i -> {
                double a=random.nextDouble()*TAU, v=.05+random.nextDouble()*.22;
                bit(MIST,around(a,.3,.1+random.nextDouble()*.5),18+random.nextInt(16),.3f+random.nextFloat()*.35f)
                    .fly(Math.cos(a)*v*size,.01+random.nextDouble()*.05,Math.sin(a)*v*size,.9f,-.02f);
            });
        }
        if (age>3 && age<30 && age%3==0) bit(EYE,around(random.nextDouble()*TAU,(.5+random.nextDouble()*1.7)*size,.5+random.nextDouble()*1.3),
            22+random.nextInt(8),.2f+random.nextFloat()*.14f).fly(0,.008,0,1,0).glow=true;
        if (age%2==0) many(2,i -> bit(SPORE,around(random.nextDouble()*TAU,random.nextDouble()*2.2*size,.1),24,.07f)
            .fly(0,.04+random.nextDouble()*.05,0,.98f,0).glow=true);
    }

    /** Drops fly in arcs and leave specks where they land. Then the puddle bubbles for a while. */
    private void slime() {
        if (age==0) {
            mark(SPLAT,2*size,90,.01f).play(8);
            many(12,i -> {
                double a=random.nextDouble()*TAU, v=.06+random.nextDouble()*.12;
                bit(GUSH,around(a,.25,.2),12+random.nextInt(8),.35f+random.nextFloat()*.3f).fly(Math.cos(a)*v,.08+random.nextDouble()*.12,Math.sin(a)*v,.88f,.2f);
            });
            many(34,i -> {
                double a=random.nextDouble()*TAU, v=(.06+random.nextDouble()*.24)*size;
                var drop=bit(DROP,around(a,.15,.2),60,.08f+random.nextFloat()*.12f).fly(Math.cos(a)*v,.2+random.nextDouble()*.35,Math.sin(a)*v,.98f,1).loop(8);
                drop.landed=at -> show(new Mark(level,at.x,at.y,at.z,SPECK,.3+random.nextDouble()*.35,50+random.nextInt(30),.02f+random.nextFloat()*.02f).hold(random.nextInt(SPECK.count)));
            });
        }
        if (age>6 && age%2==0) many(1,i -> {
            var at=around(random.nextDouble()*TAU,random.nextDouble()*1.3*size,.12);
            bit(BUBBLE,at,14+random.nextInt(10),.1f+random.nextFloat()*.14f).fly(0,.012,0,1,0);
        });
    }

    /** Thunder in a jar: a blast rolls out, and the scorched ground cools down. */
    private void thunder() {
        if (age==0) {
            mark(SCORCH,2.4*size,80,.01f).glow=true;
            bit(BLAST,around(0,0,.9*size),16,(float)(1.7*size)).glow=true;
            many(26,i -> {
                double a=(i+random.nextDouble()*1.6)*TAU/26, v=(.28+random.nextDouble()*.18)*size;
                bit(SMOKE,around(a,.6,.15),16+random.nextInt(12),.35f+random.nextFloat()*.25f).fly(Math.cos(a)*v,.02+random.nextDouble()*.03,Math.sin(a)*v,.86f,-.01f);
            });
            many(26,i -> {
                double a=random.nextDouble()*TAU, v=(.1+random.nextDouble()*.35)*size;
                bit(SPARK,around(a,.2,.4),24+random.nextInt(18),.07f+random.nextFloat()*.06f).fly(Math.cos(a)*v,.2+random.nextDouble()*.4,Math.sin(a)*v,.96f,.8f).glow=true;
            });
            debris(36);
        }
        if (age>0 && age<6) many(3,i -> bit(BLAST,around(random.nextDouble()*TAU,(.6+random.nextDouble()*1.7)*size,.3+random.nextDouble()*1.5),
            12+random.nextInt(6),(float)((.55+random.nextDouble()*.6)*size)).glow=true);
    }

    /** A hole opens in the ground and drags shards into itself. Then it slams shut and spits them out. */
    private void rift() {
        if (age==0) {
            var hole=mark(VORTEX,2.5*size,34,.05f);
            hole.glow=true;
            hole.fading=false;
        }
        if (age<22) many(4,i -> {
            double a=random.nextDouble()*TAU, r=(1.8+random.nextDouble()*1.4)*size;
            show(new Drawn(level,around(a,0,0),i%3==0?GLIM:SHARD,a,r,.4+random.nextDouble()*2.4,14+random.nextInt(8)));
        });
        if (age%4==0 && age<24) bit(HAZE,around(random.nextDouble()*TAU,2*size,.15),20,.35f+random.nextFloat()*.2f).fly(0,.03,0,.95f,0).glow=true;
        if (age==29) {
            many(16,i -> {
                double a=random.nextDouble()*TAU, v=.05+random.nextDouble()*.16;
                bit(HAZE,around(a,.2,.3),14+random.nextInt(12),.35f+random.nextFloat()*.3f).fly(Math.cos(a)*v,.04+random.nextDouble()*.14,Math.sin(a)*v,.9f,0).glow=true;
            });
            many(24,i -> {
                double a=random.nextDouble()*TAU, v=.08+random.nextDouble()*.2;
                bit(i%4==0?GLIM:SHARD,around(a,.1,.2),20+random.nextInt(16),.09f+random.nextFloat()*.07f).fly(Math.cos(a)*v,.25+random.nextDouble()*.25,Math.sin(a)*v,.95f,.6f).loop(6).glow=true;
            });
        }
    }

    /** The ground cracks with heat, a ring of flames runs outwards, and soot rises above it. */
    private void eruption() {
        if (age==0) {
            mark(CRACKS,2.6*size,90,.01f).glow=true;
            many(24,i -> {
                double a=random.nextDouble()*TAU, v=(.05+random.nextDouble()*.2)*size;
                bit(EMBER,around(a,.2,.2),30+random.nextInt(24),.06f+random.nextFloat()*.06f).fly(Math.cos(a)*v,.25+random.nextDouble()*.35,Math.sin(a)*v,.97f,.55f).glow=true;
            });
        }
        if (age<9) many(9,i -> {
            double r=(.3+age*.27)*size;
            var at=around(random.nextDouble()*TAU,r+random.nextDouble()*.3,0);
            float s=.32f+random.nextFloat()*.34f;
            bit(random.nextBoolean()?FLAME:BLAZE,at.add(0,s*.9,0),12+random.nextInt(12),s).fly(0,.012,0,1,0).glow=true;
        });
        if (age>=9) many(2,i -> {
            float s=.2f+random.nextFloat()*.25f;
            bit(random.nextBoolean()?FLAME:BLAZE,around(random.nextDouble()*TAU,random.nextDouble()*2.1*size,s*.9),10+random.nextInt(10),s).fly(0,.01,0,1,0).glow=true;
        });
        if (age>3 && age%2==0) many(2,i -> bit(SOOT,around(random.nextDouble()*TAU,random.nextDouble()*1.9*size,.8+random.nextDouble()*.5),
            26+random.nextInt(14),.25f+random.nextFloat()*.25f).fly(0,.05+random.nextDouble()*.04,0,.98f,0));
    }

    // ---- helpers

    private void many(int n,java.util.function.IntConsumer make) {
        for (int i=0;i<n;i++) if (share==1 || random.nextFloat()<share) make.accept(i);
    }
    private Vec3 around(double angle,double r,double height) { return new Vec3(x+Math.cos(angle)*r,y+height,z+Math.sin(angle)*r); }
    private TextureAtlasSprite frame(Reel reel,int i) { return sprites.get(reel.from+Math.min(i,reel.count-1),total(kind)-1); }
    private <T extends Particle> T show(T p) {
        Minecraft.getInstance().particleEngine.add(p);
        return p;
    }
    private Bit bit(Reel reel,Vec3 at,int life,float size) { return show(new Bit(level,at,reel,life,size)); }
    private Mark mark(Reel reel,double radius,int life,float lift) { return show(new Mark(level,x,y,z,reel,radius,life,lift)); }
    /** Crumbs of whatever the bottle hit. */
    private void debris(int n) {
        var below=BlockPos.containing(x,y-.3,z);
        var state=level.getBlockState(below);
        if (state.getRenderShape()==RenderShape.INVISIBLE) return;
        many(n,i -> {
            double a=random.nextDouble()*TAU, v=2+random.nextDouble()*4;
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK,state).setPos(below),x+Math.cos(a)*.6,y+.1,z+Math.sin(a)*.6,Math.cos(a)*v,3+random.nextDouble()*4,Math.sin(a)*v);
        });
    }

    /** One flying sprite which plays its strip of frames over its life. */
    private class Bit extends TextureSheetParticle {
        final Reel reel;
        private final boolean mirrored=ImpactParticle.this.random.nextBoolean();
        private int period;
        boolean glow;
        Consumer<Vec3> landed;

        Bit(ClientLevel level,Vec3 at,Reel reel,int life,float size) {
            super(level,at.x,at.y,at.z);
            this.reel=reel;
            lifetime=life;
            quadSize=size;
            hasPhysics=false;
            setSprite(frame(reel,0));
        }
        Bit fly(double vx,double vy,double vz,float drag,float weight) {
            setParticleSpeed(vx,vy,vz);
            friction=drag;
            gravity=weight;
            hasPhysics=weight>=.5f;
            return this;
        }
        /** Repeats the frames instead of stretching them over the whole life. */
        Bit loop(int ticks) { period=ticks; return this; }
        @Override public void tick() {
            super.tick();
            setSprite(frame(reel,period>0?age%period*reel.count/period:age*reel.count/lifetime));
            if (landed!=null && onGround && isAlive()) {
                landed.accept(getPos());
                remove();
            }
        }
        @Override protected float getU0() { return mirrored?super.getU1():super.getU0(); }
        @Override protected float getU1() { return mirrored?super.getU0():super.getU1(); }
        @Override protected int getLightColor(float delta) { return glow?0xf000f0:super.getLightColor(delta); }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }
    }

    /** Pulled around and into the middle, faster and faster. */
    private final class Drawn extends Bit {
        private final double cx,cy,cz,angle,far,high;
        Drawn(ClientLevel level,Vec3 middle,Reel reel,double angle,double far,double high,int life) {
            super(level,middle,reel,life,.09f);
            cx=middle.x; cy=middle.y; cz=middle.z;
            this.angle=angle; this.far=far; this.high=high;
            glow=true;
            loop(8);
            place();
            xo=x; yo=y; zo=z;
        }
        private void place() {
            double t=age/(double)lifetime, left=1-t*t, a=angle+t*t*4;
            setPos(cx+Math.cos(a)*far*left,cy+.05+high*left,cz+Math.sin(a)*far*left);
        }
        @Override public void tick() {
            super.tick();
            place();
        }
    }

    /** A picture which lies on the tops of the blocks around, like the shadow of a mob does. */
    private final class Mark extends TextureSheetParticle {
        private record Tile(float x0,float z0,float x1,float z1,float y,int light) {}
        private final Reel reel;
        private final double radius;
        private final List<Tile> tiles=new ArrayList<>();
        private int period, intro, still=-1;
        boolean glow, fading=true;

        Mark(ClientLevel level,double x,double y,double z,Reel reel,double radius,int life,float lift) {
            super(level,x,y,z);
            this.reel=reel;
            this.radius=radius;
            lifetime=life;
            setSprite(frame(reel,0));
            var p=new BlockPos.MutableBlockPos();
            for (int bx=Mth.floor(x-radius);bx<=Mth.floor(x+radius);bx++) for (int bz=Mth.floor(z-radius);bz<=Mth.floor(z+radius);bz++) {
                for (int by=Mth.floor(y+.6);by>=Mth.floor(y-1.6);by--) {
                    var state=level.getBlockState(p.set(bx,by,bz));
                    var shape=state.getCollisionShape(level,p);
                    if (shape.isEmpty()) continue;
                    double top=by+shape.max(net.minecraft.core.Direction.Axis.Y);
                    // Under a roof there is no floor to paint.
                    if (top>y+1.1 || !level.getBlockState(p.move(0,1,0)).getCollisionShape(level,p).isEmpty()) break;
                    tiles.add(new Tile((float)(Math.max(bx,x-radius)-x),(float)(Math.max(bz,z-radius)-z),
                        (float)(Math.min(bx+1,x+radius)-x),(float)(Math.min(bz+1,z+radius)-z),(float)(top-y)+lift,
                        net.minecraft.client.renderer.LevelRenderer.getLightColor(level,p)));
                    break;
                }
            }
        }
        Mark loop(int ticks) { period=ticks; return this; }
        /** Shows one frame all the time. */
        Mark hold(int frame) { still=frame; setSprite(frame(reel,frame)); return this; }
        /** Runs through the frames at once and keeps the last one. */
        Mark play(int ticks) { intro=ticks; return this; }
        @Override public void tick() {
            if (age++>=lifetime) { remove(); return; }
            if (still<0) setSprite(frame(reel,period>0?age%period*reel.count/period:intro>0?age*reel.count/intro:age*reel.count/lifetime));
        }
        @Override public AABB getRenderBoundingBox(float delta) { return new AABB(x,y,z,x,y,z).inflate(radius,2,radius); }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override public void render(VertexConsumer out,Camera camera,float delta) {
            var eye=camera.getPosition();
            float px=(float)(x-eye.x), py=(float)(y-eye.y), pz=(float)(z-eye.z);
            float alpha=fading?Math.min(1,(lifetime-age-delta)/12f):1;
            if (alpha<=.1f) return;
            for (var t:tiles) {
                corner(out,t,px,py,pz,t.x0,t.z0,alpha);
                corner(out,t,px,py,pz,t.x0,t.z1,alpha);
                corner(out,t,px,py,pz,t.x1,t.z1,alpha);
                corner(out,t,px,py,pz,t.x1,t.z0,alpha);
            }
        }
        private void corner(VertexConsumer out,Tile t,float px,float py,float pz,float dx,float dz,float alpha) {
            float u=(float)(dx/radius*.5+.5), v=(float)(dz/radius*.5+.5);
            out.addVertex(px+dx,py+t.y,pz+dz).setUv(Mth.lerp(u,getU0(),getU1()),Mth.lerp(v,getV0(),getV1()))
                .setColor(1f,1f,1f,alpha).setLight(glow?0xf000f0:t.light);
        }
    }
}
