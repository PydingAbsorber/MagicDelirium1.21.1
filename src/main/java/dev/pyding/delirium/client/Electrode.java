package dev.pyding.delirium.client;

import dev.pyding.delirium.mushroom.Kind;
import java.util.Random;

/**
 * Turns a line of a mushroom into music, the way a synthesizer sings when its electrodes sit in a real mushroom:
 * a wandering electric signal picks the notes. All mushrooms share one key, so an argument sounds like a duet.
 */
final class Electrode {
    static final int RATE=44100;
    private static final int[] SCALE={0,3,5,7,10};

    /**
     * @param root lowest home note, MIDI number
     * @param ratio frequency of the modulator relative to the note: whole numbers sound soft, the rest like metal
     * @param index brightness
     * @param gap average seconds between notes
     * @param bend semitones the note slides from at its start
     * @param glide seconds of that slide
     * @param leap how far the signal jumps between notes
     */
    private record Voice(int root,double ratio,double index,double attack,double decay,double gap,
                         double bend,double glide,double vibrato,double noise,double leap) {}

    private static Voice voice(Kind kind) {
        return switch (kind) {
            case ZOMBIUM -> new Voice(45,1.01,1.6,.05,.45,.36,-3,.14,.4,0,1.2);
            case SNOT -> new Voice(57,1,.7,.004,.11,.15,-10,.07,0,0,1.8);
            case FUSE -> new Voice(69,2,2,.002,.06,.13,0,.01,0,.05,1);
            case CHILL -> new Voice(81,3.5,.9,.002,.6,.3,0,.01,0,0,2);
            case PUFF -> new Voice(69,1,.2,.06,.3,.25,-1,.06,.2,.22,1.3);
            case PRICKLE -> new Voice(69,5.03,1.3,.001,.08,.13,0,.01,0,.02,3);
            case HICCUP -> new Voice(69,1,.9,.004,.1,.18,12,.05,0,0,2.5);
            case DOZE -> new Voice(57,1,.35,.12,.7,.52,0,.01,.12,0,1);
            case MINT -> new Voice(81,4,.8,.001,.2,.11,0,.01,0,0,1.6);
            case WICK -> new Voice(45,1.5,2.6,.006,.16,.17,2,.05,0,.12,1.6);
        };
    }

    /** The same line always gives the same tune. A long line is a long tune, a question ends high. */
    static short[] sing(Kind kind,String text,long seed) {
        var v=voice(kind);
        var r=new Random(seed*31+kind.ordinal());
        boolean asks=text.contains("?") || text.contains("？"), shouts=text.contains("!") || text.contains("！");
        // Chinese and Japanese say as much with fewer signs.
        int length=text.codePoints().map(c -> c>0x2e80?3:1).sum();
        double talk=net.minecraft.util.Mth.clamp(.9+length*.042,1.3,3.1);
        var out=new double[(int)((talk+.75)*RATE)];
        double signal=0, at=0;
        while (at<talk) {
            double left=talk-at;
            double step=v.gap*(shouts?.8:1)*switch (r.nextInt(6)) { case 0 -> .5; case 1 -> 2; default -> 1; };
            if (kind==Kind.FUSE) step*=.5+left/talk;
            signal=signal*.82+r.nextGaussian()*v.leap;
            boolean last=at+step>=talk;
            if (last) signal=asks?5:0;
            else if (asks && left<talk*.3) signal=Math.max(signal,2)+1;
            if (last || at==0 || r.nextInt(7)!=0) {
                int degree=net.minecraft.util.Mth.clamp((int)Math.round(signal),-4,8);
                double note=v.root+12*Math.floorDiv(degree,SCALE.length)+SCALE[Math.floorMod(degree,SCALE.length)];
                if (kind==Kind.HICCUP && r.nextInt(4)==0) note+=12;
                strike(out,v,r,at,note,.7+.3*r.nextDouble());
            }
            at+=step;
        }
        if (kind==Kind.WICK) for (int i=0;i<talk*14;i++) crackle(out,r,r.nextDouble()*talk);
        return finish(out);
    }

    private static void strike(double[] out,Voice v,Random r,double at,double note,double force) {
        int from=(int)(at*RATE), size=(int)Math.min(out.length-from,(v.attack+v.decay*5)*RATE);
        double carrier=0, twin=0, modulator=0, breath=0;
        for (int i=0;i<size;i++) {
            double t=i/(double)RATE;
            double level=t<v.attack?t/v.attack:Math.exp(-(t-v.attack)/v.decay);
            double pitch=note+v.bend*Math.exp(-t*3/v.glide)+v.vibrato*Math.sin(t*2*Math.PI*5.2);
            double turn=2*Math.PI*440*Math.pow(2,(pitch-69)/12)/RATE;
            carrier+=turn;
            twin+=turn*1.004;
            modulator+=turn*v.ratio;
            double push=v.index*level*Math.sin(modulator);
            breath+=(r.nextDouble()*2-1-breath)*.18;
            out[from+i]+=force*level*(.7*Math.sin(carrier+push)+.3*Math.sin(twin+push)+v.noise*3*breath);
        }
    }

    private static void crackle(double[] out,Random r,double at) {
        int from=(int)(at*RATE);
        double force=.25+.45*r.nextDouble();
        for (int i=0;i<260 && from+i<out.length;i++) out[from+i]+=force*Math.exp(-i/50.)*(r.nextDouble()*2-1);
    }

    private static short[] finish(double[] wave) {
        // Echo, a soft top end, equal loudness for every voice and a quiet end.
        int delay=(int)(.19*RATE);
        for (int i=delay;i<wave.length;i++) wave[i]+=wave[i-delay]*.32;
        double soft=0, sum=0, peak=1e-9;
        for (int i=0;i<wave.length;i++) {
            soft+=(wave[i]-soft)*.55;
            wave[i]=soft;
            sum+=soft*soft;
            peak=Math.max(peak,Math.abs(soft));
        }
        double gain=Math.min(.17/Math.sqrt(sum/wave.length+1e-12),.9/peak);
        int fade=RATE/4;
        var pcm=new short[wave.length];
        for (int i=0;i<pcm.length;i++)
            pcm[i]=(short)(wave[i]*gain*Math.min(1,(pcm.length-1-i)/(double)fade)*Short.MAX_VALUE);
        return pcm;
    }
    private Electrode() {}
}
