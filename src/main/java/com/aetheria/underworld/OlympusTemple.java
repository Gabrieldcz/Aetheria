package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.quests.*;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/**
 * O Templo do Trovão: um templo de pedra branca sem teto sobre uma plataforma em degraus, num ponto fixo em relação ao
 * spawn da história (+1800, +200), erguido acima do ponto mais alto do terreno que cobre. Construído algumas colunas por tick assim que seus chunks
 * carregam. Colunas circundam o piso (cobertura contra os raios), e um altar com para-raios fica ao norte. Este templo é
 * o portão: seu altar leva quem está no capítulo ao Monte Olimpo no céu ({@link OlympusSky}), onde o mesmo
 * templo coroa o cume e Zeus desce quando o capítulo de Nilo chega até ele; depois disso, uma pena no altar do cume
 * o chama de novo.
 */
public final class OlympusTemple {
    public static final int OFFSET_X=1800,OFFSET_Z=200,HX=24,HZ=18,CLEAR=26;
    public static final String QUEST="sky_01_trovao";
    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        public boolean built;public Integer x,y,z;public UUID zeus;public int defeats;
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_olympus");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){
            var s=new State();s.built=n.getBoolean("built");if(n.contains("x")){s.x=n.getInt("x");s.y=n.getInt("y");s.z=n.getInt("z");}
            if(n.containsUuid("zeus"))s.zeus=n.getUuid("zeus");s.defeats=n.getInt("defeats");return s;
        }
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
            n.putBoolean("built",built);if(x!=null){n.putInt("x",x);n.putInt("y",y);n.putInt("z",z);}if(zeus!=null)n.putUuid("zeus",zeus);n.putInt("defeats",defeats);return n;
        }
    }
    private static int column=-1,absent;private static boolean failed;
    public static BlockPos center(MinecraftServer s){var st=State.get(s);return st.built&&st.x!=null?new BlockPos(st.x,st.y,st.z):null;}
    public static boolean zeusDefeated(MinecraftServer s){return State.get(s).defeats>0;}

    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(OlympusTemple::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{column=-1;failed=false;absent=0;});
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(OlympusTemple::offering);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(c->c.hasPermissionLevel(2)).then(literal("olympus")
            .then(literal("gate").executes(c->{var s=c.getSource().getServer();var at=center(s);if(at==null){c.getSource().sendError(Text.translatable("command.aetheria.underworld.temple_missing"));return 0;}
                c.getSource().getPlayerOrThrow().teleport(s.getOverworld(),at.getX()+.5,at.getY()+1,at.getZ()+HZ-3.5,Set.of(),180,0);return 1;}))
            .then(literal("tp").executes(c->{var s=c.getSource().getServer();OlympusSky.request(s);if(!OlympusSky.ready(s)){c.getSource().sendError(Text.translatable("command.aetheria.underworld.olympus_rising",String.valueOf(OlympusSky.progress(s))));return 0;}
                return OlympusSky.ascend(c.getSource().getPlayerOrThrow())?1:0;}))
            .then(literal("build").executes(c->{OlympusSky.request(c.getSource().getServer());c.getSource().sendFeedback(()->Text.literal(OlympusSky.status(c.getSource().getServer())),false);return 1;}))
            .then(literal("status").executes(c->{var st=State.get(c.getSource().getServer());c.getSource().sendFeedback(()->Text.literal("Portão: built="+st.built+" at="+st.x+","+st.y+","+st.z+" defeats="+st.defeats+" | "+OlympusSky.status(c.getSource().getServer())),false);return 1;}))
            .then(literal("summon").executes(c->summon(c.getSource().getServer())?1:0)))));
    }
    private static void tick(MinecraftServer s){
        if(failed)return;var w=s.getOverworld();var st=State.get(s);
        try{
            if(!st.built){if(column<0){if(s.getTicks()%100!=50||w.getPlayers().isEmpty())return;column=0;}build(s,w,st);return;}
            if(s.getTicks()%20==5)wake(s,w,st);
        }catch(Exception e){failed=true;Aetheria.LOGGER.error("[Olympus] failed",e);}
    }
    private static void set(ServerWorld w,BlockPos c,int x,int y,int z,BlockState b){w.setBlockState(c.add(x,y,z),b,Block.NOTIFY_LISTENERS|Block.SKIP_DROPS);}
    private static void build(MinecraftServer s,ServerWorld w,State st){
        if(st.x==null){
            var cities=com.aetheria.city.CityWorldState.get(w);
            int sx=cities.storySpawnX!=null?cities.storySpawnX:w.getSpawnPos().getX(),sz=cities.storySpawnZ!=null?cities.storySpawnZ:w.getSpawnPos().getZ();
            int x=sx+OFFSET_X,z=sz+OFFSET_Z;
            if(!com.aetheria.util.ChunkPrefetch.area(w,x,z,CLEAR))return;
            // Erguido acima do ponto mais alto do terreno sob sua área, nunca abaixo do nível do mar.
            int y=w.getSeaLevel()+2;
            for(int dx=-HX;dx<=HX;dx+=6)for(int dz=-HZ;dz<=HZ;dz+=6)y=Math.max(y,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x+dx,z+dz));
            st.x=x;st.y=Math.min(w.getTopY()-40,y+1);st.z=z;st.markDirty();
            Aetheria.LOGGER.info("[Olympus] site {} {} {}",st.x,st.y,st.z);
        }
        var c=new BlockPos(st.x,st.y,st.z);
        if(!com.aetheria.util.ChunkPrefetch.area(w,st.x,st.z,CLEAR+2))return;
        int sx=2*CLEAR+1;
        for(int work=0;work<14&&column<sx*sx;column++){
            int x=column%sx-CLEAR,z=column/sx-CLEAR;
            if(Math.abs(x)>HX+3||Math.abs(z)>HZ+3)continue;
            column(w,c,x,z);work++;
        }
        if(column<sx*sx)return;
        ornaments(w,c);
        st.built=true;st.markDirty();w.getPersistentStateManager().save();column=-1;
        Aetheria.LOGGER.info("[Olympus] complete {} {} {}",st.x,st.y,st.z);
        for(var p:s.getPlayerManager().getPlayerList())QuestService.syncToClient(p);
    }
    /** Uma coluna: limpa o céu acima, a plataforma em degraus e a fundação até o chão. */
    static void column(ServerWorld w,BlockPos c,int x,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        int step=Math.max(ax-HX,az-HZ);
        for(int y=1;y<=30;y++)set(w,c,x,y,z,Blocks.AIR.getDefaultState());
        int top=step<=0?0:-step;
        // Fundação de tijolos de pedra até o chão (no máximo 24 abaixo), para que nada fique flutuando.
        for(int y=top-1;y>=top-24;y--){var p=c.add(x,y,z);var b=w.getBlockState(p);if(!b.isAir()&&b.getFluidState().isEmpty()&&!b.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)&&!b.isIn(net.minecraft.registry.tag.BlockTags.LOGS))break;set(w,c,x,y,z,Blocks.STONE_BRICKS.getDefaultState());}
        BlockState floor;
        if(step>0)floor=Blocks.SMOOTH_QUARTZ.getDefaultState();
        else{
            double r=Math.hypot(x/1.3,z);int ring=(int)r;
            floor=ring==4||ring==10?Blocks.GOLD_BLOCK.getDefaultState():ring<=1?Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState():(ax+az)%4==0&&ring<9?Blocks.CALCITE.getDefaultState():(x+z&1)==0?Blocks.QUARTZ_BRICKS.getDefaultState():Blocks.SMOOTH_QUARTZ.getDefaultState();
            if(ax==HX||az==HZ)floor=Blocks.QUARTZ_BRICKS.getDefaultState();
        }
        set(w,c,x,top,z,floor);
        for(int y=top+1;y<=0;y++)set(w,c,x,y,z,Blocks.AIR.getDefaultState());
    }
    static void ornaments(ServerWorld w,BlockPos c){
        // A ring of columns (cover from the thrown bolt, the gust and the chain), capitals and a broken architrave on top; the sky stays open.
        for(int x=-HX+2;x<=HX-2;x+=4)for(int z:new int[]{-HZ+2,HZ-2})pillar(w,c,x,z,(x/4)%3==0);
        for(int z=-HZ+6;z<=HZ-6;z+=4)for(int x:new int[]{-HX+2,HX-2})pillar(w,c,x,z,(z/4)%3==0);
        // O altar ao norte: degraus, um bloco de ouro e o para-raios.
        for(int x=-3;x<=3;x++)for(int z=-HZ+3;z<=-HZ+6;z++){int h=z<=-HZ+4?2:1;for(int y=1;y<=h;y++)set(w,c,x,y,z,(Math.abs(x)==3?Blocks.CHISELED_QUARTZ_BLOCK:Blocks.QUARTZ_BRICKS).getDefaultState());}
        set(w,c,0,3,-HZ+4,Blocks.GOLD_BLOCK.getDefaultState());set(w,c,0,4,-HZ+4,Blocks.LIGHTNING_ROD.getDefaultState());
        for(int x:new int[]{-2,2}){set(w,c,x,3,-HZ+4,Blocks.QUARTZ_PILLAR.getDefaultState());set(w,c,x,4,-HZ+4,Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING,false));}
        // Braseiros nos cantos e nos degraus.
        for(int[] b:new int[][]{{-HX+1,-HZ+1},{HX-1,-HZ+1},{-HX+1,HZ-1},{HX-1,HZ-1}}){set(w,c,b[0],1,b[1],Blocks.QUARTZ_PILLAR.getDefaultState());set(w,c,b[0],2,b[1],Blocks.CAMPFIRE.getDefaultState());}
        UnderworldSteles.ensureStele(w,c.add(4,1,HZ-4),Blocks.BIRCH_SIGN,0,"stele.aetheria.olympus");
        architrave(w,c);
        facade(w,c);
    }
    /** F16: the beam over the long sides runs whole between the standing columns (the arena below stays as it was). */
    private static void architrave(ServerWorld w,BlockPos c){
        for(int z:new int[]{-HZ+2,HZ-2})for(int px=-HX+2;px+4<=HX-2;px+=4){
            if((px/4)%3==0||((px+4)/4)%3==0)continue;   // only between two standing columns
            for(int x=px+1;x<px+4;x++)if(w.getBlockState(c.add(x,9,z)).isAir())set(w,c,x,9,z,Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState());
        }
    }
    /** F16: behind the altar, outside the ring, a facade with two tall columns and a stepped pediment of quartz. */
    private static void facade(ServerWorld w,BlockPos c){
        int z=-HZ-1;
        for(int x:new int[]{-5,5}){set(w,c,x,0,z,Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState());for(int y=1;y<=11;y++)set(w,c,x,y,z,Blocks.QUARTZ_PILLAR.getDefaultState());set(w,c,x,12,z,Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState());}
        for(int x=-6;x<=6;x++)set(w,c,x,13,z,Blocks.QUARTZ_BRICKS.getDefaultState());
        for(int row=0;row<4;row++)for(int x=-6+row*2;x<=6-row*2;x++){
            boolean edge=Math.abs(x)>=6-row*2-1;
            set(w,c,x,14+row,z,edge?Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState():row==1&&x==0?Blocks.GOLD_BLOCK.getDefaultState():Blocks.SMOOTH_QUARTZ.getDefaultState());
        }
    }
    private static void pillar(ServerWorld w,BlockPos c,int x,int z,boolean broken){
        int h=broken?6:9;
        set(w,c,x,1,z,Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState());
        for(int y=2;y<h;y++)set(w,c,x,y,z,Blocks.QUARTZ_PILLAR.getDefaultState());
        set(w,c,x,h,z,broken?Blocks.QUARTZ_SLAB.getDefaultState():Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState());
        if(!broken)for(Direction d:Direction.Type.HORIZONTAL)if(w.getBlockState(c.add(x,h,z).offset(d)).isAir()&&(d.getAxis()==Direction.Axis.X?Math.abs(z)==HZ-2:Math.abs(x)==HX-2))set(w,c,x+d.getOffsetX(),h,z+d.getOffsetZ(),Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState());
    }

    // ---------------------------------------------------------------- a história no templo
    private static void wake(MinecraftServer s,ServerWorld gate,State st){
        var q=Quests.byId(QUEST).orElse(null);if(q==null)return;
        // No portão, o altar chama para cima quem está no capítulo; o próprio Zeus espera no cume.
        if(s.getTicks()%100==5)for(var p:gate.getPlayers(p->p.squaredDistanceTo(st.x+.5,st.y+1,st.z+.5)<30*30)){
            var data=QuestDataAttachment.get(p);if(!data.isActive(QUEST))continue;
            for(int i=0;i<q.objectives().size();i++)if(q.objectives().get(i).type()==QuestObjectiveType.DEFEAT_BOSS&&QuestRules.stepOpen(q,data,i)&&data.progress(QUEST,i)==0){
                p.sendMessage(Text.translatable("olympus.aetheria.gate_hint").formatted(Formatting.GOLD),true);
                var bolt=net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(gate);if(bolt!=null){bolt.refreshPositionAfterTeleport(st.x+.5,st.y+4,st.z-HZ+4.5);bolt.setCosmetic(true);gate.spawnEntity(bolt);}
                break;
            }
        }
        var w=OlympusSky.world(s);if(w==null||!OlympusSky.ready(s))return;
        var at=OlympusSky.SUMMIT;if(!w.isChunkLoaded(at))return;
        UnderworldSteles.ensureStele(w,at.add(4,1,HZ-4),Blocks.BIRCH_SIGN,0,"stele.aetheria.olympus");
        if(st.built&&st.x!=null&&gate.isChunkLoaded(new BlockPos(st.x,st.y,st.z)))UnderworldSteles.ensureStele(gate,new BlockPos(st.x+4,st.y+1,st.z+HZ-4),Blocks.BIRCH_SIGN,0,"stele.aetheria.olympus");
        boolean needed=false;var centre=Vec3d.ofBottomCenter(at.up());
        for(var p:w.getPlayers()){
            var data=QuestDataAttachment.get(p);if(!data.isActive(QUEST)||p.getPos().squaredDistanceTo(centre)>34*34)continue;
            for(int i=0;i<q.objectives().size();i++)if(q.objectives().get(i).type()==QuestObjectiveType.DEFEAT_BOSS&&QuestRules.stepOpen(q,data,i)&&data.progress(QUEST,i)==0)needed=true;
        }
        if(!needed){absent=0;return;}
        if(st.zeus!=null&&w.getEntity(st.zeus) instanceof ZeusEntity z&&z.isAlive()){absent=0;return;}
        if(++absent<3)return;
        if(spawn(w,at,st))absent=0;
    }
    private static boolean spawn(ServerWorld w,BlockPos at,State st){
        var zeus=UnderworldContent.ZEUS.create(w);if(zeus==null)return false;
        zeus.refreshPositionAndAngles(at.getX()+.5,at.getY()+1,at.getZ()-4.5,0,0);zeus.addCommandTag("aetheria_olympus");
        if(!w.spawnEntity(zeus))return false;
        st.zeus=zeus.getUuid();st.markDirty();
        var bolt=net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(w);if(bolt!=null){bolt.refreshPositionAfterTeleport(zeus.getX(),zeus.getY(),zeus.getZ());bolt.setCosmetic(true);w.spawnEntity(bolt);}
        Aetheria.LOGGER.info("[Olympus] wake zeus {}",zeus.getUuid());
        return true;
    }
    static boolean summon(MinecraftServer s){var st=State.get(s);var w=OlympusSky.world(s);return w!=null&&OlympusSky.ready(s)&&spawn(w,OlympusSky.SUMMIT,st);}
    /** Revanche: uma pena sobre o ouro do altar chama Zeus de novo depois que o capítulo dele termina. */
    private static net.minecraft.util.ActionResult offering(PlayerEntity p,World world,net.minecraft.util.Hand hand,net.minecraft.util.hit.BlockHitResult hit){
        if(world.isClient||hand!=net.minecraft.util.Hand.MAIN_HAND)return net.minecraft.util.ActionResult.PASS;
        var s=world.getServer();var sp=(net.minecraft.server.network.ServerPlayerEntity)p;
        // O portão: o ouro do altar do overworld leva quem está no capítulo (e quem já o terminou) até o cume.
        if(world.getRegistryKey()==World.OVERWORLD){
            var at=center(s);if(at==null||!hit.getBlockPos().equals(at.add(0,3,-HZ+4)))return net.minecraft.util.ActionResult.PASS;
            var d=QuestDataAttachment.get(sp);
            if(!d.isActive(QUEST)&&!d.isClaimed(QUEST)&&!p.isCreative()){sp.sendMessage(Text.translatable("olympus.aetheria.closed").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
            OlympusSky.ascend(sp);return net.minecraft.util.ActionResult.SUCCESS;
        }
        if(world.getRegistryKey()!=OlympusSky.KEY||!hit.getBlockPos().equals(OlympusSky.SUMMIT.add(0,3,-HZ+4)))return net.minecraft.util.ActionResult.PASS;
        // O cume: agachar de mãos vazias mostra a prévia do nível da revanche contra Zeus; uma pena chama Zeus de novo; mão vazia desce.
        var stack=p.getStackInHand(hand);
        if(stack.isEmpty()&&p.isSneaking()){
            var info=UnderworldSteles.preview(State.get(s).defeats);
            sp.sendMessage(Text.translatable("message.aetheria.rematch.preview_olympus",info.tier(),info.hpBonusPct(),info.dmgBonusPct(),info.bonusRolls()).formatted(Formatting.GOLD),false);
            return net.minecraft.util.ActionResult.SUCCESS;
        }
        if(!stack.isOf(net.minecraft.item.Items.FEATHER)){OlympusSky.descend(sp);return net.minecraft.util.ActionResult.SUCCESS;}
        if(!QuestDataAttachment.get(sp).isClaimed(QUEST)){sp.sendMessage(Text.translatable("block.aetheria.asphodel_altar.not_yet").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
        var st=State.get(s);
        if(st.zeus!=null&&((ServerWorld)world).getEntity(st.zeus) instanceof ZeusEntity z&&z.isAlive()){sp.sendMessage(Text.translatable("block.aetheria.asphodel_altar.busy").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
        var info=UnderworldSteles.preview(st.defeats);
        if(spawn((ServerWorld)world,OlympusSky.SUMMIT,st)){
            if(((ServerWorld)world).getEntity(st.zeus) instanceof ZeusEntity z)z.setRematch(info.tier());
            if(!p.isCreative())stack.decrement(1);
            sp.sendMessage(Text.translatable("message.aetheria.rematch.summoned",info.tier(),info.hpBonusPct(),info.dmgBonusPct(),info.bonusRolls()).formatted(Formatting.GOLD),false);}
        return net.minecraft.util.ActionResult.SUCCESS;
    }
    static void zeusDefeated(ServerWorld w,ZeusEntity zeus){
        var st=State.get(w.getServer());st.defeats++;st.markDirty();
        for(var p:w.getPlayers(p->p.squaredDistanceTo(zeus)<48*48)){
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,60,30));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("boss.aetheria.zeus.victory_title").formatted(Formatting.YELLOW)));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("boss.aetheria.zeus.victory_subtitle")));
        }
    }
    private OlympusTemple(){}
}
