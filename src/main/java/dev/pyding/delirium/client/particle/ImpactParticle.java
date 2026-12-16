package dev.pyding.delirium.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.pyding.delirium.mushroom.Kind;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.ParticleGroup;
import net.minecraft.world.phys.*;

import static java.lang.Math.*;

/** One batched particle holds the whole animated splash, including its moving trails. */
final class ImpactParticle extends TextureSheetParticle {
    private static final ParticleGroup LIMIT=new ParticleGroup(20);
    private static final double TAU=PI*2;
    private final Kind kind;
    private final double size,phase;
    private final AABB bounds;
    private final float u,v;
    private VertexConsumer out;
    private Vec3 right,up,origin;
    private double t,fade;

    ImpactParticle(ClientLevel world,double x,double y,double z,double radius,Kind kind,SpriteSet sprites) {
        super(world,x,y,z);
        this.kind=kind;
        size=clamp(radius/9,.55,1.7);
        phase=random.nextFloat()*TAU;
        bounds=new AABB(x,y,z,x,y,z).inflate(5*size);
        lifetime=switch(kind) {
            case FUSE -> 18;
            case SNOT -> 26;
            case HICCUP -> 32;
            default -> 28;
        };
        pickSprite(sprites);
        u=(getU0()+getU1())*.5f;
        v=(getV0()+getV1())*.5f;
    }

    @Override public AABB getRenderBoundingBox(float delta) { return bounds; }
    @Override public Optional<ParticleGroup> getParticleGroup() { return Optional.of(LIMIT); }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public void tick() { if (++age>=lifetime) remove(); }

    @Override public void render(VertexConsumer buffer,Camera camera,float delta) {
        out=buffer;
        origin=new Vec3(x,y,z).subtract(camera.getPosition());
        right=new Vec3(camera.getLeftVector()).reverse();
        up=new Vec3(camera.getUpVector());
        t=min(1,(age+delta)/lifetime);
        fade=min(1,(1-t)*3);
        switch (kind) {
            case ZOMBIUM -> trance();
            case SNOT -> slime();
            case FUSE -> thunder();
            case HICCUP -> rift();
            case WICK -> eruption();
            default -> {}
        }
        out=null;
    }

    private void vertex(Vec3 p,int rgb,double a) {
        out.addVertex((float)(origin.x+p.x*size),(float)(origin.y+p.y*size),(float)(origin.z+p.z*size))
            .setUv(u,v).setColor(rgb>>16&255,rgb>>8&255,rgb&255,(int)(255*fade*a)).setLight(0xf000f0);
    }

    // Camera-facing quads keep the width of thin arcs readable at shallow angles.
    private void stroke(Vec3 a,Vec3 b,double width,int color,double opacity) {
        var d=b.subtract(a);
        double dx=right.dot(d),dy=up.dot(d);
        double m=width*.5/max(.00001,sqrt(dx*dx+dy*dy));
        var n=up.scale(dx*m).subtract(right.scale(dy*m));
        vertex(b.subtract(n),color,opacity);
        vertex(b.add(n),color,opacity);
        vertex(a.add(n),color,opacity);
        vertex(a.subtract(n),color,opacity);
    }

    private void pixel(Vec3 p,double radius,int color,double alpha) {
        var r=right.scale(radius);
        stroke(p.subtract(r),p.add(r),radius*2,color,alpha);
    }

    private void star(Vec3 p,double r,int color) {
        pixel(p,r*1.7,color,.16);
        stroke(p.subtract(right.scale(r*1.8)),p.add(right.scale(r*1.8)),r*.56,color,.94);
        stroke(p.subtract(up.scale(r*2.4)),p.add(up.scale(r*2.4)),r*.56,color,.94);
        pixel(p,r*.55,0xfffbe2,1);
    }

    private Vec3 orbit(double angle,double radius,double height) {
        return new Vec3(cos(angle)*radius,height,sin(angle)*radius);
    }

    private void ring(double radius,double height,double width,int color,double alpha) {
        if (alpha<.1 || radius<.02) return;
        Vec3 prev=orbit(0,radius,height);
        for (int i=1;i<=52;i++) {
            var p=orbit(i*TAU/52,radius,height);
            stroke(prev,p,width,color,alpha);
            prev=p;
        }
    }

    private void trance() {
        // Three rotating strands draw a crimson, opening iris above the ground.
        var eye=new Vec3(0,.6+1.15*t,0);
        double open=min(1,t*6)*fade;
        for (int side:new int[]{-1,1}) {
            var prev=eye.subtract(right.scale(.74));
            for (int i=1;i<=12;i++) {
                double f=i/12d;
                var p=eye.add(right.scale((2*f-1)*.74)).add(up.scale(side*.37*open*sin(PI*f)));
                stroke(prev,p,.115,0x8d0a40,.78);
                stroke(prev,p,.046,0xffbe93,1);
                prev=p;
            }
        }
        pixel(eye,.245*open,0xee214e,.95);
        pixel(eye,.148*open,0x360f35,1);
        pixel(eye.add(up.scale(.082)).subtract(right.scale(.047)),.051*open,0xfff1b4,1);
        for (int i=0;i<3;i++) {
            Vec3 prev=null;
            for (int j=0;j<=32;j++) {
                double f=j/32d, a=phase+TAU*(i/3d+t*.94+f*.67);
                var p=orbit(a,(.32+2.6*f)*(.48+min(.52,t*2)),.15+1.1*(1-f)*t);
                if (prev!=null) stroke(prev,p,.022+.105*f,j%5==0?0xffbc8b:0xea2454,.85);
                if (j%8==0) pixel(p,.072,0xffafa6,1);
                if (j==32) star(p,.112,0xff5061);
                prev=p;
            }
        }
    }

    private void slime() {
        ring(2.6*(1-pow(1-t,4)),.04,.115,0xbff34c,.82*(1-t));
        for (int i=0;i<22;i++) {
            double a=phase+i*2.4, f=min(1,t*(1.05+(i%5)*.22));
            double r=(.85+.35*(i%7))*f, drop=.07+(i%4)*.034;
            double h=4*f*(1-f)*(.64+i%5*.38);
            var p=orbit(a,r,.065+h);
            if (f<1) {
                var tail=orbit(a,r*.76,.05+h*.76);
                stroke(tail,p,drop*.65,0x85dc2e,.64);
                pixel(p,drop,0x348637,.94);
                pixel(p.add(up.scale(drop*.28)),drop*.76,0x9aef35,1);
                pixel(p.add(up.scale(drop*.66)).subtract(right.scale(drop*.24)),drop*.25,0xf1ffa9,1);
            } else {
                var tangent=orbit(a+PI/2,drop*1.6,0);
                stroke(p.subtract(tangent),p.add(tangent),.062,0x9fe635,.9);
                if (i%3==0) pixel(p.add(0,.3*sin(t*17+i),0),.052,0xe3ff84,1);
            }
        }
    }

    private void bolt(Vec3 from,Vec3 to,int seed) {
        var prev=from;
        for (int n=1;n<=9;n++) {
            var p=from.lerp(to,n/9d);
            if (n!=9) p=p.add(orbit(seed+n*4.32,.14+.09*sin(n*19+seed),.12*cos(n*5+seed)));
            stroke(prev,p,.18,0x655aff,.32);
            stroke(prev,p,.076,0x5ddcff,.91);
            stroke(prev,p,.033,0xfffdec,1);
            prev=p;
        }
    }

    private void thunder() {
        double r=3.6*(1-pow(1-t,3));
        ring(r,.14,.08,0x9efaff,1-t);
        ring(r*.91,.13,.035,0xffd468,1-t);
        int seed=age/3;
        if (t<.68) {
            var top=orbit(phase,.74,4.1);
            bolt(top,Vec3.ZERO,seed);
            bolt(top.scale(.56),orbit(phase+2,1.6,.12),seed+1);
        }
        for (int i=0;i<7;i++) {
            var tip=orbit(phase+i*TAU/7,r*(.76+.2*sin(i*4)),.23);
            if ((i+seed)%3!=0 && t<.77) bolt(new Vec3(0,.26,0),tip,i+seed);
            star(tip,.125*(1-t)+.035,0xffbf40);
        }
        star(new Vec3(0,.24,0),.44*(1-t),0xffdd85);
    }

    private void rift() {
        for (int i=0;i<3;i++) {
            Vec3 prev=null;
            for (int n=0;n<=46;n++) {
                double f=n/46d,a=phase+TAU*(i/3d+f*1.09-1.32*t);
                var p=orbit(a,(.44+1.84*pow(1-f,2))*(1-.53*t),.06+3.3*f*(.32+.68*t));
                if (prev!=null) stroke(prev,p,.09*(1-.65*f),i==1?0x7cfde4:0xbb69ff,.93);
                if (n%6==0) pixel(p,.062,0xfce6ff,1);
                prev=p;
            }
        }
        for (int i=0;i<23;i++) {
            double f=(t+i*.381966)%1;
            var p=orbit(phase+i*2.4-t*5,2*(1-f)+.28,3.7*f);
            star(p,.058+.025*sin(i),i%2==0?0x77ffeb:0xeab0ff);
        }
        ring(2.3*(1-t),.12,.08,0xbd5dff,.8);
    }

    private void eruption() {
        double r=2.75*(1-pow(1-t,3));
        ring(r,.06,.18,0xff3512,.65);
        ring(r*.94,.1,.06,0xffbf37,.95);
        for (int i=0;i<26;i++) {
            double a=phase+TAU*i/26+t*.44;
            double h=(1.35+.65*sin(i*7.7+t*11))*sin(PI*pow(t,.78));
            var base=orbit(a,r,.09);
            var mid=orbit(a+.05,r*.87,.09+h*.52);
            var end=orbit(a-.03,r*.76,.09+h);
            stroke(base,mid,.24,0xf3240e,.83);
            stroke(mid,end,.112,0xff6b17,.92);
            stroke(base,mid,.09,0xffda54,1);
            pixel(end,.066,0xffaf39,1);
            var ash=orbit(a+i,r*.81*(.3+i%5*.22),.1+t*(1.5+i%7*.42));
            pixel(ash,.045,0xffb839,.96);
        }
        for (int i=0;i<12;i++) {
            var a=phase+i*TAU/12;
            stroke(orbit(a,.16,.08),orbit(a+.16,r*.8,.09),.065,0xff6514,.94*(1-t));
        }
    }
}
