package com.aetheria.expansion;

import com.aetheria.network.CameraShakePayload;
import net.minecraft.block.*;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import org.joml.Vector3f;
import java.util.*;

/**
 * The End answers the dragon's death. In a few seconds the island around the exit portal becomes the Sanctuary of the
 * End (a ring of black stone and end stone with a crying-obsidian halo, purpur spokes, eight broken columns with soul
 * braziers, a great gate at the back and a processional path from the portal). Then a pillar rises from its centre,
 * the ground trembling under every player, and once it stands Herobrine appears on top and begins his entrance.
 *
 * <p>Everything is built a slice per tick (no long server stall). The pillar rises as block displays whose
 * transformation is interpolated by the client, so the motion is smooth; when it stops they become real blocks.</p>
 */
public final class EndFinale {
    public static final int RADIUS=15,PILLAR=14,RISE=160;
    /** Notify clients, skip neighbour shape updates: the sanctuary is placed as a whole. */
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE;
    private static final String TAG="aetheria_finale";
    private enum Stage {FLOOR,DECOR,PAUSE,RISE,SETTLE,CROWN}
    private record Piece(int dx,int dy,int dz,BlockState state){}
    private static final class Job {
        final ServerWorld w;final BlockPos c;final int fy;Stage stage=Stage.FLOOR;int step,tick;
        final List<DisplayEntity.BlockDisplayEntity> displays=new ArrayList<>();final List<Piece> pillar=pillar();
        Job(ServerWorld w,BlockPos c){this.w=w;this.c=c;this.fy=c.getY();}
    }
    private static Job job;

    public static boolean active(){return job!=null;}
    /** {@code center} is the floor block at the middle of the sanctuary (players stand one above). */
    public static void start(ServerWorld w,BlockPos center){
        for(var e:w.getEntitiesByType(EntityType.BLOCK_DISPLAY,new Box(center).expand(RADIUS+8),d->d.getCommandTags().contains(TAG)))e.discard();
        job=new Job(w,center);
        for(var p:players(job))p.sendMessage(Text.translatable("message.aetheria.end.answers").formatted(Formatting.DARK_PURPLE,Formatting.ITALIC),true);
        com.aetheria.registry.ModSounds.play(w,Vec3d.ofCenter(center),"arena_rise",SoundCategory.HOSTILE,3,.6F);
        com.aetheria.Aetheria.LOGGER.info("[EndFinale] sanctuary begins at {}",center);
    }
    public static void stop(){if(job!=null){for(var d:job.displays)d.discard();job=null;}}

    public static void tick(MinecraftServer s){
        var j=job;if(j==null)return;
        if(j.w.getServer()!=s||j.w.isClient()){job=null;return;}
        if(j.stage==Stage.FLOOR||j.stage==Stage.DECOR||j.stage==Stage.SETTLE)unbury(j);
        switch(j.stage){
            case FLOOR->floor(j);
            case DECOR->decor(j);
            case PAUSE->{if(++j.tick>=30){j.stage=Stage.RISE;j.tick=0;beginRise(j);}}
            case RISE->rise(j);
            case SETTLE->{if(++j.tick>=36){j.stage=Stage.CROWN;j.tick=0;}else if(j.tick%6==0)shake(j,10,.35F);}
            case CROWN->crown(j);
        }
    }

    // ---------------------------------------------------------------- the sanctuary
    /** One x column of the round floor per tick: the pattern, a foundation down to the island, clear headroom. */
    private static void floor(Job j){
        int x=j.step-RADIUS-1;
        for(int z=-RADIUS-1;z<=RADIUS+1;z++){
            double d=Math.sqrt(x*x+z*z);if(d>RADIUS+.5)continue;
            column(j,x,z,pattern(x,z,d),d>RADIUS-1.2);
            if(z%5==0&&j.w.random.nextInt(3)==0)j.w.spawnParticles(ParticleTypes.REVERSE_PORTAL,j.c.getX()+x+.5,j.fy+1.2,j.c.getZ()+z+.5,3,.3,.4,.3,.05);
        }
        if(j.step%5==0){com.aetheria.registry.ModSounds.play(j.w,Vec3d.ofCenter(j.c),"earth_quake",SoundCategory.HOSTILE,1.6F,.7F);shake(j,10,.3F);}
        if(++j.step>RADIUS*2+2){j.stage=Stage.DECOR;j.step=0;}
    }
    private static void column(Job j,int x,int z,BlockState top,boolean edge){
        var p=new BlockPos.Mutable(j.c.getX()+x,j.fy,j.c.getZ()+z);
        set(j,p,top);
        for(int y=j.fy-1;y>=j.fy-12;y--){p.setY(y);var s=j.w.getBlockState(p);if(s.isFullCube(j.w,p)||protectedBlock(s))break;set(j,p,edge?Blocks.END_STONE_BRICKS.getDefaultState():Blocks.END_STONE.getDefaultState());}
        for(int y=j.fy+1;y<=j.fy+18;y++){p.setY(y);var s=j.w.getBlockState(p);if(!s.isAir()&&!protectedBlock(s))set(j,p,Blocks.AIR.getDefaultState());}
    }
    /** Rings and spokes read from the centre: crying-obsidian halo, purpur spokes, an amethyst ring, an obsidian rim. */
    private static BlockState pattern(int x,int z,double d){
        double angle=Math.atan2(z,x),step=Math.PI/4,off=angle-Math.round(angle/step)*step;
        boolean spoke=Math.abs(off)*d<.6;int hash=(x*73856093)^(z*19349663);
        if(d<=2.5)return Blocks.POLISHED_BLACKSTONE.getDefaultState();
        if(d<=4.5)return Blocks.CRYING_OBSIDIAN.getDefaultState();
        if(d>RADIUS-1.2)return Blocks.OBSIDIAN.getDefaultState();
        if(Math.abs(d-11)<.6)return Blocks.AMETHYST_BLOCK.getDefaultState();
        if(spoke&&d>=5)return Blocks.PURPUR_BLOCK.getDefaultState();
        if(d>=6&&d<=9)return Blocks.END_STONE_BRICKS.getDefaultState();
        return Math.floorMod(hash,100)<18?Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState():Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
    }
    /** Columns, the gate and the processional path, one piece per tick. */
    private static void decor(Job j){
        int k=j.step++;
        if(k<8){
            double a=(k+.5)*Math.PI/4;int x=(int)Math.round(Math.cos(a)*(RADIUS-2)),z=(int)Math.round(Math.sin(a)*(RADIUS-2)),h=6+(k*37)%5;
            for(int y=1;y<=h;y++)set(j,x,y,z,y==h/2+1?Blocks.CRYING_OBSIDIAN:Blocks.OBSIDIAN);
            set(j,x,h+1,z,Blocks.CHISELED_POLISHED_BLACKSTONE);set(j,x,h+2,z,Blocks.END_ROD);
            int bx=(int)Math.round(Math.cos(a)*(RADIUS-4)),bz=(int)Math.round(Math.sin(a)*(RADIUS-4));
            set(j,bx,1,bz,Blocks.SOUL_CAMPFIRE);
            j.w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,j.c.getX()+bx+.5,j.fy+1.5,j.c.getZ()+bz+.5,12,.2,.4,.2,.03);
            com.aetheria.registry.ModSounds.play(j.w,new Vec3d(j.c.getX()+x,j.fy+2,j.c.getZ()+z),"thorn_crack",SoundCategory.HOSTILE,1,.6F);
        }else if(k==8){
            // The gate of the End behind the pillar: two towers, a lintel, hanging soul lanterns.
            int gz=RADIUS-1;
            for(int x:new int[]{-6,-5,5,6})for(int y=1;y<=12;y++)set(j,x,y,gz,y%3==0?Blocks.CRYING_OBSIDIAN:Blocks.OBSIDIAN);
            for(int x=-6;x<=6;x++)set(j,x,13,gz,Blocks.OBSIDIAN);
            for(int x=-4;x<=4;x++)set(j,x,14,gz,Blocks.PURPUR_BLOCK);
            set(j,0,15,gz,Blocks.CHISELED_POLISHED_BLACKSTONE);set(j,0,16,gz,Blocks.END_ROD);set(j,-4,15,gz,Blocks.END_ROD);set(j,4,15,gz,Blocks.END_ROD);
            for(int x:new int[]{-2,0,2}){for(int y=10;y<=12;y++)set(j,x,y,gz,Blocks.CHAIN);set(j,new BlockPos(j.c.getX()+x,j.fy+9,j.c.getZ()+gz),Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING,true));}
        }else if(k==9){
            // The processional path from the exit portal to the sanctuary's north edge, between soul braziers.
            for(int z=-RADIUS-5;z<=-RADIUS;z++){
                for(int x=-1;x<=1;x++)column(j,x,z,(z&1)==0?Blocks.END_STONE_BRICKS.getDefaultState():Blocks.PURPUR_BLOCK.getDefaultState(),true);
                if((z&1)==0)for(int x:new int[]{-3,3}){column(j,x,z,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(),true);set(j,x,1,z,Blocks.SOUL_CAMPFIRE);}
            }
        }else{
            j.stage=Stage.PAUSE;j.tick=0;
            for(var p:players(j))p.sendMessage(Text.translatable("message.aetheria.end.trembles").formatted(Formatting.GRAY,Formatting.ITALIC),true);
        }
    }

    // ---------------------------------------------------------------- the pillar
    /** The pillar, from its foot (dy 0, flush with the floor) to the end rods on top. */
    private static List<Piece> pillar(){
        var out=new ArrayList<Piece>();
        for(int dy=0;dy<=PILLAR+1;dy++)for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            boolean wide=Math.abs(dx)==2||Math.abs(dz)==2,corner=Math.abs(dx)==2&&Math.abs(dz)==2;BlockState s=null;
            if(dy<=1)s=corner?Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState():Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
            else if(dy<PILLAR-1){if(!wide)s=dy%4==0&&(dx==0)!=(dz==0)?Blocks.CRYING_OBSIDIAN.getDefaultState():Blocks.OBSIDIAN.getDefaultState();}
            else if(dy==PILLAR-1)s=Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
            else if(dy==PILLAR)s=wide?Blocks.PURPUR_BLOCK.getDefaultState():dx==0&&dz==0?Blocks.CRYING_OBSIDIAN.getDefaultState():Blocks.POLISHED_BLACKSTONE.getDefaultState();
            else if(corner)s=Blocks.END_ROD.getDefaultState();
            if(s!=null)out.add(new Piece(dx,dy,dz,s));
        }
        return out;
    }
    /** Breaks the floor open, digs the shaft and spawns the pillar below ground as displays. */
    private static void beginRise(Job j){
        var p=new BlockPos.Mutable();
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=j.fy;y>=j.fy-PILLAR-2;y--){
            p.set(j.c.getX()+dx,y,j.c.getZ()+dz);var s=j.w.getBlockState(p);if(s.isAir()||protectedBlock(s))continue;
            if(y==j.fy)j.w.syncWorldEvent(net.minecraft.world.WorldEvents.BLOCK_BROKEN,p,Block.getRawIdFromState(s));
            j.w.setBlockState(p,Blocks.AIR.getDefaultState(),FLAGS);
        }
        float depth=PILLAR+2;
        for(var piece:j.pillar){
            var d=EntityType.BLOCK_DISPLAY.create(j.w);if(d==null)continue;
            d.setBlockState(piece.state());d.addCommandTag(TAG);
            d.refreshPositionAndAngles(j.c.getX()+piece.dx(),j.fy+piece.dy(),j.c.getZ()+piece.dz(),0,0);
            d.setTransformation(new AffineTransformation(new Vector3f(0,-depth,0),null,null,null));
            d.setViewRange(4F);
            j.w.spawnEntity(d);j.displays.add(d);
        }
        com.aetheria.registry.ModSounds.play(j.w,Vec3d.ofCenter(j.c),"arena_rise",SoundCategory.HOSTILE,3.5F,.5F);
        com.aetheria.registry.ModSounds.play(j.w,Vec3d.ofCenter(j.c),"boss_arena",SoundCategory.HOSTILE,3,.45F);
        com.aetheria.Aetheria.LOGGER.info("[EndFinale] pillar rises displays={}",j.displays.size());
    }
    /** Heavy stone: a slow start, a steady climb, a slow stop; the whole pillar trembles and the ground shakes. */
    private static void rise(Job j){
        int t=++j.tick;float x=Math.min(1,t/(float)RISE),ease=x*x*(3-2*x);
        float depth=PILLAR+2,offset=depth*(1-ease),tremble=.06F*(1-x*.6F);
        if(t%4==1||t>=RISE){
            float jx=t>=RISE?0:(j.w.random.nextFloat()*2-1)*tremble,jz=t>=RISE?0:(j.w.random.nextFloat()*2-1)*tremble;
            var shape=new AffineTransformation(new Vector3f(jx,-offset,jz),null,null,null);
            for(var d:j.displays){d.setTransformation(shape);d.setInterpolationDuration(4);d.setStartInterpolation(0);}
        }
        if(t%8==0)shake(j,12,.9F+.8F*x);
        if(t%20==0)com.aetheria.registry.ModSounds.play(j.w,Vec3d.ofCenter(j.c),"earth_quake",SoundCategory.HOSTILE,2.4F,.55F+.1F*x);
        // Dust and shards burst from the rim of the opening while the stone grinds past it.
        var dust=new BlockStateParticleEffect(ParticleTypes.BLOCK,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        for(int k=0;k<4;k++){double a=j.w.random.nextDouble()*Math.PI*2;j.w.spawnParticles(dust,j.c.getX()+.5+Math.cos(a)*2.9,j.fy+1.1,j.c.getZ()+.5+Math.sin(a)*2.9,3,.15,.1,.15,.15);}
        if(t%3==0)j.w.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,j.c.getX()+.5,j.fy+1,j.c.getZ()+.5,2,1.6,.2,1.6,.01);
        if(t>=RISE){
            // In place: the displays become stone, and the shaft below the foot is filled again.
            var p=new BlockPos.Mutable();
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=j.fy-1;y>=j.fy-PILLAR-2;y--){p.set(j.c.getX()+dx,y,j.c.getZ()+dz);if(j.w.getBlockState(p).isAir())j.w.setBlockState(p,Blocks.END_STONE.getDefaultState(),FLAGS);}
            for(var piece:j.pillar)set(j,new BlockPos(j.c.getX()+piece.dx(),j.fy+piece.dy(),j.c.getZ()+piece.dz()),piece.state());
            for(var d:j.displays)d.discard();j.displays.clear();
            shake(j,20,1.8F);
            com.aetheria.registry.ModSounds.play(j.w,Vec3d.ofCenter(j.c),"boss_impact_void",SoundCategory.HOSTILE,3,.5F);
            j.w.spawnParticles(ParticleTypes.EXPLOSION,j.c.getX()+.5,j.fy+1.5,j.c.getZ()+.5,6,2.5,.3,2.5,0);
            j.stage=Stage.SETTLE;j.tick=0;
            com.aetheria.Aetheria.LOGGER.info("[EndFinale] pillar stands top={}",j.fy+PILLAR+1);
        }
    }
    /** Lightning on the summit, and Herobrine is there: his entrance starts from the top of the pillar. */
    private static void crown(Job j){
        var top=new Vec3d(j.c.getX()+.5,j.fy+PILLAR+1,j.c.getZ()+.5);
        var bolt=EntityType.LIGHTNING_BOLT.create(j.w);if(bolt!=null){bolt.setCosmetic(true);bolt.refreshPositionAfterTeleport(top);j.w.spawnEntity(bolt);}
        j.w.spawnParticles(ParticleTypes.FLASH,top.x,top.y+1,top.z,2,0,0,0,0);
        // He lands in front of the pillar, on the side facing the portal (where the players come from).
        var landing=new Vec3d(j.c.getX()+.5,j.fy+1,j.c.getZ()-6.5);
        EndDescent.summonOnPillar(j.w,top,landing);
        job=null;
    }

    // ---------------------------------------------------------------- helpers
    /** The floor is filled up to the sanctuary's level and the pillar takes the centre: anyone caught inside new stone
     *  is lifted to the first free space above, never left to suffocate. */
    private static void unbury(Job j){
        for(var p:j.w.getPlayers(p->p.isAlive()&&!p.isSpectator()&&Math.abs(p.getX()-j.c.getX())<RADIUS+8&&Math.abs(p.getZ()-j.c.getZ())<RADIUS+8)){
            if(j.w.isSpaceEmpty(p))continue;
            var at=p.getBlockPos().mutableCopy();int limit=at.getY()+PILLAR+24;
            while(at.getY()<limit&&!j.w.isSpaceEmpty(p,p.getBoundingBox().offset(0,at.getY()-p.getY(),0)))at.move(0,1,0);
            p.requestTeleport(p.getX(),at.getY(),p.getZ());
        }
    }
    private static List<net.minecraft.server.network.ServerPlayerEntity> players(Job j){return j.w.getPlayers(p->p.squaredDistanceTo(Vec3d.ofCenter(j.c))<128*128);}
    private static void shake(Job j,int ticks,float strength){for(var p:players(j)){double d=Math.sqrt(p.squaredDistanceTo(Vec3d.ofCenter(j.c)));float k=(float)Math.max(.25,1-d/96);CameraShakePayload.send(p,ticks,strength*k);}}
    private static boolean protectedBlock(BlockState s){return s.isOf(Blocks.BEDROCK)||s.isOf(Blocks.END_PORTAL)||s.isOf(Blocks.END_GATEWAY)||s.isOf(Blocks.DRAGON_EGG);}
    private static void set(Job j,int x,int y,int z,Block b){set(j,new BlockPos(j.c.getX()+x,j.fy+y,j.c.getZ()+z),b.getDefaultState());}
    private static void set(Job j,BlockPos p,BlockState s){if(!protectedBlock(j.w.getBlockState(p)))j.w.setBlockState(p,s,FLAGS);}
    private EndFinale(){}
}
