package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.quests.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/**
 * A Cidadela de Asfódelo: o salão do trono de Hades, escavado no Nether num ponto fixo em relação ao spawn da história
 * (spawn/8 + (160, -120)), erguida algumas colunas por tick assim que seus chunks carregam (nunca gerada na thread do servidor).
 * A round hall of blackstone under a carved dome, a moat with four bridges, eight basalt columns (cover from the
 * blows that travel along the floor: lanes, sweeps, the thrown bident; not from the soul rain or the judgement), the
 * trono ao norte, um caminho de solo de almas onde Caronte rema e quatro túneis que saem para as cavernas. O fosso é de magma, não
 * de lava: um knockback ali machuca, mas nunca leva as coisas do jogador. Perséfone espera junto ao
 * trono; Cérbero, Caronte e Hades despertam quando o capítulo deles chega.
 */
public final class AsphodelCitadel {
    public static final int OFFSET_X=160,OFFSET_Z=-120,Y=64,FLOOR=24,MOAT=26,HALL=30,TUNNEL=52;
    /** F16: the cavern opened round the dome, out to CAVE, under a vault CAVE_TOP high over the centre (nota 3: the hall sat in solid rock). */
    static final int CAVE=48,CAVE_TOP=46;
    static int vault(double r){return (int)Math.round(CAVE_TOP*Math.sqrt(Math.max(0,1-(r/(CAVE+4))*(r/(CAVE+4)))));}
    public static final List<String> QUESTS=List.of("sub_01_brasas","sub_02_cerbero","sub_03_caronte","sub_04_hades");

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        public boolean built;public Integer x,z;public UUID persefone,cerberus,charon,hades;public int hadesDefeats,cerberusDefeats,charonDefeats;
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_underworld");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){
            var s=new State();s.built=n.getBoolean("built");if(n.contains("x")){s.x=n.getInt("x");s.z=n.getInt("z");}
            if(n.containsUuid("persefone"))s.persefone=n.getUuid("persefone");if(n.containsUuid("cerberus"))s.cerberus=n.getUuid("cerberus");
            if(n.containsUuid("charon"))s.charon=n.getUuid("charon");if(n.containsUuid("hades"))s.hades=n.getUuid("hades");s.hadesDefeats=n.getInt("hadesDefeats");s.cerberusDefeats=n.getInt("cerberusDefeats");s.charonDefeats=n.getInt("charonDefeats");return s;
        }
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
            n.putBoolean("built",built);if(x!=null){n.putInt("x",x);n.putInt("z",z);}
            if(persefone!=null)n.putUuid("persefone",persefone);if(cerberus!=null)n.putUuid("cerberus",cerberus);if(charon!=null)n.putUuid("charon",charon);if(hades!=null)n.putUuid("hades",hades);
            n.putInt("hadesDefeats",hadesDefeats);n.putInt("cerberusDefeats",cerberusDefeats);n.putInt("charonDefeats",charonDefeats);return n;
        }
    }
    private static int column=-1;
    private static boolean failed;
    private static final Map<String,Integer> absent=new HashMap<>();

    public static BlockPos center(MinecraftServer s){var st=State.get(s);return st.built&&st.x!=null?new BlockPos(st.x,Y,st.z):null;}
    public static boolean hadesDefeated(MinecraftServer s){return State.get(s).hadesDefeats>0;}
    static ServerWorld nether(MinecraftServer s){return s.getWorld(World.NETHER);}

    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(AsphodelCitadel::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{column=-1;failed=false;absent.clear();});
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(AsphodelCitadel::offering);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(c->c.hasPermissionLevel(2)).then(literal("underworld")
            .then(literal("tp").executes(c->{var s=c.getSource().getServer();var at=center(s);if(at==null){c.getSource().sendError(Text.translatable("command.aetheria.underworld.citadel_missing"));return 0;}
                c.getSource().getPlayerOrThrow().teleport(nether(s),at.getX()+.5,at.getY()+1,at.getZ()+21.5,Set.of(),180,0);return 1;}))
            .then(literal("cover").executes(c->cover(c.getSource(),false)).then(literal("open").executes(c->cover(c.getSource(),true))))
            .then(literal("build").executes(c->{var st=State.get(c.getSource().getServer());st.built=false;st.markDirty();column=0;failed=false;return 1;}))
            .then(literal("status").executes(c->{var s=c.getSource().getServer();var st=State.get(s);c.getSource().sendFeedback(()->Text.literal("Asfódelo: built="+st.built+" at="+st.x+","+Y+","+st.z+" column="+column+" hadesDefeats="+st.hadesDefeats),false);return 1;}))
            .then(literal("summon").then(argument("boss",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(List.of("cerberus","charon","hades"),b)).executes(c->{
                var s=c.getSource().getServer();return summon(s,com.mojang.brigadier.arguments.StringArgumentType.getString(c,"boss"))?1:0;}))))));
    }

    /**
     * QA only (UnderworldTour): Hades and the player on one line through the first basalt column (its middle is 18 east,
     * 8 south of the centre), or with {@code open} on the clear line due east between two columns; Hades throws the
     * bident at once. Behind the column the throw must not wound; in the open it must.
     */
    private static int cover(net.minecraft.server.command.ServerCommandSource src,boolean open)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var s=src.getServer();var at=center(s);var p=src.getPlayerOrThrow();if(at==null)return 0;var w=nether(s);
        var h=w.getEntitiesByClass(HadesEntity.class,new net.minecraft.util.math.Box(at).expand(48),e->e.isAlive()).stream().findFirst().orElse(null);if(h==null)return 0;
        double ux=open?1:18/Math.hypot(18,8),uz=open?0:8/Math.hypot(18,8),mx=at.getX()+(open?19.7:18),mz=at.getZ()+(open?.5:8);
        h.refreshPositionAndAngles(mx-ux*11,at.getY()+1,mz-uz*11,0,0);h.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
        p.teleport(w,mx+ux*3.5,at.getY()+1,mz+uz*3.5,Set.of(),(float)Math.toDegrees(Math.atan2(-ux,uz))+180,0);
        h.qaStart(com.aetheria.util.UnderworldRules.H_THROW);return 1;
    }

    private static void tick(MinecraftServer s){
        var w=nether(s);if(w==null||failed)return;
        var st=State.get(s);
        try{
            if(!st.built){
                // Só depois que alguém desceu: ninguém espera por um salão que não pode ver.
                if(column<0){if(s.getTicks()%100!=0||w.getPlayers().isEmpty())return;column=0;}
                build(s,w,st);return;
            }
            if(s.getTicks()%20==0)story(s,w,st);
        }catch(Exception e){failed=true;Aetheria.LOGGER.error("[Asphodel] failed",e);}
    }

    // ---------------------------------------------------------------- construção
    private static void set(ServerWorld w,int cx,int cz,int x,int y,int z,BlockState b){w.setBlockState(new BlockPos(cx+x,Y+y,cz+z),b,Block.NOTIFY_LISTENERS|Block.SKIP_DROPS);}
    private static void build(MinecraftServer s,ServerWorld w,State st){
        if(st.x==null){
            var cities=com.aetheria.city.CityWorldState.get(s.getOverworld());
            int sx=cities.storySpawnX!=null?cities.storySpawnX:s.getOverworld().getSpawnPos().getX(),sz=cities.storySpawnZ!=null?cities.storySpawnZ:s.getOverworld().getSpawnPos().getZ();
            st.x=Math.floorDiv(sx,8)+OFFSET_X;st.z=Math.floorDiv(sz,8)+OFFSET_Z;st.markDirty();
            Aetheria.LOGGER.info("[Asphodel] site {} {} {}",st.x,Y,st.z);
        }
        int cx=st.x,cz=st.z;
        if(!com.aetheria.util.ChunkPrefetch.area(w,cx,cz,TUNNEL+2))return;
        int size=2*TUNNEL+1;
        // Uma cota de colunas trabalhadas por tick (cerca de 600 escritas de bloco): o salão sobe em ~25 s sem travar.
        for(int work=0;work<20&&column<size*size;column++){
            int x=column%size-TUNNEL,z=column/size-TUNNEL;double r=Math.hypot(x,z);
            if(r<=HALL){hallColumn(w,cx,cz,x,z,r);openAbove(w,cx,cz,x,z,r);work+=2;}
            else if(r<=HALL+3){wallColumn(w,cx,cz,x,z,r);work+=2;}
            else if(r<=CAVE){caveColumn(w,cx,cz,x,z,r);work+=2;}
            else if(Math.abs(x)<=1&&Math.abs(z)>HALL||Math.abs(z)<=1&&Math.abs(x)>HALL){tunnelColumn(w,cx,cz,x,z);work++;}
        }
        if(column<size*size)return;
        ornaments(w,cx,cz);
        st.built=true;st.markDirty();s.getOverworld().getPersistentStateManager().save();column=-1;
        Aetheria.LOGGER.info("[Asphodel] complete {} {} {}",cx,Y,cz);
        for(var p:s.getPlayerManager().getPlayerList())QuestService.syncToClient(p);
    }
    private static void hallColumn(ServerWorld w,int cx,int cz,int x,int z,double r){
        int dome=(int)Math.round(5+15*Math.sqrt(Math.max(0,1-(r/(HALL+1))*(r/(HALL+1)))));
        for(int y=1;y<=dome;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());
        // Uma crosta sobre a cúpula para que quedas de lava e o fogo dos ghasts fiquem do lado de fora.
        for(int y=dome+1;y<=dome+2;y++){var p=new BlockPos(cx+x,Y+y,cz+z);var b=w.getBlockState(p);if(b.isAir()||!b.getFluidState().isEmpty())set(w,cx,cz,x,y,z,Blocks.BLACKSTONE.getDefaultState());}
        for(int y=-6;y<0;y++)set(w,cx,cz,x,y,z,y==-1?Blocks.POLISHED_BLACKSTONE.getDefaultState():Blocks.BLACKSTONE.getDefaultState());
        BlockState floor;
        if(r<=FLOOR){
            int ring=(int)r;boolean spoke=(Math.abs(x)==Math.abs(z)||x==0||z==0)&&ring>4;
            floor=ring==6||ring==14||ring==22?Blocks.GILDED_BLACKSTONE.getDefaultState():spoke?Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState():(x+z&1)==0?Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState():Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState();
            if(ring<=2)floor=Blocks.CRYING_OBSIDIAN.getDefaultState();
        }else if(r<=MOAT+.5){
            boolean bridge=Math.abs(x)<=1||Math.abs(z)<=1;
            floor=bridge?Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState():Blocks.MAGMA_BLOCK.getDefaultState();
            if(!bridge)set(w,cx,cz,x,-1,z,Blocks.BLACKSTONE.getDefaultState());
        }else floor=(x*7+z*13&3)==0?Blocks.SOUL_SAND.getDefaultState():Blocks.SOUL_SOIL.getDefaultState();
        set(w,cx,cz,x,0,z,floor);
        if(r>MOAT+.5&&r<=MOAT+1.5&&!(Math.abs(x)<=1||Math.abs(z)<=1))set(w,cx,cz,x,1,z,Blocks.POLISHED_BLACKSTONE_BRICK_WALL.getDefaultState());
        if(r>HALL-1){for(int y=1;y<=4;y++)set(w,cx,cz,x,y,z,(Math.abs(x)<=1||Math.abs(z)<=1)&&y<=3?Blocks.AIR.getDefaultState():Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());}
    }
    /** Over the dome: its crust is laid in blackstone, and the rock above is cut away up to the vault, so the dome stands free. */
    private static void openAbove(ServerWorld w,int cx,int cz,int x,int z,double r){
        int dome=(int)Math.round(5+15*Math.sqrt(Math.max(0,1-(r/(HALL+1))*(r/(HALL+1)))));
        for(int y=dome+1;y<=dome+2;y++)set(w,cx,cz,x,y,z,Blocks.BLACKSTONE.getDefaultState());
        int top=vault(r);for(int y=dome+3;y<=top;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());
        seal(w,cx,cz,x,z,top);
    }
    /** The dome's foot: a solid ring of blackstone to the height of the dome's rim, open cavern above it. */
    private static void wallColumn(ServerWorld w,int cx,int cz,int x,int z,double r){
        boolean gate=Math.abs(x)<=1||Math.abs(z)<=1;
        for(int y=-3;y<=11;y++)set(w,cx,cz,x,y,z,gate&&y>=1&&y<=4?Blocks.AIR.getDefaultState():y==11?Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState():Blocks.BLACKSTONE.getDefaultState());
        if(gate)set(w,cx,cz,x,0,z,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        int top=vault(r);for(int y=12;y<=top;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());
        seal(w,cx,cz,x,z,top);
    }
    /** The cavern round the dome: a floor of soul soil with paths to the four gates, open to the vault; its rim and roof sealed. */
    private static void caveColumn(ServerWorld w,int cx,int cz,int x,int z,double r){
        boolean path=Math.abs(x)<=1||Math.abs(z)<=1;
        for(int y=-3;y<=-1;y++){var b=w.getBlockState(new BlockPos(cx+x,Y+y,cz+z));if(!b.getFluidState().isEmpty()||b.isAir())set(w,cx,cz,x,y,z,Blocks.BLACKSTONE.getDefaultState());}
        set(w,cx,cz,x,0,z,path?Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState():(x*7+z*13&3)==0?Blocks.SOUL_SAND.getDefaultState():Blocks.SOUL_SOIL.getDefaultState());
        int top=vault(r);for(int y=1;y<=top;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());
        // A few soul fires on the cavern floor: without them the towers stand in the dark.
        if(!path&&Math.floorMod(x*31+z*17,53)==0)set(w,cx,cz,x,1,z,Blocks.SOUL_FIRE.getDefaultState());
        if(path&&(Math.abs(x)+Math.abs(z))%8==0&&(Math.abs(x)==1||Math.abs(z)==1))set(w,cx,cz,x,1,z,Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING,false));
        seal(w,cx,cz,x,z,top);
        // The rim: lava, gravel and open cave in the wall become blackstone, so nothing pours or falls in.
        if(r>CAVE-1.5)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int ox=x+d[0],oz=z+d[1];if(Math.hypot(ox,oz)<=CAVE)continue;
            for(int y=-1;y<=top+2;y++){var b=w.getBlockState(new BlockPos(cx+ox,Y+y,cz+oz));if(b.isAir()||!b.getFluidState().isEmpty()||b.getBlock() instanceof net.minecraft.block.FallingBlock)set(w,cx,cz,ox,y,oz,Blocks.BLACKSTONE.getDefaultState());}}
    }
    /**
     * The three blocks over the vault: lava, gravel and air there become blackstone. Air too: a natural cave just over the
     * vault let a lava fall from higher up pour in (cave1: two falls, 189 lava blocks on the cavern floor).
     */
    private static void seal(ServerWorld w,int cx,int cz,int x,int z,int top){
        for(int y=top+1;y<=top+3;y++){var b=w.getBlockState(new BlockPos(cx+x,Y+y,cz+z));if(b.isAir()||!b.getFluidState().isEmpty()||b.getBlock() instanceof net.minecraft.block.FallingBlock)set(w,cx,cz,x,y,z,Blocks.BLACKSTONE.getDefaultState());}
    }
    private static void tunnelColumn(ServerWorld w,int cx,int cz,int x,int z){
        set(w,cx,cz,x,0,z,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());set(w,cx,cz,x,-1,z,Blocks.BLACKSTONE.getDefaultState());
        for(int y=1;y<=4;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());
        set(w,cx,cz,x,5,z,Blocks.BLACKSTONE.getDefaultState());
        boolean side=Math.abs(x)==1&&Math.abs(z)>HALL||Math.abs(z)==1&&Math.abs(x)>HALL;
        if(side)for(int y=1;y<=4;y++){int ox=Math.abs(z)>HALL?Integer.signum(x):0,oz=Math.abs(x)>HALL?Integer.signum(z):0;var p=new BlockPos(cx+x+ox,Y+y,cz+z+oz);if(!w.getBlockState(p).getFluidState().isEmpty()||w.getBlockState(p).isAir())set(w,cx,cz,x+ox,y,z+oz,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());}
        if((Math.abs(x)+Math.abs(z))%6==0&&side)set(w,cx,cz,x,3,z,Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING,false));
    }
    private static void ornaments(ServerWorld w,int cx,int cz){
        // Oito colunas de basalto para cobertura, coroadas com fogo das almas.
        for(int i=0;i<8;i++){double a=i*Math.PI/4+Math.PI/8;int x=(int)Math.round(Math.cos(a)*18),z=(int)Math.round(Math.sin(a)*18);
            for(int dx=0;dx<=1;dx++)for(int dz=0;dz<=1;dz++){for(int y=1;y<=11;y++)set(w,cx,cz,x+dx,y,z+dz,(y==1||y==11?Blocks.POLISHED_BLACKSTONE:Blocks.POLISHED_BASALT).getDefaultState());}
            set(w,cx,cz,x,12,z,Blocks.SOUL_CAMPFIRE.getDefaultState());}
        // O trono ao norte: um estrado em degraus, o assento, obsidiana chorosa atrás e fogo das almas dos lados.
        for(int x=-5;x<=5;x++)for(int z=-23;z<=-17;z++){int h=z<=-21?3:z<=-19?2:1;for(int y=1;y<=h;y++)set(w,cx,cz,x,y,z,(Math.abs(x)==5||z==-17?Blocks.GILDED_BLACKSTONE:Blocks.POLISHED_BLACKSTONE_BRICKS).getDefaultState());}
        for(int x=-5;x<=5;x++)set(w,cx,cz,x,1,-16,Blocks.POLISHED_BLACKSTONE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));
        set(w,cx,cz,0,4,-21,Blocks.POLISHED_BLACKSTONE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));
        set(w,cx,cz,-1,4,-21,Blocks.POLISHED_BLACKSTONE_SLAB.getDefaultState());set(w,cx,cz,1,4,-21,Blocks.POLISHED_BLACKSTONE_SLAB.getDefaultState());
        for(int y=4;y<=9;y++)for(int x=-2;x<=2;x++)if(y<9||Math.abs(x)<=1)set(w,cx,cz,x,y,-22,(Math.abs(x)==2||y==9?Blocks.GILDED_BLACKSTONE:Blocks.CRYING_OBSIDIAN).getDefaultState());
        set(w,cx,cz,0,10,-22,Blocks.SOUL_CAMPFIRE.getDefaultState());
        for(int x:new int[]{-4,4}){set(w,cx,cz,x,4,-20,Blocks.SOUL_CAMPFIRE.getDefaultState());set(w,cx,cz,x,4,-22,Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState());set(w,cx,cz,x,5,-22,Blocks.SOUL_LANTERN.getDefaultState());}
        // O canto de Perséfone: um jardinzinho que não deveria crescer aqui.
        for(int x=-12;x<=-8;x++)for(int z=-17;z<=-13;z++){set(w,cx,cz,x,0,z,Blocks.MOSS_BLOCK.getDefaultState());if((x+z&1)==0&&!(x==-10&&z==-15))set(w,cx,cz,x,1,z,(x==-12||z==-17?Blocks.FLOWERING_AZALEA:Blocks.CRIMSON_ROOTS).getDefaultState());}
        set(w,cx,cz,-10,0,-15,Blocks.SHROOMLIGHT.getDefaultState());
        // Dois baús ao lado do estrado para quem conquistar o trono.
        chest(w,cx,cz,-7,1,-21,Direction.SOUTH);chest(w,cx,cz,7,1,-21,Direction.SOUTH);
        // Lanternas de almas penduradas ao redor da cúpula e estandartes nos portões.
        for(int i=0;i<16;i++){double a=i*Math.PI/8;int x=(int)Math.round(Math.cos(a)*27.5),z=(int)Math.round(Math.sin(a)*27.5);set(w,cx,cz,x,1,z,Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState());set(w,cx,cz,x,2,z,Blocks.SOUL_LANTERN.getDefaultState());}
        for(int[] g:new int[][]{{2,29},{-2,29},{2,-29},{-2,-29},{29,2},{29,-2},{-29,2},{-29,-2}})set(w,cx,cz,g[0],3,g[1],Blocks.BLACK_BANNER.getDefaultState());
        placeSteles(w,cx,cz);
        facade(w,cx,cz);
    }
    /**
     * F16 (nota 3, "um domo baixo engolido pela floresta carmesim, sem fachada nem torre que se leia de longe"): four
     * towers rise over the dome on its diagonals, and each tunnel ends in a cleared forecourt under a gate of two
     * pillars and a lintel. Built with the hall; a hall already standing keeps its look.
     */
    private static void facade(ServerWorld w,int cx,int cz){
        var bricks=Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();var gilded=Blocks.GILDED_BLACKSTONE.getDefaultState();
        for(int i=0;i<4;i++){
            int tx=(i&1)==0?23:-23,tz=(i&2)==0?23:-23,top=30;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=-2;y<=top;y++)
                set(w,cx,cz,tx+x,y,tz+z,y%8==0?gilded:x==0&&z==0&&y>2?Blocks.BLACKSTONE.getDefaultState():bricks);
            // A parapet with merlons on the corners and soul fire in the middle.
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                if(Math.abs(x)<2&&Math.abs(z)<2)continue;
                set(w,cx,cz,tx+x,top,tz+z,bricks);
                if(Math.abs(x)==2&&Math.abs(z)==2||x==0||z==0)set(w,cx,cz,tx+x,top+1,tz+z,Blocks.POLISHED_BLACKSTONE_BRICK_WALL.getDefaultState());
            }
            set(w,cx,cz,tx,top+1,tz,Blocks.SOUL_CAMPFIRE.getDefaultState());
            well(w,cx,cz,tx,tz,top);
        }
        // The four mouths: a forecourt cut open beyond the tunnel and a gate across it.
        for(var d:Direction.Type.HORIZONTAL){
            int ax=d.getOffsetX(),az=d.getOffsetZ();
            for(int n=TUNNEL+1;n<=TUNNEL+8;n++)for(int side=-4;side<=4;side++){
                int x=ax*n+az*side,z=az*n+ax*side;
                set(w,cx,cz,x,0,z,Math.abs(side)<=1?bricks:Blocks.POLISHED_BLACKSTONE.getDefaultState());
                set(w,cx,cz,x,-1,z,Blocks.BLACKSTONE.getDefaultState());
                for(int y=1;y<=8;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());
            }
            for(int side:new int[]{-3,3}){
                int x=ax*TUNNEL+az*side,z=az*TUNNEL+ax*side;
                for(int y=0;y<=7;y++)set(w,cx,cz,x,y,z,y==7?gilded:Blocks.POLISHED_BASALT.getDefaultState());
                set(w,cx,cz,x,8,z,Blocks.SOUL_CAMPFIRE.getDefaultState());
            }
            for(int side=-2;side<=2;side++){int x=ax*TUNNEL+az*side,z=az*TUNNEL+ax*side;set(w,cx,cz,x,6,z,bricks);set(w,cx,cz,x,7,z,side==0?gilded:bricks);}
            for(int side=-1;side<=1;side++){int x=ax*TUNNEL+az*side,z=az*TUNNEL+ax*side;for(int y=1;y<=5;y++)set(w,cx,cz,x,y,z,Blocks.AIR.getDefaultState());}
        }
    }
    /**
     * F16: the towers stand in the rock around the dome. Where the cavern above is near (air within 24 blocks over the
     * parapet), a 7 x 7 well is cut round the tower from y 12 up into it (never into the dome), so the tower is seen rising out of a pit;
     * lava or air on the well's rim becomes blackstone so nothing pours in. No cavern near: the tower stays buried.
     */
    private static void well(ServerWorld w,int cx,int cz,int tx,int tz,int top){
        int open=-1;var p=new BlockPos.Mutable();
        for(int y=top+2;y<=top+24&&Y+y<120;y++){p.set(cx+tx,Y+y,cz+tz);if(w.getBlockState(p).isAir()){open=y;break;}}
        if(open<0)return;
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            // Over the dome and its shell the well only seals (from y 15, above the dome's lowest edge): the hall stays shut.
            boolean dome=Math.hypot(tx+x,tz+z)<=HALL+2,edge=Math.abs(x)==4||Math.abs(z)==4,tower=Math.abs(x)<=2&&Math.abs(z)<=2;
            for(int y=dome?15:12;y<=open;y++){
                if(tower&&y<=top+1)continue;
                boolean rim=edge||dome&&y<=22;
                p.set(cx+tx+x,Y+y,cz+tz+z);var b=w.getBlockState(p);
                if(rim){if(!b.getFluidState().isEmpty()||y<=top&&b.isAir())set(w,cx,cz,tx+x,y,tz+z,Blocks.BLACKSTONE.getDefaultState());}
                else if(!tower||y>top+1)set(w,cx,cz,tx+x,y,tz+z,(y==12?Blocks.SOUL_SOIL:Blocks.AIR).getDefaultState());
            }
        }
    }
    private static void placeSteles(ServerWorld w,int cx,int cz){
        UnderworldSteles.ensureStele(w,new BlockPos(cx-6,Y+1,cz+14),Blocks.CRIMSON_SIGN,8,"stele.aetheria.asphodel");
        UnderworldSteles.ensureStele(w,new BlockPos(cx-7,Y+1,cz-13),Blocks.CRIMSON_SIGN,2,"stele.aetheria.persephone");
    }
    private static void chest(ServerWorld w,int cx,int cz,int x,int y,int z,Direction facing){
        var p=new BlockPos(cx+x,Y+y,cz+z);w.setBlockState(p,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,facing),Block.NOTIFY_ALL);
        if(w.getBlockEntity(p) instanceof ChestBlockEntity c)c.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/asphodel")),w.getRandom().nextLong());
    }

    // ---------------------------------------------------------------- a história na cidadela
    private static void story(MinecraftServer s,ServerWorld w,State st){
        var at=new BlockPos(st.x,Y,st.z);
        if(!w.isChunkLoaded(at))return;
        placeSteles(w,st.x,st.z);
        // O salão mantém fora os errantes do próprio Nether (ghasts, blazes, cubos de magma, hoglins), nunca os lacaios de um boss.
        var hall=new net.minecraft.util.math.Box(st.x-HALL,Y-1,st.z-HALL,st.x+HALL+1,Y+22,st.z+HALL+1);
        for(var m:w.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class,hall,m->(m instanceof net.minecraft.entity.mob.GhastEntity||m instanceof net.minecraft.entity.mob.BlazeEntity||m instanceof net.minecraft.entity.mob.MagmaCubeEntity||m instanceof net.minecraft.entity.mob.HoglinEntity)&&!m.getCommandTags().contains("aetheria_minion")&&!m.hasCustomName()&&!m.isPersistent()))m.discard();
        // Perséfone espera junto ao seu jardim.
        if(st.persefone==null||!(w.getEntity(st.persefone) instanceof com.aetheria.entity.StoryNpcEntity n&&n.isAlive())){
            if(absent.merge("persefone",1,Integer::sum)>=3){
                var type=StoryNpcs.TYPES.get("persefone");var npc=type==null?null:type.create(w);
                if(npc!=null){npc.refreshPositionAndAngles(st.x-9.5,Y+1,st.z-12.5,200,0);if(w.spawnEntity(npc)){st.persefone=npc.getUuid();st.markDirty();absent.remove("persefone");Aetheria.LOGGER.info("[Asphodel] persefone {}",npc.getUuid());}}
            }
        }else absent.remove("persefone");
        wake(s,w,st,"cerberus","sub_02_cerbero",UnderworldContent.CERBERUS,0,18,180);
        wake(s,w,st,"charon","sub_03_caronte",UnderworldContent.CHARON,20,0,90);
        wake(s,w,st,"hades","sub_04_hades",UnderworldContent.HADES,0,-14,0);
    }
    /** Desperta um boss quando alguém perto do salão está na etapa DEFEAT_BOSS do capítulo dele (e ele ainda não está de pé). */
    private static void wake(MinecraftServer s,ServerWorld w,State st,String id,String quest,net.minecraft.entity.EntityType<? extends UnderworldBoss> type,int x,int z,float yaw){
        var center=Vec3d.ofBottomCenter(new BlockPos(st.x,Y+1,st.z));
        boolean needed=false;
        var q=Quests.byId(quest).orElse(null);if(q==null)return;
        for(var p:w.getPlayers()){
            var data=QuestDataAttachment.get(p);if(!data.isActive(quest)||p.getPos().squaredDistanceTo(center)>(HALL+6)*(HALL+6))continue;
            for(int i=0;i<q.objectives().size();i++)if(q.objectives().get(i).type()==QuestObjectiveType.DEFEAT_BOSS&&QuestRules.stepOpen(q,data,i)&&data.progress(quest,i)==0)needed=true;
        }
        if(!needed){absent.remove(id);return;}
        UUID known=switch(id){case "cerberus"->st.cerberus;case "charon"->st.charon;default->st.hades;};
        if(known!=null&&w.getEntity(known) instanceof UnderworldBoss b&&b.isAlive()){absent.remove(id);return;}
        if(absent.merge(id,1,Integer::sum)<3)return;
        if(spawn(w,st,id,type,x,z,yaw))absent.remove(id);
    }
    private static boolean spawn(ServerWorld w,State st,String id,net.minecraft.entity.EntityType<? extends UnderworldBoss> type,int x,int z,float yaw){
        var boss=type.create(w);if(boss==null)return false;
        boss.refreshPositionAndAngles(st.x+x+.5,Y+1,st.z+z+.5,yaw,0);boss.addCommandTag("aetheria_asphodel");
        if(!w.spawnEntity(boss))return false;
        switch(id){case "cerberus"->st.cerberus=boss.getUuid();case "charon"->st.charon=boss.getUuid();default->st.hades=boss.getUuid();}
        st.markDirty();
        w.spawnParticles(net.minecraft.particle.ParticleTypes.SOUL_FIRE_FLAME,boss.getX(),boss.getY()+1,boss.getZ(),60,.8,1.5,.8,.05);
        w.playSound(null,boss.getBlockPos(),net.minecraft.sound.SoundEvents.ENTITY_WITHER_SPAWN,net.minecraft.sound.SoundCategory.HOSTILE,.6F,.8F);
        Aetheria.LOGGER.info("[Asphodel] wake {} {}",id,boss.getUuid());
        return true;
    }
    /** QA e revanche: desperta um boss no seu lugar do salão, independente da história. */
    static boolean summon(MinecraftServer s,String id){return summon(s,id,0);}
    static boolean summon(MinecraftServer s,String id,int level){
        var st=State.get(s);if(!st.built)return false;var w=nether(s);
        boolean ok=switch(id){case "cerberus"->spawn(w,st,id,UnderworldContent.CERBERUS,0,18,180);case "charon"->spawn(w,st,id,UnderworldContent.CHARON,20,0,90);case "hades"->spawn(w,st,id,UnderworldContent.HADES,0,-14,0);default->false;};
        UUID uuid=switch(id){case "cerberus"->st.cerberus;case "charon"->st.charon;default->st.hades;};
        if(ok&&uuid!=null&&w.getEntity(uuid) instanceof UnderworldBoss b)b.setRematch(level);
        return ok;
    }
    /**
     * Revanche: depois que um capítulo termina, uma oferenda na obsidiana chorosa no centro do salão desperta o boss de novo
     * (um osso para Cérbero, um óbolo para Caronte, uma romã para Hades), um de cada vez.
     */
    private static net.minecraft.util.ActionResult offering(PlayerEntity p,World world,net.minecraft.util.Hand hand,net.minecraft.util.hit.BlockHitResult hit){
        if(world.isClient||world.getRegistryKey()!=World.NETHER||hand!=net.minecraft.util.Hand.MAIN_HAND)return net.minecraft.util.ActionResult.PASS;
        var s=world.getServer();var at=center(s);if(at==null)return net.minecraft.util.ActionResult.PASS;
        var pos=hit.getBlockPos();
        if(pos.getY()!=Y||Math.abs(pos.getX()-at.getX())>2||Math.abs(pos.getZ()-at.getZ())>2||!world.getBlockState(pos).isOf(Blocks.CRYING_OBSIDIAN))return net.minecraft.util.ActionResult.PASS;
        var stack=p.getStackInHand(hand);
        var sp=(net.minecraft.server.network.ServerPlayerEntity)p;
        var st=State.get(s);
        if(stack.isEmpty()){
            var ch=UnderworldSteles.preview(st.cerberusDefeats);
            var ca=UnderworldSteles.preview(st.charonDefeats);
            var ha=UnderworldSteles.preview(st.hadesDefeats);
            sp.sendMessage(Text.translatable("message.aetheria.rematch.preview_asphodel",
                ch.tier(),ch.hpBonusPct(),ca.tier(),ca.hpBonusPct(),ha.tier(),ha.hpBonusPct(),ha.bonusRolls()).formatted(Formatting.AQUA),false);
            return net.minecraft.util.ActionResult.SUCCESS;
        }
        String id=stack.isOf(net.minecraft.item.Items.BONE)?"cerberus":stack.isOf(UnderworldContent.OBOL)?"charon":stack.isOf(UnderworldContent.POMEGRANATE)?"hades":null;
        if(id==null)return net.minecraft.util.ActionResult.PASS;
        String chapter=QUESTS.get(id.equals("cerberus")?1:id.equals("charon")?2:3);
        if(!QuestDataAttachment.get(sp).isClaimed(chapter)){sp.sendMessage(Text.translatable("block.aetheria.asphodel_altar.not_yet").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
        var w=(ServerWorld)world;
        for(UUID known:new UUID[]{st.cerberus,st.charon,st.hades})if(known!=null&&w.getEntity(known) instanceof UnderworldBoss b&&b.isAlive()){sp.sendMessage(Text.translatable("block.aetheria.asphodel_altar.busy").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
        int level=switch(id){case "cerberus"->st.cerberusDefeats;case "charon"->st.charonDefeats;default->st.hadesDefeats;};
        var info=UnderworldSteles.preview(level);
        if(summon(s,id,info.tier())){if(!p.isCreative())stack.decrement(1);
            sp.sendMessage(Text.translatable("message.aetheria.rematch.summoned",info.tier(),info.hpBonusPct(),info.dmgBonusPct(),info.bonusRolls()).formatted(Formatting.DARK_AQUA),false);}
        return net.minecraft.util.ActionResult.SUCCESS;
    }
    static void guardianDefeated(ServerWorld w,UnderworldBoss boss){
        // Only the hall's own guardians count: a Charon met wandering a soul sand valley raised the hall's rematch tier.
        if(!inHall(boss))return;
        var st=State.get(w.getServer());if(boss.bossId().equals("cerberus"))st.cerberusDefeats++;else st.charonDefeats++;st.markDirty();
        for(var p:w.getPlayers(p->p.squaredDistanceTo(boss)<48*48))p.sendMessage(Text.translatable("boss.aetheria."+boss.bossId()+".defeat_note").formatted(Formatting.GOLD),false);
    }
    static void hadesDefeated(ServerWorld w,HadesEntity boss){
        var s=w.getServer();var st=State.get(s);st.hadesDefeats++;st.markDirty();
        for(var p:w.getPlayers(p->p.squaredDistanceTo(boss)<48*48)){
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,60,30));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("boss.aetheria.hades.victory_title").formatted(Formatting.AQUA)));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("boss.aetheria.hades.victory_subtitle")));
        }
    }
    /** Tag de arena para o crédito das quests: bosses mortos dentro do salão. */
    public static boolean inHall(LivingEntity e){
        var s=e.getServer();if(s==null||e.getWorld().getRegistryKey()!=World.NETHER)return false;var at=center(s);
        return at!=null&&e.getCommandTags().contains("aetheria_asphodel")&&Math.hypot(e.getX()-at.getX(),e.getZ()-at.getZ())<=HALL+4;
    }
    private AsphodelCitadel(){}
}
