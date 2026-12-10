package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.quests.QuestDataAttachment;
import com.aetheria.util.SkyMountain;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.Set;

/**
 * O Céu do Olimpo: uma dimensão de céu aberto (datapack {@code aetheria:olympus}, um vazio com um único bioma) onde o Monte
 * Olimpo flutua, com o cume em y 250, muito acima das nuvens, coroado pelo templo de Zeus. O Templo do Trovão do overworld
 * vira o seu portão: o ouro daquele altar leva quem está no capítulo de Nilo (ou já o terminou) até o cume, o ouro
 * do altar do cume os traz de volta para baixo, e quem cai da montanha despenca das nuvens sobre o portão
 * com queda lenta, em vez de cair no vazio.
 *
 * A montanha é erguida uma única vez, chunk por chunk, dentro de uma cota de tempo por tick (alguns milissegundos), só depois que alguém
 * abre o capítulo; o progresso é salvo para que um reinício o retome. Só uma crosta é assentada (veja {@link SkyMountain}).
 */
public final class OlympusSky {
    public static final RegistryKey<World> KEY=RegistryKey.of(RegistryKeys.WORLD,Identifier.of(Aetheria.MOD_ID,"olympus"));
    public static final BlockPos SUMMIT=new BlockPos(0,SkyMountain.TOP,0);
    private static final int CHUNK_SPAN=(SkyMountain.EXTENT>>4)+1,CHUNK_SIDE=2*CHUNK_SPAN+1;
    private static final long BUDGET_NANOS=4_000_000L;
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE|Block.SKIP_DROPS;

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        public boolean requested,mountain,temple;public int chunk;
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_olympus_sky");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){var s=new State();s.requested=n.getBoolean("requested");s.mountain=n.getBoolean("mountain");s.temple=n.getBoolean("temple");s.chunk=n.getInt("chunk");return s;}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){n.putBoolean("requested",requested);n.putBoolean("mountain",mountain);n.putBoolean("temple",temple);n.putInt("chunk",chunk);return n;}
    }
    private static int column,templeColumn=-1;private static boolean failed;

    public static ServerWorld world(MinecraftServer s){return s.getWorld(KEY);}
    public static boolean ready(MinecraftServer s){var st=State.get(s);return st.mountain&&st.temple&&world(s)!=null;}
    /** 0..100 para a mensagem "a montanha ainda está subindo". */
    public static int progress(MinecraftServer s){var st=State.get(s);if(st.temple)return 100;return Math.min(99,st.chunk*95/(CHUNK_SIDE*CHUNK_SIDE)+(st.mountain?4:0));}
    public static void request(MinecraftServer s){var st=State.get(s);if(!st.requested){st.requested=true;st.markDirty();Aetheria.LOGGER.info("[OlympusSky] raising the mountain");}}

    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(OlympusSky::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{column=0;templeColumn=-1;failed=false;});
    }
    private static void tick(MinecraftServer s){
        if(failed)return;
        try{
            var sky=world(s);if(sky==null)return;
            // Quem cai da montanha despenca das nuvens sobre o portão, nunca no vazio.
            if(s.getTicks()%5==0)for(var p:sky.getPlayers(p->p.getY()<-24&&p.isAlive()&&!p.isSpectator()))fallHome(s,p);
            var st=State.get(s);
            if(st.mountain&&st.temple)return;
            if(!st.requested){if(s.getTicks()%100==60&&anyoneOnTheWay(s))request(s);return;}
            long until=System.nanoTime()+BUDGET_NANOS;
            if(!st.mountain)mountain(sky,st,until);
            else temple(s,sky,st,until);
        }catch(Exception e){failed=true;Aetheria.LOGGER.error("[OlympusSky] failed",e);}
    }
    private static boolean anyoneOnTheWay(MinecraftServer s){
        for(var p:s.getPlayerManager().getPlayerList()){var d=QuestDataAttachment.get(p);if(d.isActive(OlympusTemple.QUEST)||d.isClaimed(OlympusTemple.QUEST))return true;}
        return false;
    }

    // ---------------------------------------------------------------- erguendo a montanha
    private static void mountain(ServerWorld w,State st,long until){
        int total=CHUNK_SIDE*CHUNK_SIDE;
        while(st.chunk<total){
            int cx=st.chunk%CHUNK_SIDE-CHUNK_SPAN,cz=st.chunk/CHUNK_SIDE-CHUNK_SPAN;
            // Chunks de canto que a montanha nunca alcança são pulados sem carregá-los.
            int nx=Math.max(Math.abs(cx*16+8)-8,0),nz=Math.max(Math.abs(cz*16+8)-8,0);
            if(nx*nx+nz*nz>SkyMountain.EXTENT*SkyMountain.EXTENT){st.chunk++;column=0;st.markDirty();continue;}
            // Pede os próximos chunks com antecedência para que a geração (trivial: eles são vazios) ocorra junto com a construção.
            int[][] ahead=new int[3][];for(int i=0;i<3;i++){int k=Math.min(total-1,st.chunk+i);ahead[i]=new int[]{(k%CHUNK_SIDE-CHUNK_SPAN)*16,(k/CHUNK_SIDE-CHUNK_SPAN)*16};}
            if(!com.aetheria.util.ChunkPrefetch.ready(w,ahead)&&!w.getChunkManager().isChunkLoaded(cx,cz))return;
            for(;column<256;column++){
                if((column&15)==0&&System.nanoTime()>until)return;
                column(w,cx*16+(column&15),cz*16+(column>>4));
            }
            column=0;st.chunk++;st.markDirty();
            if(System.nanoTime()>until)return;
        }
        st.mountain=true;st.markDirty();Aetheria.LOGGER.info("[OlympusSky] mountain raised");
    }
    private static void set(ServerWorld w,BlockPos.Mutable at,int x,int y,int z,BlockState b){w.setBlockState(at.set(x,y,z),b,FLAGS);}
    /** Ruído barato por coluna para salpicar materiais. */
    private static int hash(int x,int y,int z){int h=x*73856093^y*19349663^z*83492791;h^=h>>>13;h*=0x5bd1e995;return (h^h>>>15)&1023;}
    static void column(ServerWorld w,int x,int z){
        int top=SkyMountain.top(x,z);if(top==SkyMountain.NONE)return;
        int bottom=SkyMountain.bottom(x,z),drop=SkyMountain.drop(x,z,top);
        int upper=Math.max(bottom,SkyMountain.crustFloor(x,z,top)),lower=Math.min(top,SkyMountain.crustCeiling(x,z,bottom));
        boolean plateau=(long)x*x+(long)z*z<=(long)SkyMountain.PLATEAU*SkyMountain.PLATEAU;
        var at=new BlockPos.Mutable();
        for(int y=top;y>=upper;y--)set(w,at,x,y,z,upperBlock(x,y,z,top,drop,plateau));
        for(int y=Math.min(lower,upper-1);y>=bottom;y--)set(w,at,x,y,z,y==bottom&&hash(x,y,z)<300?Blocks.TUFF.getDefaultState():hash(x,y,z)<160?Blocks.ANDESITE.getDefaultState():Blocks.STONE.getDefaultState());
        // F16: low walls along both sides of the trail where it crosses level ground, so it reads from afar.
        if(!plateau&&drop<=2&&top<240&&trailEdge(x,z)&&w.getBlockState(at.set(x,top+1,z)).isAir())
            set(w,at,x,top+1,z,(top>=205?Blocks.DIORITE_WALL:Blocks.ANDESITE_WALL).getDefaultState());
        // Oliveiras aqui e ali na grama suave do sopé, mantidas dentro do próprio chunk.
        int lx=x&15,lz=z&15;
        if(top<128&&drop<=1&&!plateau&&lx>=2&&lx<=13&&lz>=2&&lz<=13&&hash(x,7,z)<9)olive(w,at,x,top+1,z);
    }
    /** F16: a trail winding up the mountain (4.5 turns from the foot to the plateau), two blocks wide, in polished stone. */
    private static boolean trail(int x,int z){
        double r=Math.sqrt((double)x*x+(double)z*z);if(r<=SkyMountain.PLATEAU+1)return false;
        double foot=SkyMountain.footRadius(x,z);if(r>=foot-3)return false;
        double turn=(r-SkyMountain.PLATEAU)/(foot-SkyMountain.PLATEAU)*4.5*2*Math.PI;
        double d=Math.atan2(z,x)-turn;d=Math.atan2(Math.sin(d),Math.cos(d));
        return Math.abs(d)*r<1.6;
    }
    /** Just outside the trail, on either side. */
    private static boolean trailEdge(int x,int z){
        double r=Math.sqrt((double)x*x+(double)z*z);if(r<=SkyMountain.PLATEAU+1)return false;
        double foot=SkyMountain.footRadius(x,z);if(r>=foot-3)return false;
        double turn=(r-SkyMountain.PLATEAU)/(foot-SkyMountain.PLATEAU)*4.5*2*Math.PI;
        double d=Math.atan2(z,x)-turn;d=Math.atan2(Math.sin(d),Math.cos(d));
        double off=Math.abs(d)*r;return off>=1.6&&off<2.6;
    }
    /** F16: strata on the bare middle slopes, bands of calcite and tuff that read from far away. */
    private static BlockState stratum(int y,int h){
        int band=Math.floorMod(y+(h>>7),11);
        return band==0?Blocks.CALCITE.getDefaultState():band==5||band==6?Blocks.TUFF.getDefaultState():null;
    }

    private static BlockState upperBlock(int x,int y,int z,int top,int drop,boolean plateau){
        int depth=top-y,h=hash(x,y,z);
        if(plateau)return depth==0?(h<200?Blocks.SNOW_BLOCK:Blocks.CALCITE).getDefaultState():depth<3?Blocks.CALCITE.getDefaultState():Blocks.STONE.getDefaultState();
        boolean cliff=drop>=4;
        if(depth==0){
            if(!cliff&&top<240&&trail(x,z))return (top>=205?Blocks.POLISHED_DIORITE:Blocks.POLISHED_ANDESITE).getDefaultState();
            if(cliff){var band=stratum(y,h);if(band!=null)return band;return (h<300?Blocks.ANDESITE:h<360?Blocks.TUFF:Blocks.STONE).getDefaultState();}
            if(top>=205)return Blocks.SNOW_BLOCK.getDefaultState();
            if(top>=165){var band=stratum(y,h);if(band!=null&&h<700)return band;return (h<220?Blocks.GRAVEL:h<500?Blocks.ANDESITE:Blocks.STONE).getDefaultState();}
            if(top>=125)return (h<260?Blocks.COARSE_DIRT:h<330?Blocks.STONE:Blocks.GRASS_BLOCK).getDefaultState();
            return (h<40?Blocks.COARSE_DIRT:Blocks.GRASS_BLOCK).getDefaultState();
        }
        // Terra só sob grama suave; onde um degrau mostra a lateral, a lateral é de rocha (terraços, não paredões de terra).
        if(drop<=1&&depth<=3&&top<165)return Blocks.DIRT.getDefaultState();
        if(!cliff&&depth<=2&&top>=205)return Blocks.SNOW_BLOCK.getDefaultState();
        var band=stratum(y,h);if(band!=null)return band;
        return (h<140?Blocks.ANDESITE:h<180?Blocks.DIORITE:Blocks.STONE).getDefaultState();
    }
    private static void olive(ServerWorld w,BlockPos.Mutable at,int x,int y,int z){
        for(int i=0;i<4;i++)set(w,at,x,y+i,z,Blocks.OAK_LOG.getDefaultState());
        var leaves=Blocks.AZALEA_LEAVES.getDefaultState().with(net.minecraft.block.LeavesBlock.PERSISTENT,true);
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=3;dy<=5;dy++){
            int r=Math.abs(dx)+Math.abs(dz)+(dy==5?1:0);if(r>3||dx==0&&dz==0&&dy<4)continue;set(w,at,x+dx,y+dy,z+dz,leaves);
        }
    }
    /** O templo do cume: as colunas e ornamentos do próprio templo do portão, e depois os toques do céu. */
    private static void temple(MinecraftServer s,ServerWorld w,State st,long until){
        if(!com.aetheria.util.ChunkPrefetch.area(w,0,0,OlympusTemple.CLEAR+2))return;
        int sx=2*OlympusTemple.CLEAR+1;if(templeColumn<0)templeColumn=0;
        for(;templeColumn<sx*sx;templeColumn++){
            if(System.nanoTime()>until)return;
            int x=templeColumn%sx-OlympusTemple.CLEAR,z=templeColumn/sx-OlympusTemple.CLEAR;
            if(Math.abs(x)>OlympusTemple.HX+3||Math.abs(z)>OlympusTemple.HZ+3)continue;
            OlympusTemple.column(w,SUMMIT,x,z);
        }
        OlympusTemple.ornaments(w,SUMMIT);
        // Anéis de ouro no cume ao redor do templo e quatro para-raios: aqui o céu responde.
        var at=new BlockPos.Mutable();
        for(int a=0;a<360;a+=3){double r=Math.toRadians(a);int x=(int)Math.round(Math.cos(r)*31),z=(int)Math.round(Math.sin(r)*31);set(w,at,x,SkyMountain.TOP,z,Blocks.GOLD_BLOCK.getDefaultState());}
        for(int[] c:new int[][]{{-31,0},{31,0},{0,-31},{0,31}}){for(int y=1;y<=5;y++)set(w,at,c[0],SkyMountain.TOP+y,c[1],(y==5?Blocks.CHISELED_QUARTZ_BLOCK:Blocks.QUARTZ_PILLAR).getDefaultState());set(w,at,c[0],SkyMountain.TOP+6,c[1],Blocks.LIGHTNING_ROD.getDefaultState());}
        st.temple=true;st.markDirty();templeColumn=-1;s.getOverworld().getPersistentStateManager().save();
        Aetheria.LOGGER.info("[OlympusSky] summit temple complete");
        for(var p:s.getPlayerManager().getPlayerList())com.aetheria.quests.QuestService.syncToClient(p);
    }

    // ---------------------------------------------------------------- viagem
    /** Subida a partir do altar do portão: até o cume, ou um aviso de quanto a montanha já subiu. */
    public static boolean ascend(ServerPlayerEntity p){
        var s=p.getServer();var sky=world(s);
        if(sky==null){p.sendMessage(Text.translatable("olympus.aetheria.missing").formatted(Formatting.RED),true);return false;}
        if(!ready(s)){request(s);p.sendMessage(Text.translatable("olympus.aetheria.rising",progress(s)).formatted(Formatting.GOLD),true);return false;}
        p.teleport(sky,SUMMIT.getX()+.5,SUMMIT.getY()+1,SUMMIT.getZ()+OlympusTemple.HZ-3.5,Set.of(),180,0);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING,100,0,false,false));
        sky.playSound(null,p.getBlockPos(),net.minecraft.sound.SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,net.minecraft.sound.SoundCategory.WEATHER,1.5F,1.2F);
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,50,20));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("olympus.aetheria.title").formatted(Formatting.GOLD)));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("olympus.aetheria.subtitle").formatted(Formatting.WHITE)));
        return true;
    }
    /** Descida do altar do cume até o portão (ou até o spawn do mundo, se o portão não foi erguido). */
    public static void descend(ServerPlayerEntity p){
        var s=p.getServer();var gate=OlympusTemple.center(s);var o=s.getOverworld();
        if(gate!=null)p.teleport(o,gate.getX()+.5,gate.getY()+1,gate.getZ()+OlympusTemple.HZ-3.5,Set.of(),180,0);
        else{var sp=o.getSpawnPos();p.teleport(o,sp.getX()+.5,o.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,sp.getX(),sp.getZ())+1,sp.getZ()+.5,Set.of(),p.getYaw(),0);}
    }
    private static void fallHome(MinecraftServer s,ServerPlayerEntity p){
        var gate=OlympusTemple.center(s);var o=s.getOverworld();
        double x=gate!=null?gate.getX()+.5:o.getSpawnPos().getX()+.5,z=gate!=null?gate.getZ()+OlympusTemple.HZ-3.5:o.getSpawnPos().getZ()+.5;
        double y=Math.min(o.getTopY()-8,(gate!=null?gate.getY():o.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,(int)x,(int)z))+60);
        p.fallDistance=0;p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING,400,0,false,true));
        p.teleport(o,x,y,z,Set.of(),p.getYaw(),p.getPitch());
        p.sendMessage(Text.translatable("olympus.aetheria.fell").formatted(Formatting.GRAY),true);
    }
    public static String status(MinecraftServer s){var st=State.get(s);return "Céu: dimension="+(world(s)!=null)+" requested="+st.requested+" mountain="+st.mountain+" chunk="+st.chunk+"/"+CHUNK_SIDE*CHUNK_SIDE+" temple="+st.temple;}
    private OlympusSky(){}
}
