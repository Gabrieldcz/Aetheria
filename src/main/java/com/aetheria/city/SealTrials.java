package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.ConvergenceVoices;
import com.aetheria.puzzle.MemoryEchoes;
import com.aetheria.puzzle.RootPath;
import com.aetheria.puzzle.RingEmbers;
import com.aetheria.puzzle.TideTanks;
import com.aetheria.puzzle.VoidMirrors;
import net.minecraft.block.CampfireBlock;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BulbBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/**
 * F10, the six seal sanctuaries' trials (bible: docs/renascimento/PUZZLES.md). Each arena (SealSanctuaries, radius 22,
 * nothing that blocks a fight inside radius 18) gets one puzzle laid flush in its floor or on its rim, once it is built
 * and its chunks are loaded (old worlds too; laid again if a rebuild wiped it). The shared part lives here: the saved
 * state, the player-on-a-stone detection, the reward (once per player, with a clue for the Convergence), the reset ten
 * minutes after an answer, the hints, the QA commands. Each sanctuary's own rule is a {@link Trial}.
 */
public final class SealTrials {
    static final int AGAIN=12000,NEAR=24;

    /** What a trial sees: its world, the arena's centre (floor level), its saved data and the seed for its deals. */
    record Ctx(ServerWorld w,BlockPos center,int seal,NbtCompound n,long seed){
        BlockPos at(int x,int y,int z){return center.add(x,y,z);}
        int turn(){return n.getInt("turn");}
        void set(int x,int y,int z,BlockState b){w.setBlockState(at(x,y,z),b,Block.NOTIFY_ALL);}
        void dirty(){State.get(w.getServer()).markDirty();}
    }
    interface Trial {
        void lay(Ctx c);
        /** Whether the trial's blocks are still there (a rebuilt arena wipes them). */
        boolean present(Ctx c);
        default void tick(Ctx c){}
        /** A player stood on a new block in the arena (the block under their feet). */
        default void step(Ctx c,PlayerEntity p,BlockPos below){}
        /** A player used a block; true if the trial took it. */
        default boolean use(Ctx c,PlayerEntity p,BlockPos at){return false;}
        /** QA: the trial answered like a player; returns a report starting with PASS or FAIL. */
        String qa(Ctx c,ServerPlayerEntity fake);
    }
    static final Map<Integer,Trial> TRIALS=new HashMap<>();
    static{TRIALS.put(1,new Echoes());TRIALS.put(2,new Embers());TRIALS.put(3,new Tanks());TRIALS.put(4,new Roots());TRIALS.put(5,new Mirrors());TRIALS.put(6,new Voices());}
    public static final Block MIRROR=net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,Identifier.of("aetheria","void_mirror"),
        new VoidMirrorBlock(net.minecraft.block.AbstractBlock.Settings.copy(Blocks.OBSIDIAN).strength(-1F,3600000F).luminance(st->4)));

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        final Map<Long,NbtCompound> sites=new HashMap<>();final Set<Integer> laid=new HashSet<>();
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_seal_trials");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){var s=new State();for(int v:n.getIntArray("laid"))s.laid.add(v);var p=n.getCompound("sites");
            for(var k:p.getKeys())try{s.sites.put(Long.parseLong(k),p.getCompound(k));}catch(NumberFormatException ignored){}return s;}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){n.putIntArray("laid",laid.stream().mapToInt(i->i).toArray());var p=new NbtCompound();for(var e:sites.entrySet())p.put(Long.toString(e.getKey()),e.getValue());n.put("sites",p);return n;}
    }
    private static final Map<UUID,BlockPos> standing=new HashMap<>();

    public static void init(){
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.ITEM,Identifier.of("aetheria","void_mirror"),new net.minecraft.item.BlockItem(MIRROR,new net.minecraft.item.Item.Settings()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(SealTrials::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->standing.clear());
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((p,world,hand,hit)->{
            if(world.isClient||hand!=net.minecraft.util.Hand.MAIN_HAND||!(world instanceof ServerWorld w))return net.minecraft.util.ActionResult.PASS;
            var c=near(w,hit.getBlockPos());if(c==null)return net.minecraft.util.ActionResult.PASS;
            return TRIALS.get(c.seal()).use(c,p,hit.getBlockPos())?net.minecraft.util.ActionResult.SUCCESS:net.minecraft.util.ActionResult.PASS;
        });
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var seal=argument("seal",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,6));
            seal.then(literal("lay").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos()).executes(c->{
                int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"seal");var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");
                if(!TRIALS.containsKey(n))return say(c.getSource(),"seal=FAIL no trial "+n);
                var ctx=ctx(c.getSource().getWorld(),o,n);TRIALS.get(n).lay(ctx);fresh(ctx);return say(c.getSource(),"seal "+n+" lay "+o.toShortString());})));
            seal.then(literal("solve").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos()).executes(c->{
                int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"seal");var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");
                var src=c.getSource();var ctx=ctx(src.getWorld(),o,n);var out=TRIALS.get(n).qa(ctx,net.fabricmc.fabric.api.entity.FakePlayer.get(src.getWorld()));
                if(out.startsWith("PASS")&&!ctx.n().getBoolean("solved"))out="FAIL not marked solved ("+out+")";
                return say(src,"seal"+n+"="+out+" at "+o.toShortString());})));
            seal.then(literal("lit").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos()).executes(c->{
                var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");var w=c.getSource().getWorld();var sb=new StringBuilder();
                for(int i=0;i<MemoryEchoes.STONES;i++){var b=w.getBlockState(o.add(Echoes.STONE[i][0],0,Echoes.STONE[i][1]));sb.append(b.isOf(Blocks.WAXED_COPPER_BULB)&&b.get(BulbBlock.LIT)?'1':'0');}
                var out="seal lit="+sb;c.getSource().sendFeedback(()->Text.literal(out),false);return 1;})));
            seal.then(literal("listen").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos()).executes(c->{
                var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");var ctx=ctx(c.getSource().getWorld(),o,1);
                ctx.n().putLong("playing",ctx.w().getTime());ctx.dirty();return say(c.getSource(),"seal1 listen "+o.toShortString());})));
            seal.then(literal("step").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos()).then(argument("stone",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,5)).executes(c->{
                var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");int i=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"stone");
                var src=c.getSource();var ctx=ctx(src.getWorld(),o,1);TRIALS.get(1).step(ctx,net.fabricmc.fabric.api.entity.FakePlayer.get(src.getWorld()),o.add(Echoes.STONE[i][0],0,Echoes.STONE[i][1]));
                return say(src,"seal1 step "+i+" progress="+ctx.n().getInt("progress")+" solved="+ctx.n().getBoolean("solved"));}))));
            d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("puzzleqa").then(literal("seal").then(seal))));
        });
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}

    static Ctx ctx(ServerWorld w,BlockPos center,int seal){
        var st=State.get(w.getServer());var n=st.sites.computeIfAbsent(center.asLong(),k->new NbtCompound());
        if(!n.contains("seal")){n.putInt("seal",seal);st.markDirty();}
        return new Ctx(w,center,n.getInt("seal"),n,w.getServer().getOverworld().getSeed()^center.asLong()*0x5851F42D4C957F2DL^seal);
    }
    private static void fresh(Ctx c){c.n().putBoolean("solved",false);c.n().putInt("fails",0);c.dirty();Aetheria.LOGGER.info("[SealTrial] seal {} laid at {} turn {}",c.seal(),c.center().toShortString(),c.turn());}
    /** The trial site whose arena holds a block, if any. */
    static Ctx near(ServerWorld w,BlockPos b){
        for(var e:State.get(w.getServer()).sites.entrySet()){var o=BlockPos.fromLong(e.getKey());
            if(Math.abs(b.getX()-o.getX())<=NEAR&&Math.abs(b.getZ()-o.getZ())<=NEAR&&Math.abs(b.getY()-o.getY())<=12&&TRIALS.containsKey(e.getValue().getInt("seal"))){
                var c=ctx(w,o,e.getValue().getInt("seal"));if(TRIALS.get(c.seal()).present(c))return c;}}
        return null;
    }
    static void fail(Ctx c){c.n().putInt("fails",c.n().getInt("fails")+1);c.dirty();c.w().playSound(null,c.center(),SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(),SoundCategory.BLOCKS,1F,.5F);}
    static boolean hinting(Ctx c,int after){return !c.n().getBoolean("solved")&&c.n().getInt("fails")>=after;}
    static void glow(Ctx c,BlockPos b){c.w().spawnParticles(ParticleTypes.GLOW,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,8,.25,.2,.25,0);}
    /** The answer: reward each player in the arena once, with the Convergence clue; deal again in ten minutes. */
    static void solved(Ctx c){
        var n=c.n();n.putBoolean("solved",true);n.putLong("againAt",c.w().getTime()+AGAIN);c.dirty();
        var w=c.w();w.playSound(null,c.center(),SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,SoundCategory.BLOCKS,1F,1F);
        w.spawnParticles(ParticleTypes.END_ROD,c.center().getX()+.5,c.center().getY()+3,c.center().getZ()+.5,60,2,1.5,2,.05);
        var paid=new HashSet<String>();for(var v:n.getList("paid",8))paid.add(v.asString());
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/realm_cache")));
        var center=Vec3d.ofCenter(c.center());
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(center)<NEAR*NEAR)){
            if(c.seal()<=5)p.sendMessage(Text.translatable("message.aetheria.seal_trial.clue",Text.translatable("seal.aetheria.voice_of."+c.seal()),ConvergenceVoices.place(w.getServer().getOverworld().getSeed(),c.seal())).formatted(Formatting.LIGHT_PURPLE),false);
            if(!paid.add(p.getUuidAsString())){p.sendMessage(Text.translatable("message.aetheria.seal_trial.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.seal_trial.solved."+c.seal()).formatted(Formatting.GOLD),false);
        }
        var list=new NbtList();for(var id:paid)list.add(NbtString.of(id));n.put("paid",list);c.dirty();
        Aetheria.LOGGER.info("[SealTrial] seal {} answered at {} after {} misses",c.seal(),c.center().toShortString(),n.getInt("fails"));
    }
    /** The entry sign, by the south causeway, facing those who come in. */
    static void sign(Ctx c,String key){sign(c,key,null);}
    static void sign(Ctx c,String key,Object arg){
        c.set(2,0,19,c.w().getBlockState(c.at(2,0,18)));
        c.set(2,1,19,Blocks.DARK_OAK_SIGN.getDefaultState().with(net.minecraft.block.SignBlock.ROTATION,0));
        if(c.w().getBlockEntity(c.at(2,1,19)) instanceof net.minecraft.block.entity.SignBlockEntity s){
            var text=new net.minecraft.block.entity.SignText();
            for(int i=0;i<4;i++)text=text.withMessage(i,arg!=null&&i==3?Text.translatable(key+(i+1),arg):Text.translatable(key+(i+1)));
            s.setText(text.withColor(net.minecraft.util.DyeColor.WHITE).withGlowing(true),true);c.w().updateListeners(c.at(2,1,19),s.getCachedState(),s.getCachedState(),3);}
    }

    private static void tick(MinecraftServer s){
        var st=State.get(s);
        if(s.getTicks()%40==31)for(int n=1;n<=6;n++){
            if(!TRIALS.containsKey(n))continue;var r=SealSanctuaries.region(s,n);if(r==null||!r.built())continue;var w=SealSanctuaries.world(s,n);if(w==null)continue;
            var center=new BlockPos(r.x(),r.y(),r.z());
            if(!w.isChunkLoaded((center.getX()-20)>>4,(center.getZ()-20)>>4)||!w.isChunkLoaded((center.getX()+20)>>4,(center.getZ()+20)>>4))continue;
            var c=ctx(w,center,n);
            if(!st.laid.contains(n)||!TRIALS.get(n).present(c)){TRIALS.get(n).lay(c);fresh(c);st.laid.add(n);st.markDirty();}
        }
        if(s.getTicks()%2!=0)return;
        for(var e:new ArrayList<>(st.sites.entrySet())){var o=BlockPos.fromLong(e.getKey());int seal=e.getValue().getInt("seal");var trial=TRIALS.get(seal);if(trial==null)continue;
            for(var w:s.getWorlds()){if(!w.isChunkLoaded(o.getX()>>4,o.getZ()>>4))continue;var c=ctx(w,o,seal);if(!trial.present(c))continue;
                if(c.n().getBoolean("solved")){if(w.getTime()>=c.n().getLong("againAt")){c.n().putInt("turn",c.turn()+1);trial.lay(c);fresh(c);}continue;}
                trial.tick(c);
                var center=Vec3d.ofCenter(o);
                for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(center)<NEAR*NEAR)){
                    // Standing on a block: feet on its top (a hop or a flight off it is leaving it), as in the Bull's Floor.
                    var below=p.getBlockPos().down();if(p.getY()-(below.getY()+1)>.3)continue;
                    if(below.equals(standing.get(p.getUuid())))continue;standing.put(p.getUuid(),below);
                    if(below.getY()==o.getY())trial.step(c,p,below);
                }
            }}
    }

    // ================================================================ 1 Memória: the Echoes
    /** Six copper bulbs in the floor sing five notes in turn; step on them in the same order. */
    static final class Echoes implements Trial {
        static final int[][] STONE=new int[6][];
        static{for(int i=0;i<6;i++){double a=Math.toRadians(i*60);STONE[i]=new int[]{(int)Math.round(9*Math.sin(a)),(int)Math.round(-9*Math.cos(a))};}}
        static final float[] PITCH={.5F,.63F,.75F,.84F,1F,1.26F};
        static final int BEAT=18,SHOW=12,PAUSE=300;
        int[] seq(Ctx c){return MemoryEchoes.sequence(c.seed(),c.turn());}
        void light(Ctx c,int i,boolean on){var b=c.at(STONE[i][0],0,STONE[i][1]);var s=c.w().getBlockState(b);if(s.isOf(Blocks.WAXED_COPPER_BULB)&&s.get(BulbBlock.LIT)!=on)c.w().setBlockState(b,s.with(BulbBlock.LIT,on),Block.NOTIFY_ALL);}
        void sing(Ctx c,int i){var b=c.at(STONE[i][0],1,STONE[i][1]);c.w().playSound(null,b,SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),SoundCategory.BLOCKS,2F,PITCH[i]);
            c.w().spawnParticles(ParticleTypes.NOTE,b.getX()+.5,b.getY()+.4,b.getZ()+.5,1,0,0,0,i/6D);}
        @Override public void lay(Ctx c){for(int i=0;i<6;i++)c.set(STONE[i][0],0,STONE[i][1],Blocks.WAXED_COPPER_BULB.getDefaultState());
            c.n().putInt("progress",0);c.n().putLong("playAt",c.w().getTime()+100);c.n().putLong("playing",-1);sign(c,"sign.aetheria.seal_trial.1.");}
        @Override public boolean present(Ctx c){return c.w().getBlockState(c.at(STONE[0][0],0,STONE[0][1])).isOf(Blocks.WAXED_COPPER_BULB);}
        @Override public void tick(Ctx c){
            long t=c.w().getTime(),start=c.n().getLong("playing");int[] s=seq(c);
            if(start>=0){long k=(t-start)/BEAT,in=(t-start)%BEAT;
                if(k>=s.length){for(int i=0;i<6;i++)light(c,i,false);c.n().putLong("playing",-1);c.n().putLong("playAt",t+PAUSE);c.dirty();return;}
                for(int i=0;i<6;i++)light(c,i,i==s[(int)k]&&in<SHOW);
                if(in==0||in==1&&(t-start)%2==1)sing(c,s[(int)k]);
                return;}
            if(c.n().getInt("progress")==0&&t>=c.n().getLong("playAt")){
                if(c.w().getPlayers(q->!q.isSpectator()&&q.squaredDistanceTo(Vec3d.ofCenter(c.center()))<NEAR*NEAR).isEmpty())return;
                c.n().putLong("playing",t);c.dirty();}
            if(hinting(c,3)&&t%40==0){int p=c.n().getInt("progress");if(p<s.length)glow(c,c.at(STONE[s[p]][0],0,STONE[s[p]][1]));}
        }
        @Override public void step(Ctx c,PlayerEntity p,BlockPos below){
            int i=-1;for(int k=0;k<6;k++)if(below.equals(c.at(STONE[k][0],0,STONE[k][1])))i=k;if(i<0||c.n().getLong("playing")>=0)return;
            int[] s=seq(c);int next=MemoryEchoes.step(s,c.n().getInt("progress"),i);
            if(next<0){for(int k=0;k<6;k++)light(c,k,false);c.n().putInt("progress",0);c.n().putLong("playAt",c.w().getTime()+40);fail(c);return;}
            c.n().putInt("progress",next);c.dirty();light(c,i,true);sing(c,i);
            if(MemoryEchoes.done(s,next)){for(int k=0;k<6;k++)light(c,k,true);solved(c);}
        }
        /** QA here only checks the stones; the answer is played by tools/f10_seal_qa.py, which watches the stones sing. */
        @Override public String qa(Ctx c,ServerPlayerEntity fake){return present(c)?"PASS stones present":"FAIL no stones";}
    }

    // ================================================================ 4 Raiz: the Root's Path
    /** A 5x5 patch of moss south of the altar; walk it from the root, every tile once. */
    static final class Roots implements Trial {
        static final int X0=-2,Z0=5;
        RootPath.Patch patch(Ctx c){return RootPath.patch(c.seed(),c.turn());}
        BlockPos cell(Ctx c,int i){return c.at(X0+i%RootPath.SIZE,0,Z0+i/RootPath.SIZE);}
        int cellOf(Ctx c,BlockPos b){int x=b.getX()-c.center().getX()-X0,z=b.getZ()-c.center().getZ()-Z0;return x<0||z<0||x>=RootPath.SIZE||z>=RootPath.SIZE?-1:z*RootPath.SIZE+x;}
        int[] rootAt(RootPath.Patch p){int x=p.start()%RootPath.SIZE,z=p.start()/RootPath.SIZE;
            return z==0?new int[]{X0+x,Z0-1}:x==0?new int[]{X0-1,Z0+z}:x==RootPath.SIZE-1?new int[]{X0+RootPath.SIZE,Z0+z}:new int[]{X0+x,Z0+RootPath.SIZE};}
        void grow(Ctx c){var p=patch(c);for(int i=0;i<RootPath.CELLS;i++)if(p.moss()[i])c.w().setBlockState(cell(c,i),Blocks.MOSS_BLOCK.getDefaultState(),Block.NOTIFY_ALL);c.n().putIntArray("trail",new int[0]);c.dirty();}
        @Override public void lay(Ctx c){
            var floor=Blocks.MOSSY_STONE_BRICKS.getDefaultState();
            for(int x=X0-1;x<=X0+RootPath.SIZE;x++)for(int z=Z0-1;z<=Z0+RootPath.SIZE;z++)c.set(x,0,z,floor);
            for(int x=X0-1;x<=X0+RootPath.SIZE;x++)for(int z=Z0-1;z<=Z0+RootPath.SIZE;z++)for(int y=1;y<=2;y++)if(!c.w().getBlockState(c.at(x,y,z)).isAir())c.set(x,y,z,Blocks.AIR.getDefaultState());
            var p=patch(c);int[] r=rootAt(p);c.set(r[0],0,r[1],Blocks.ROOTED_DIRT.getDefaultState());c.set(r[0],1,r[1],Blocks.HANGING_ROOTS.getDefaultState());
            grow(c);sign(c,"sign.aetheria.seal_trial.4.");}
        @Override public boolean present(Ctx c){var p=patch(c);var s=c.w().getBlockState(cell(c,p.start()));return s.isOf(Blocks.MOSS_BLOCK)||s.isOf(Blocks.COARSE_DIRT);}
        @Override public void step(Ctx c,PlayerEntity p,BlockPos below){
            int cell=cellOf(c,below);int[] t=c.n().getIntArray("trail");
            if(cell<0&&t.length==0)return;
            var patch=patch(c);var trail=new ArrayList<Integer>();for(int v:t)trail.add(v);
            if(cell<0&&t.length>0){grow(c);fail(c);return;}
            var next=RootPath.step(patch,trail,cell);
            if(next==null){if(t.length>0||patch.moss()[cell]){grow(c);if(t.length>0)fail(c);}return;}
            c.w().setBlockState(cell(c,cell),Blocks.COARSE_DIRT.getDefaultState(),Block.NOTIFY_ALL);
            c.w().playSound(null,cell(c,cell),SoundEvents.BLOCK_MOSS_BREAK,SoundCategory.BLOCKS,1F,.8F+next.size()*.03F);
            c.n().putIntArray("trail",next.stream().mapToInt(i->i).toArray());c.dirty();
            if(RootPath.done(patch,next))solved(c);
        }
        @Override public void tick(Ctx c){
            if(hinting(c,RootPath.HINT_AFTER)&&c.w().getTime()%40==0){var p=patch(c);var walk=RootPath.solve(p);int[] t=c.n().getIntArray("trail");
                if(walk!=null&&t.length<walk.size())glow(c,cell(c,walk.get(t.length)));}
        }
        /** QA: reads the moss and the root like a player, plans a walk from the root, and stands on each tile in turn (a wrong first step too). */
        @Override public String qa(Ctx c,ServerPlayerEntity fake){
            boolean[] moss=new boolean[RootPath.CELLS];for(int i=0;i<RootPath.CELLS;i++)moss[i]=c.w().getBlockState(cell(c,i)).isOf(Blocks.MOSS_BLOCK);
            int start=-1;for(int i=0;i<RootPath.CELLS;i++)if(moss[i]){var b=cell(c,i);for(var d:net.minecraft.util.math.Direction.Type.HORIZONTAL)if(c.w().getBlockState(b.offset(d)).isOf(Blocks.ROOTED_DIRT))start=i;}
            if(start<0)return "FAIL no root";
            var seen=new RootPath.Patch(moss,start);var walk=RootPath.solve(seen);if(walk==null)return "FAIL no walk from what is shown";
            step(c,fake,cell(c,walk.get(0)));step(c,fake,cell(c,walk.get(1)));step(c,fake,cell(c,walk.get(0)));
            boolean grewBack=c.w().getBlockState(cell(c,walk.get(0))).isOf(Blocks.MOSS_BLOCK)&&c.n().getIntArray("trail").length==0;
            for(int i:walk)step(c,fake,cell(c,i));
            return (grewBack?"PASS":"FAIL no regrow")+" tiles="+walk.size()+" start="+start;
        }
    }

    /** A spot on the rim, inside the wall (radius 20), at an angle from the north, clockwise. */
    static int[] rim(double degrees){double a=Math.toRadians(degrees);return new int[]{(int)Math.round(20*Math.sin(a)),(int)Math.round(-20*Math.cos(a))};}
    static void clearAbove(Ctx c,int x,int z,int from,int to){for(int y=from;y<=to;y++)if(!c.w().getBlockState(c.at(x,y,z)).isAir())c.set(x,y,z,Blocks.AIR.getDefaultState());}

    // ================================================================ 2 Cinza: the Embers
    /** Eight campfires round the rim; touching one turns it and its two neighbours; light all eight. */
    static final class Embers implements Trial {
        static final int[][] FIRE=new int[8][];
        static{for(int i=0;i<8;i++)FIRE[i]=rim(22.5+45*i);}
        int lit(Ctx c){int l=0;for(int i=0;i<8;i++){var b=c.w().getBlockState(c.at(FIRE[i][0],1,FIRE[i][1]));if(b.isOf(Blocks.CAMPFIRE)&&b.get(CampfireBlock.LIT))l|=1<<i;}return l;}
        void show(Ctx c,int l){for(int i=0;i<8;i++){var b=c.at(FIRE[i][0],1,FIRE[i][1]);var st=c.w().getBlockState(b);boolean on=(l>>i&1)==1;
            if(!st.isOf(Blocks.CAMPFIRE))c.w().setBlockState(b,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT,on),Block.NOTIFY_ALL);
            else if(st.get(CampfireBlock.LIT)!=on)c.w().setBlockState(b,st.with(CampfireBlock.LIT,on),Block.NOTIFY_ALL);}}
        @Override public void lay(Ctx c){for(int i=0;i<8;i++){c.set(FIRE[i][0],0,FIRE[i][1],Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());clearAbove(c,FIRE[i][0],FIRE[i][1],1,3);}
            show(c,RingEmbers.deal(c.seed(),c.turn()));sign(c,"sign.aetheria.seal_trial.2.");}
        @Override public boolean present(Ctx c){return c.w().getBlockState(c.at(FIRE[0][0],1,FIRE[0][1])).isOf(Blocks.CAMPFIRE);}
        @Override public boolean use(Ctx c,PlayerEntity p,BlockPos at){
            int i=-1;for(int k=0;k<8;k++)if(at.equals(c.at(FIRE[k][0],1,FIRE[k][1])))i=k;if(i<0||c.n().getBoolean("solved"))return i>=0;
            int l=RingEmbers.touch(lit(c),i);show(c,l);c.n().putInt("fails",c.n().getInt("fails")+1);c.dirty();
            c.w().playSound(null,at,SoundEvents.ITEM_FIRECHARGE_USE,SoundCategory.BLOCKS,.8F,.8F+Integer.bitCount(l)*.08F);
            if(l==RingEmbers.ALL)solved(c);return true;
        }
        @Override public void tick(Ctx c){if(hinting(c,RingEmbers.HINT_AFTER)&&c.w().getTime()%40==0){int h=RingEmbers.hint(lit(c));if(h>=0)glow(c,c.at(FIRE[h][0],1,FIRE[h][1]));}}
        /** QA: reads which fires burn, works out the touches, and uses each campfire as a player would. */
        @Override public String qa(Ctx c,ServerPlayerEntity fake){
            int l=lit(c),plan=RingEmbers.solve(l);
            for(int i=0;i<8;i++)if((plan>>i&1)==1)use(c,fake,c.at(FIRE[i][0],1,FIRE[i][1]));
            return (lit(c)==RingEmbers.ALL?"PASS":"FAIL lit="+Integer.toBinaryString(lit(c)))+" start="+Integer.toBinaryString(l)+" touches="+Integer.bitCount(plan);
        }
    }

    // ================================================================ 3 Maré: the Sluices
    /** Three glass tanks on the rim, the tallest full; choose one, then another, to pour; leave the measure the sign asks. */
    static final class Tanks implements Trial {
        static final int[][] TANK={rim(-67.5),rim(-22.5),rim(22.5)};
        TideTanks.Deal deal(Ctx c){return TideTanks.deal(c.seed(),c.turn());}
        int[] water(Ctx c){int[] w=c.n().getIntArray("water");return w.length==3?w:deal(c).start();}
        void show(Ctx c,int[] w){var d=deal(c);int sel=c.n().contains("chosen")?c.n().getInt("chosen"):-1;
            for(int t=0;t<3;t++){for(int y=1;y<=d.cap()[t];y++)c.set(TANK[t][0],y,TANK[t][1],(y<=w[t]?Blocks.LIGHT_BLUE_STAINED_GLASS:Blocks.GLASS).getDefaultState());
                c.set(TANK[t][0],d.cap()[t]+1,TANK[t][1],Blocks.WAXED_COPPER_BULB.getDefaultState().with(BulbBlock.LIT,t==sel));}
            c.n().putIntArray("water",w);c.dirty();}
        int tankOf(Ctx c,BlockPos at){var d=deal(c);for(int t=0;t<3;t++)if(at.getX()==c.center().getX()+TANK[t][0]&&at.getZ()==c.center().getZ()+TANK[t][1]&&at.getY()>c.center().getY()&&at.getY()<=c.center().getY()+d.cap()[t]+1)return t;return -1;}
        @Override public void lay(Ctx c){var d=deal(c);for(int[] t:TANK){c.set(t[0],0,t[1],Blocks.PRISMARINE_BRICKS.getDefaultState());clearAbove(c,t[0],t[1],1,10);}
            c.n().remove("chosen");show(c,d.start());sign(c,"sign.aetheria.seal_trial.3.",d.goal());}
        @Override public boolean present(Ctx c){return c.w().getBlockState(c.at(TANK[0][0],1,TANK[0][1])).isOf(Blocks.LIGHT_BLUE_STAINED_GLASS)||c.w().getBlockState(c.at(TANK[0][0],1,TANK[0][1])).isOf(Blocks.GLASS);}
        @Override public boolean use(Ctx c,PlayerEntity p,BlockPos at){
            int t=tankOf(c,at);if(t<0)return false;if(c.n().getBoolean("solved"))return true;
            if(!c.n().contains("chosen")){c.n().putInt("chosen",t);show(c,water(c));c.w().playSound(null,at,SoundEvents.BLOCK_COPPER_BULB_TURN_ON,SoundCategory.BLOCKS,1F,1F);return true;}
            int from=c.n().getInt("chosen");c.n().remove("chosen");
            if(from==t){show(c,water(c));return true;}
            var d=deal(c);int[] w=TideTanks.pour(d.cap(),water(c),from,t);show(c,w);c.n().putInt("fails",c.n().getInt("fails")+1);c.dirty();
            c.w().playSound(null,at,SoundEvents.ITEM_BUCKET_EMPTY,SoundCategory.BLOCKS,1F,1F);
            if(TideTanks.done(w,d.goal()))solved(c);return true;
        }
        @Override public void tick(Ctx c){if(hinting(c,TideTanks.HINT_AFTER)&&c.w().getTime()%40==0){var d=deal(c);var plan=TideTanks.solve(d.cap(),water(c),d.goal());
            if(plan!=null&&!plan.isEmpty()){int t=c.n().contains("chosen")?plan.get(0)[1]:plan.get(0)[0];glow(c,c.at(TANK[t][0],d.cap()[t]+1,TANK[t][1]));}}}
        /** QA: measures each tank's height and water by its glass, reads the asked measure off the sign, and pours as a player would (choose, then pour). */
        @Override public String qa(Ctx c,ServerPlayerEntity fake){
            int[] cap=new int[3],w=new int[3];
            for(int t=0;t<3;t++)for(int y=1;y<=10;y++){var b=c.w().getBlockState(c.at(TANK[t][0],y,TANK[t][1]));if(b.isOf(Blocks.LIGHT_BLUE_STAINED_GLASS)){cap[t]++;w[t]++;}else if(b.isOf(Blocks.GLASS))cap[t]++;}
            int goal=-1;if(c.w().getBlockEntity(c.at(2,1,19)) instanceof net.minecraft.block.entity.SignBlockEntity s&&s.getFrontText().getMessage(3,false).getContent() instanceof net.minecraft.text.TranslatableTextContent tr&&tr.getArgs().length>0)goal=Integer.parseInt(String.valueOf(tr.getArgs()[0]).replaceAll("[^0-9]",""));
            if(goal<0)return "FAIL no measure on the sign";
            var plan=TideTanks.solve(cap,w,goal);if(plan==null)return "FAIL no way from what is shown";
            for(int[] p:plan){use(c,fake,c.at(TANK[p[0]][0],1,TANK[p[0]][1]));use(c,fake,c.at(TANK[p[1]][0],cap[p[1]],TANK[p[1]][1]));}
            return (TideTanks.done(water(c),goal)?"PASS":"FAIL water="+Arrays.toString(water(c)))+" tanks="+Arrays.toString(cap)+" goal="+goal+" pours="+plan.size();
        }
    }

    // ================================================================ 5 Vazio: the Mirrors
    /** A 5x5 floor south of the altar with seven mirrors; a beam from the west; lead it out through the eye. */
    static final class Mirrors implements Trial {
        static final int X0=-2,Z0=5;
        VoidMirrors.Deal deal(Ctx c){return VoidMirrors.deal(c.seed(),c.turn());}
        BlockPos cell(Ctx c,int i){return c.at(X0+i%VoidMirrors.SIZE,0,Z0+i/VoidMirrors.SIZE);}
        int[] exitAt(int e){return e<5?new int[]{X0+e,Z0-1}:e<10?new int[]{X0+5,Z0+e-5}:e<15?new int[]{X0+e-10,Z0+5}:new int[]{X0-1,Z0+e-15};}
        int[] lean(Ctx c){int[] l=new int[VoidMirrors.CELLS];for(int i=0;i<VoidMirrors.CELLS;i++){var b=c.w().getBlockState(cell(c,i));if(b.isOf(MIRROR))l[i]=b.get(VoidMirrorBlock.LEAN);}return l;}
        @Override public void lay(Ctx c){var d=deal(c);
            for(int x=X0-1;x<=X0+5;x++)for(int z=Z0-1;z<=Z0+5;z++){c.set(x,0,z,Blocks.PURPUR_BLOCK.getDefaultState());clearAbove(c,x,z,1,2);}
            for(int i=0;i<VoidMirrors.CELLS;i++)c.w().setBlockState(cell(c,i),d.mirror()[i]?MIRROR.getDefaultState().with(VoidMirrorBlock.LEAN,d.start()[i]):Blocks.OBSIDIAN.getDefaultState(),Block.NOTIFY_ALL);
            c.set(X0-1,0,Z0+d.row(),Blocks.MAGENTA_GLAZED_TERRACOTTA.getDefaultState().with(net.minecraft.block.GlazedTerracottaBlock.FACING,net.minecraft.util.math.Direction.WEST));
            int[] e=exitAt(d.eye());c.set(e[0],0,e[1],Blocks.WAXED_COPPER_BULB.getDefaultState().with(BulbBlock.LIT,false));
            sign(c,"sign.aetheria.seal_trial.5.");}
        @Override public boolean present(Ctx c){var b=c.w().getBlockState(cell(c,0));return b.isOf(MIRROR)||b.isOf(Blocks.OBSIDIAN);}
        void beam(Ctx c,int[] lean){var d=deal(c);var path=new ArrayList<Integer>();int out=VoidMirrors.trace(d.mirror(),lean,d.row(),path);
            for(int i:path){var b=cell(c,i);c.w().spawnParticles(ParticleTypes.END_ROD,b.getX()+.5,b.getY()+1.15,b.getZ()+.5,2,.15,0,.15,0);}
            int[] e=exitAt(out);var b=c.at(e[0],0,e[1]);c.w().spawnParticles(ParticleTypes.END_ROD,b.getX()+.5,b.getY()+1.15,b.getZ()+.5,3,.1,.1,.1,0);}
        @Override public boolean use(Ctx c,PlayerEntity p,BlockPos at){
            var st=c.w().getBlockState(at);if(!st.isOf(MIRROR))return false;if(c.n().getBoolean("solved"))return true;
            c.w().setBlockState(at,st.with(VoidMirrorBlock.LEAN,1-st.get(VoidMirrorBlock.LEAN)),Block.NOTIFY_ALL);
            c.w().playSound(null,at,SoundEvents.BLOCK_AMETHYST_CLUSTER_PLACE,SoundCategory.BLOCKS,1F,1.3F);
            c.n().putInt("fails",c.n().getInt("fails")+1);c.dirty();
            var d=deal(c);int[] l=lean(c);beam(c,l);
            if(VoidMirrors.trace(d.mirror(),l,d.row(),null)==d.eye()){int[] e=exitAt(d.eye());c.set(e[0],0,e[1],Blocks.WAXED_COPPER_BULB.getDefaultState().with(BulbBlock.LIT,true));solved(c);}
            return true;
        }
        @Override public void tick(Ctx c){if(c.w().getTime()%10==0)beam(c,lean(c));
            if(hinting(c,VoidMirrors.HINT_AFTER)&&c.w().getTime()%40==0){var d=deal(c);int h=VoidMirrors.hint(d.mirror(),lean(c),d.row(),d.eye());if(h>=0)glow(c,cell(c,h));}}
        /** QA: reads the mirrors, the beam's source and the eye off the floor, works out the flips, and uses each mirror as a player would. */
        @Override public String qa(Ctx c,ServerPlayerEntity fake){
            boolean[] m=new boolean[VoidMirrors.CELLS];for(int i=0;i<VoidMirrors.CELLS;i++)m[i]=c.w().getBlockState(cell(c,i)).isOf(MIRROR);
            int row=-1,eye=-1;for(int z=0;z<5;z++)if(c.w().getBlockState(c.at(X0-1,0,Z0+z)).isOf(Blocks.MAGENTA_GLAZED_TERRACOTTA))row=z;
            for(int e=0;e<20;e++){int[] p=exitAt(e);if(c.w().getBlockState(c.at(p[0],0,p[1])).isOf(Blocks.WAXED_COPPER_BULB))eye=e;}
            if(row<0||eye<0)return "FAIL source "+row+" eye "+eye;
            var flips=VoidMirrors.solve(m,lean(c),row,eye);if(flips==null)return "FAIL no way from what is shown";
            for(int i:flips)use(c,fake,cell(c,i));
            boolean lit=c.w().getBlockState(c.at(exitAt(eye)[0],0,exitAt(eye)[1])).get(BulbBlock.LIT);
            return (lit?"PASS":"FAIL eye dark")+" row="+row+" eye="+eye+" flips="+flips.size();
        }
    }

    // ================================================================ 6 Convergência: the Five Voices
    /** Five plates in the floor, one per seal; step on them in the order the other five sanctuaries tell. */
    static final class Voices implements Trial {
        static final int[][] PLATE=new int[5][];
        static{for(int i=0;i<5;i++){double a=Math.toRadians(i*72);PLATE[i]=new int[]{(int)Math.round(15*Math.sin(a)),(int)Math.round(-15*Math.cos(a))};}}
        static final Block[] STONE={Blocks.AMETHYST_BLOCK,Blocks.POLISHED_BASALT,Blocks.CALCITE,Blocks.MOSS_BLOCK,Blocks.END_STONE_BRICKS};
        long world(Ctx c){return c.w().getServer().getOverworld().getSeed();}
        @Override public void lay(Ctx c){for(int i=0;i<5;i++)c.set(PLATE[i][0],0,PLATE[i][1],STONE[i].getDefaultState());c.n().putInt("progress",0);sign(c,"sign.aetheria.seal_trial.6.");}
        @Override public boolean present(Ctx c){return c.w().getBlockState(c.at(PLATE[0][0],0,PLATE[0][1])).isOf(STONE[0]);}
        @Override public void step(Ctx c,PlayerEntity p,BlockPos below){
            int i=-1;for(int k=0;k<5;k++)if(below.equals(c.at(PLATE[k][0],0,PLATE[k][1])))i=k;if(i<0)return;
            p.sendMessage(Text.translatable("message.aetheria.seal_trial.voice",Text.translatable("seal.aetheria.voice_of."+(i+1))).formatted(Formatting.LIGHT_PURPLE),true);
            int next=ConvergenceVoices.strike(world(c),c.n().getInt("progress"),i+1);
            if(next<0){c.n().putInt("progress",0);fail(c);return;}
            c.n().putInt("progress",next);c.dirty();var b=c.at(PLATE[i][0],1,PLATE[i][1]);
            c.w().playSound(null,b,SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE,SoundCategory.BLOCKS,1.5F,.6F+next*.15F);
            c.w().spawnParticles(ParticleTypes.END_ROD,b.getX()+.5,b.getY()+.2,b.getZ()+.5,12,.2,.6,.2,.02);
            if(next==ConvergenceVoices.VOICES)solved(c);
        }
        @Override public void tick(Ctx c){
            if(hinting(c,ConvergenceVoices.HINT_AFTER)&&c.w().getTime()%40==0){int p=c.n().getInt("progress");int seal=ConvergenceVoices.order(world(c))[p];glow(c,c.at(PLATE[seal-1][0],0,PLATE[seal-1][1]));}
        }
        /** QA: takes the order from the five clues the other sanctuaries give (the same text), strikes one wrong plate, then all five in order. */
        @Override public String qa(Ctx c,ServerPlayerEntity fake){
            int[] order=new int[5];for(int seal=1;seal<=5;seal++)order[ConvergenceVoices.place(world(c),seal)-1]=seal;
            int wrong=order[1];step(c,fake,c.at(PLATE[wrong-1][0],0,PLATE[wrong-1][1]));
            boolean missed=c.n().getInt("progress")==0&&c.n().getInt("fails")>0;
            for(int seal:order)step(c,fake,c.at(PLATE[seal-1][0],0,PLATE[seal-1][1]));
            return (missed?"PASS":"FAIL wrong plate counted")+" order="+Arrays.toString(order);
        }
    }
    private SealTrials(){}
}
