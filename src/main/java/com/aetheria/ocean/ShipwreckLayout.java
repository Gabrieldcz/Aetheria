package com.aetheria.ocean;

import java.util.*;

/** Matemática pura de layout dos locais de naufrágio (sem classes do jogo), compartilhada pela estrutura, pela peça e pelos testes. */
public final class ShipwreckLayout {
    public enum Kind {
        FISHING_BOAT(3,16),CARAVEL(8,32),GALLEON(14,48),WARSHIP(22,90),COG(6,32),GRAVEYARD(12,48),BEACHED(-4,2);
        public final int minDepth,maxDepth;
        Kind(int min,int max){minDepth=min;maxDepth=max;}
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static Kind of(String s){return valueOf(s.toUpperCase(Locale.ROOT));}
    }
    /** Um navio do local: seu deslocamento em relação ao centro do local e como ele assentou. */
    public record Spec(Kind kind,int dx,int dz,float yaw,float roll,float pitch,int bury,int len,int beam,int depth,int broken,long seed){}
    public static List<Spec> layout(Kind kind,long seed){
        var r=new java.util.Random(seed);var out=new ArrayList<Spec>();
        if(kind==Kind.GRAVEYARD){
            int n=3+r.nextInt(3);double a0=r.nextDouble()*6.28;
            for(int i=0;i<n;i++){
                Kind k=i==0?(r.nextBoolean()?Kind.GALLEON:Kind.CARAVEL):switch(r.nextInt(4)){case 0->Kind.FISHING_BOAT;case 1->Kind.COG;default->Kind.CARAVEL;};
                double a=a0+i*2.3+r.nextDouble()*.6;int d=i==0?0:12+r.nextInt(12);
                out.add(hull(k,(int)Math.round(Math.cos(a)*d),(int)Math.round(Math.sin(a)*d),r,false));
            }
            return out;
        }
        out.add(hull(kind==Kind.BEACHED?(r.nextInt(3)==0?Kind.FISHING_BOAT:Kind.CARAVEL):kind,0,0,r,kind==Kind.BEACHED));
        return out;
    }
    private static Spec hull(Kind k,int dx,int dz,java.util.Random r,boolean beached){
        int len,beam,depth;
        switch(k){
            case FISHING_BOAT->{len=9+r.nextInt(3);beam=5;depth=2;}
            case CARAVEL->{len=18+r.nextInt(5);beam=7;depth=4;}
            case GALLEON->{len=30+r.nextInt(6);beam=11;depth=6;}
            case WARSHIP->{len=33+r.nextInt(5);beam=12;depth=7;}
            default->{len=16+r.nextInt(5);beam=9;depth=4;}
        }
        float roll;
        if(k==Kind.FISHING_BOAT&&!beached&&r.nextInt(3)==0)roll=168+r.nextFloat()*12;
        else roll=(r.nextBoolean()?1:-1)*(beached?16+r.nextFloat()*18:4+r.nextFloat()*(k==Kind.WARSHIP?20:30));
        float pitch=(r.nextFloat()-.5F)*(beached?5:12);
        int bury=beached?2+r.nextInt(2):1+r.nextInt(3);
        boolean breaks=!beached&&(k==Kind.GALLEON||k==Kind.WARSHIP?r.nextInt(3)>0:k==Kind.CARAVEL&&r.nextInt(4)==0);
        return new Spec(k,dx,dz,r.nextFloat()*360,roll,pitch,bury,len,beam,depth,breaks?len/2-2+r.nextInt(5):-1,r.nextLong());
    }
    /** R = Ry(yaw)·Rz(pitch)·Rx(roll), em ordem de linhas; o yaw segue a convenção do Minecraft (0 = +Z, proa do navio no +X local). */
    static double[] rot(double yawDeg,double pitchDeg,double rollDeg){
        double y=Math.toRadians(yawDeg+90),p=Math.toRadians(pitchDeg),r=Math.toRadians(rollDeg);
        double cy=Math.cos(y),sy=Math.sin(y),cp=Math.cos(p),sp=Math.sin(p),cr=Math.cos(r),sr=Math.sin(r);
        double[] ry={cy,0,-sy,0,1,0,sy,0,cy},rz={cp,-sp,0,sp,cp,0,0,0,1},rx={1,0,0,0,cr,-sr,0,sr,cr};
        return mul(mul(ry,rz),rx);
    }
    private static double[] mul(double[] a,double[] b){double[] o=new double[9];for(int i=0;i<3;i++)for(int j=0;j<3;j++)o[i*3+j]=a[i*3]*b[j]+a[i*3+1]*b[3+j]+a[i*3+2]*b[6+j];return o;}
    static long h(long seed,int x,int y,int z){long v=seed^(x*0x9E3779B97F4A7C15L)^(y*0xC2B2AE3D27D4EB4FL)^(z*0x165667B19E3779F9L);v^=v>>>31;v*=0xBF58476D1CE4E5B9L;v^=v>>>29;return v&Long.MAX_VALUE;}
    private ShipwreckLayout(){}
}
