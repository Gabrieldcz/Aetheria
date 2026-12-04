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
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/**
 * The Tártaro: Cronos's prison, a round vault south of the Asphodel citadel, reached by a corridor that carries on from
 * the citadel's south tunnel. The floor is a clock: twelve hour stones ring it (cover from the comets), gold marks the
 * dial, chains hang from the dome, and a great hourglass stands to the south. Built a few columns a tick once the
 * citadel stands and its chunks are in (never generated on the server thread), only after someone has opened the last
 * chapter or a QA command asks. Cronos wakes when Perséfone's last chapter reaches him; afterwards a clock offered on
 * the gold at the centre calls him again.
 */
public final class TartarusPit {
    /** Centre relative to the citadel's centre; the corridor runs north from the vault to the citadel's south tunnel. */
    public static final int OFFSET_Z=112,R=24,CORRIDOR_END=-(OFFSET_Z-AsphodelCitadel.TUNNEL);
    public static final String QUEST="sub_05_cronos";

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        public boolean built;public UUID cronos;public int defeats;
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_tartarus");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){var s=new State();s.built=n.getBoolean("built");if(n.containsUuid("cronos"))s.cronos=n.getUuid("cronos");s.defeats=n.getInt("defeats");return s;}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){n.putBoolean("built",built);if(cronos!=null)n.putUuid("cronos",cronos);n.putInt("defeats",defeats);return n;}
    }
    private static int column=-1,absent;private static boolean failed,requested;

    /** Centre of the vault's floor (block Y is the floor), or null until it is built. */
    public static BlockPos center(MinecraftServer s){var hall=AsphodelCitadel.center(s);return hall!=null&&State.get(s).built?hall.add(0,0,OFFSET_Z):null;}
    public static boolean cronosDefeated(MinecraftServer s){return State.get(s).defeats>0;}
    private static BlockPos site(MinecraftServer s){var hall=AsphodelCitadel.center(s);return hall==null?null:hall.add(0,0,OFFSET_Z);}

    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(TartarusPit::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{column=-1;absent=0;failed=false;requested=false;});
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(TartarusPit::offering);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(c->c.hasPermissionLevel(2)).then(literal("tartarus")
            .then(literal("tp").executes(c->{var s=c.getSource().getServer();var at=center(s);if(at==null){c.getSource().sendError(Text.translatable("command.aetheria.underworld.tartarus_missing"));return 0;}
                c.getSource().getPlayerOrThrow().teleport(s.getWorld(World.NETHER),at.getX()+.5,at.getY()+1,at.getZ()-R+3.5,Set.of(),0,0);return 1;}))
            .then(literal("build").executes(c->{var st=State.get(c.getSource().getServer());st.built=false;st.markDirty();requested=true;column=0;failed=false;return 1;}))
            .then(literal("status").executes(c->{var s=c.getSource().getServer();var st=State.get(s);c.getSource().sendFeedback(()->Text.literal("Tártaro: built="+st.built+" at="+site(s)+" column="+column+" defeats="+st.defeats),false);return 1;}))
            .then(literal("summon").executes(c->summon(c.getSource().getServer(),0)?1:0)))));
    }

    private static void tick(MinecraftServer s){
        if(failed)return;
        try{
            if(s.getTicks()%20!=7&&column<0)return;
            var w=s.getWorld(World.NETHER);var hall=AsphodelCitadel.center(s);if(w==null||hall==null)return;
            var st=State.get(s);
            if(!st.built){
                // Raised only once somebody is headed there (the last chapter open, or a QA build): a vault nobody needs costs nothing.
                if(column<0){if(!requested&&!wanted(s))return;column=0;}
                build(s,w,st,hall.add(0,0,OFFSET_Z));return;
            }
            wake(w,st,hall.add(0,0,OFFSET_Z));
        }catch(Exception e){failed=true;Aetheria.LOGGER.error("[Tartarus] failed",e);}
    }
    /** Someone has the last chapter active (or already claimed it, for a world made before the vault existed). */
    private static boolean wanted(MinecraftServer s){
        for(var p:s.getPlayerManager().getPlayerList()){var d=QuestDataAttachment.get(p);if(d.isActive(QUEST)||d.isClaimed(QUEST))return true;}
        return false;
    }

    // ---------------------------------------------------------------- building
    private static void set(ServerWorld w,BlockPos c,int x,int y,int z,BlockState b){w.setBlockState(c.add(x,y,z),b,Block.NOTIFY_LISTENERS|Block.SKIP_DROPS);}
    private static final int SIDE=2*(R+3)+1,VAULT=SIDE*SIDE,CORRIDOR=(-CORRIDOR_END-R+2)*3;
    private static void build(MinecraftServer s,ServerWorld w,State st,BlockPos c){
        // The vault and the corridor north to the citadel's tunnel: their chunks first, then a budget of columns a tick.
        if(!com.aetheria.util.ChunkPrefetch.area(w,c.getX(),c.getZ(),R+4)||!com.aetheria.util.ChunkPrefetch.area(w,c.getX(),c.getZ()+(CORRIDOR_END-R)/2,(-CORRIDOR_END-R)/2+3))return;
        for(int work=0;work<20&&column<VAULT+CORRIDOR;column++){
            if(column<VAULT){
                int x=column%SIDE-(R+3),z=column/SIDE-(R+3);double r=Math.hypot(x,z);
                if(r<=R){vaultColumn(w,c,x,z,r);work++;}else if(r<=R+3){shellColumn(w,c,x,z);work++;}
            }else{int k=column-VAULT;int x=k%3-1,z=-(R-1)-k/3;corridorColumn(w,c,x,z);work++;}
        }
        if(column<VAULT+CORRIDOR)return;
        ornaments(w,c);
        st.built=true;st.markDirty();s.getOverworld().getPersistentStateManager().save();column=-1;requested=false;
        Aetheria.LOGGER.info("[Tartarus] complete {}",c);
        for(var p:s.getPlayerManager().getPlayerList())QuestService.syncToClient(p);
    }
    private static void vaultColumn(ServerWorld w,BlockPos c,int x,int z,double r){
        int dome=(int)Math.round(6+12*Math.sqrt(Math.max(0,1-(r/(R+1))*(r/(R+1)))));
        for(int y=1;y<=dome;y++)set(w,c,x,y,z,Blocks.AIR.getDefaultState());
        for(int y=dome+1;y<=dome+2;y++){var b=w.getBlockState(c.add(x,y,z));if(b.isAir()||!b.getFluidState().isEmpty())set(w,c,x,y,z,Blocks.DEEPSLATE_TILES.getDefaultState());}
        for(int y=-5;y<0;y++)set(w,c,x,y,z,Blocks.DEEPSLATE.getDefaultState());
        int ring=(int)r;
        // The dial: gold on its rim and at the centre, the hour lines in chiseled stone, deepslate tiles between.
        BlockState floor=ring==21?Blocks.GOLD_BLOCK.getDefaultState():ring==10?Blocks.GILDED_BLACKSTONE.getDefaultState()
            :ring<=1?Blocks.GOLD_BLOCK.getDefaultState():ring<=3?Blocks.CHISELED_DEEPSLATE.getDefaultState()
            :hourLine(x,z)&&ring>3?Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState():(x+z&1)==0?Blocks.DEEPSLATE_TILES.getDefaultState():Blocks.POLISHED_DEEPSLATE.getDefaultState();
        set(w,c,x,0,z,floor);
        if(r>R-1)for(int y=1;y<=5;y++)set(w,c,x,y,z,(Math.abs(x)<=1&&z<0&&y<=3)?Blocks.AIR.getDefaultState():Blocks.DEEPSLATE_BRICKS.getDefaultState());
    }
    /** On one of the twelve hour lines of the dial (within half a block). */
    private static boolean hourLine(int x,int z){
        double a=Math.atan2(z,x),step=Math.PI/6,off=Math.abs(a-Math.round(a/step)*step);
        return off*Math.hypot(x,z)<.55;
    }
    private static void shellColumn(ServerWorld w,BlockPos c,int x,int z){
        for(int y=-3;y<=20;y++){var b=w.getBlockState(c.add(x,y,z));if(!b.getFluidState().isEmpty()||y<=6&&b.isAir())set(w,c,x,y,z,Blocks.BLACKSTONE.getDefaultState());}
    }
    private static void corridorColumn(ServerWorld w,BlockPos c,int x,int z){
        set(w,c,x,0,z,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());set(w,c,x,-1,z,Blocks.BLACKSTONE.getDefaultState());
        for(int y=1;y<=4;y++)set(w,c,x,y,z,Blocks.AIR.getDefaultState());
        set(w,c,x,5,z,Blocks.BLACKSTONE.getDefaultState());
        if(Math.abs(x)==1){int ox=Integer.signum(x);
            for(int y=1;y<=4;y++){var b=w.getBlockState(c.add(x+ox,y,z));if(!b.getFluidState().isEmpty()||b.isAir())set(w,c,x+ox,y,z,Blocks.DEEPSLATE_BRICKS.getDefaultState());}
            if(z%7==0)set(w,c,x,3,z,Blocks.SOUL_LANTERN.getDefaultState());}
        // Lava above or below the corridor stays out.
        for(int y:new int[]{-2,6}){var b=w.getBlockState(c.add(x,y,z));if(!b.getFluidState().isEmpty())set(w,c,x,y,z,Blocks.BLACKSTONE.getDefaultState());}
    }
    private static void ornaments(ServerWorld w,BlockPos c){
        // Twelve hour stones at radius 17 (cover from the falling comets), each crowned with soul fire.
        for(int h=0;h<12;h++){double a=h*Math.PI/6;int x=(int)Math.round(Math.cos(a)*17),z=(int)Math.round(Math.sin(a)*17);
            int top=h%3==0?6:4;for(int y=1;y<=top;y++)set(w,c,x,y,z,(y==top?Blocks.CHISELED_DEEPSLATE:Blocks.POLISHED_DEEPSLATE).getDefaultState());
            set(w,c,x,top+1,z,Blocks.SOUL_CAMPFIRE.getDefaultState());}
        // Chains of the Titan hanging from the dome.
        for(int i=0;i<8;i++){double a=i*Math.PI/4+Math.PI/8;int x=(int)Math.round(Math.cos(a)*11),z=(int)Math.round(Math.sin(a)*11);
            for(int y=8;y<=15;y++){var p=c.add(x,y,z);if(!w.getBlockState(p).isAir())break;set(w,c,x,y,z,Blocks.CHAIN.getDefaultState());}}
        // The great hourglass to the south: gold caps, glass sides, sand above, a thin waist.
        int hz=R-5;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){set(w,c,dx,1,hz+dz,Blocks.GOLD_BLOCK.getDefaultState());set(w,c,dx,9,hz+dz,Blocks.GOLD_BLOCK.getDefaultState());}
        for(int y=2;y<=8;y++){int half=y==5?0:y==4||y==6?1:2;
            for(int dx=-half;dx<=half;dx++)for(int dz=-half;dz<=half;dz++){boolean rim=Math.abs(dx)==half||Math.abs(dz)==half;
                set(w,c,dx,y,hz+dz,rim&&half>0?Blocks.TINTED_GLASS.getDefaultState():y>5||half==0?Blocks.SMOOTH_SANDSTONE.getDefaultState():y<=3?Blocks.SMOOTH_SANDSTONE.getDefaultState():Blocks.AIR.getDefaultState());}}
        // Shroomlights under the dial's hours give the vault its dim gold light.
        for(int h=0;h<12;h++){double a=h*Math.PI/6;int x=(int)Math.round(Math.cos(a)*21.5),z=(int)Math.round(Math.sin(a)*21.5);set(w,c,x,-1,z,Blocks.SHROOMLIGHT.getDefaultState());set(w,c,x,0,z,Blocks.SHROOMLIGHT.getDefaultState());}
        set(w,c,0,-1,0,Blocks.SHROOMLIGHT.getDefaultState());
        // A chest for whoever outlasts time.
        var chest=c.add(3,1,hz);w.setBlockState(chest,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,Direction.NORTH),Block.NOTIFY_ALL);
        if(w.getBlockEntity(chest) instanceof net.minecraft.block.entity.ChestBlockEntity box)box.setLootTable(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.LOOT_TABLE,net.minecraft.util.Identifier.of("aetheria","chests/asphodel")),w.getRandom().nextLong());
        UnderworldSteles.ensureStele(w,c.add(3,1,-20),Blocks.DARK_OAK_SIGN,0,"stele.aetheria.tartarus");
    }

    // ---------------------------------------------------------------- the story in the vault
    private static void wake(ServerWorld w,State st,BlockPos c){
        if(!w.isChunkLoaded(c))return;
        UnderworldSteles.ensureStele(w,c.add(3,1,-20),Blocks.DARK_OAK_SIGN,0,"stele.aetheria.tartarus");
        var q=Quests.byId(QUEST).orElse(null);if(q==null)return;
        boolean needed=false;var centre=Vec3d.ofBottomCenter(c.up());
        for(var p:w.getPlayers()){
            var data=QuestDataAttachment.get(p);if(!data.isActive(QUEST)||p.getPos().squaredDistanceTo(centre)>(R+4)*(R+4))continue;
            for(int i=0;i<q.objectives().size();i++)if(q.objectives().get(i).type()==QuestObjectiveType.DEFEAT_BOSS&&QuestRules.stepOpen(q,data,i)&&data.progress(QUEST,i)==0)needed=true;
        }
        if(!needed){absent=0;return;}
        if(alive(w,st)){absent=0;return;}
        if(++absent<3)return;
        if(spawn(w,st,c,0))absent=0;
    }
    private static boolean alive(ServerWorld w,State st){return st.cronos!=null&&w.getEntity(st.cronos) instanceof CronosEntity k&&k.isAlive();}
    private static boolean spawn(ServerWorld w,State st,BlockPos c,int level){
        var cronos=UnderworldContent.CRONOS.create(w);if(cronos==null)return false;
        cronos.refreshPositionAndAngles(c.getX()+.5,c.getY()+1,c.getZ()+6.5,180,0);cronos.addCommandTag("aetheria_tartarus");cronos.setRematch(level);
        if(!w.spawnEntity(cronos))return false;
        st.cronos=cronos.getUuid();st.markDirty();
        w.spawnParticles(net.minecraft.particle.ParticleTypes.REVERSE_PORTAL,cronos.getX(),cronos.getY()+2,cronos.getZ(),120,1,2,1,.1);
        w.playSound(null,cronos.getBlockPos(),net.minecraft.sound.SoundEvents.BLOCK_BELL_RESONATE,net.minecraft.sound.SoundCategory.HOSTILE,2,.4F);
        Aetheria.LOGGER.info("[Tartarus] wake cronos {} level {}",cronos.getUuid(),level);
        return true;
    }
    static boolean summon(MinecraftServer s,int level){var st=State.get(s);var c=center(s);return c!=null&&!alive(s.getWorld(World.NETHER),st)&&spawn(s.getWorld(World.NETHER),st,c,level);}
    /** Revanche: a clock offered on the gold at the centre calls Cronos again once his chapter is done. */
    private static net.minecraft.util.ActionResult offering(PlayerEntity p,World world,net.minecraft.util.Hand hand,net.minecraft.util.hit.BlockHitResult hit){
        if(world.isClient||world.getRegistryKey()!=World.NETHER||hand!=net.minecraft.util.Hand.MAIN_HAND)return net.minecraft.util.ActionResult.PASS;
        var s=world.getServer();var c=center(s);if(c==null)return net.minecraft.util.ActionResult.PASS;
        var pos=hit.getBlockPos();if(pos.getY()!=c.getY()||Math.abs(pos.getX()-c.getX())>1||Math.abs(pos.getZ()-c.getZ())>1)return net.minecraft.util.ActionResult.PASS;
        var sp=(net.minecraft.server.network.ServerPlayerEntity)p;var st=State.get(s);
        var stack=p.getStackInHand(hand);
        if(stack.isEmpty()){
            var info=UnderworldSteles.preview(st.defeats);
            sp.sendMessage(Text.translatable("message.aetheria.rematch.preview_tartarus",info.tier(),info.hpBonusPct(),info.dmgBonusPct(),info.bonusRolls()).formatted(Formatting.LIGHT_PURPLE),false);
            return net.minecraft.util.ActionResult.SUCCESS;
        }
        if(!stack.isOf(net.minecraft.item.Items.CLOCK))return net.minecraft.util.ActionResult.PASS;
        if(!QuestDataAttachment.get(sp).isClaimed(QUEST)){sp.sendMessage(Text.translatable("block.aetheria.asphodel_altar.not_yet").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
        if(alive((ServerWorld)world,st)){sp.sendMessage(Text.translatable("block.aetheria.asphodel_altar.busy").formatted(Formatting.GRAY),true);return net.minecraft.util.ActionResult.SUCCESS;}
        var info=UnderworldSteles.preview(st.defeats);
        if(spawn((ServerWorld)world,st,c,info.tier())){if(!p.isCreative())stack.decrement(1);
            sp.sendMessage(Text.translatable("message.aetheria.rematch.summoned",info.tier(),info.hpBonusPct(),info.dmgBonusPct(),info.bonusRolls()).formatted(Formatting.LIGHT_PURPLE),false);}
        return net.minecraft.util.ActionResult.SUCCESS;
    }
    static void cronosDefeated(ServerWorld w,CronosEntity boss){
        var st=State.get(w.getServer());st.defeats++;st.markDirty();
        for(var p:w.getPlayers(p->p.squaredDistanceTo(boss)<48*48)){
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,60,30));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("boss.aetheria.cronos.victory_title").formatted(Formatting.LIGHT_PURPLE)));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("boss.aetheria.cronos.victory_subtitle")));
        }
    }
    private TartarusPit(){}
}
