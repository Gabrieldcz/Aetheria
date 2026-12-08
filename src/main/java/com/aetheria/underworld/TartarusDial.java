package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.DialRules;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * F10: the two puzzles of the Tártaro's clock floor (rules in puzzle/DialRules, bible in docs/renascimento/PUZZLES.md).
 * <ul>
 * <li><b>The hours Cronos hears:</b> two hands of raw gold drawn on the dial point at two hour stones; strike (use)
 *     the short hand's stone, then the long hand's. A wrong stone tolls low and starts over; after three, soul sparks
 *     rise from the right stone.</li>
 * <li><b>The fires of the hourglass:</b> turning the hourglass (use any of its blocks) puts out the soul fires of the
 *     four diagonal stones (DialRules.FIRES) one by one in a fresh order; strike them in that same order before the sand runs out (40 s).
 *     Each right strike relights its fire; a wrong one or the end of the sand relights all.</li>
 * </ul>
 * Both pay once per player (a roll of the Asphodel chest, a clock for Cronos's rematch, experience). Everything lives in
 * a world-saved state; the vault's blocks are the only display, so every player sees the same thing. The hands are
 * drawn the first time the vault is loaded with someone near, so vaults built before F10 get them too.
 */
public final class TartarusDial {
    static final int SHOW_STEP=24,SAND=800,HINT_AFTER=3;

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        boolean drawn;int clockStep,clockFailures,fireTurn,firePhase,fireIndex,fireFailures;long fireClock;
        final Set<UUID> clockDone=new HashSet<>(),fireDone=new HashSet<>();
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_tartarus_dial");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){
            var s=new State();s.drawn=n.getBoolean("drawn");s.clockStep=n.getInt("clockStep");s.clockFailures=n.getInt("clockFailures");
            s.fireTurn=n.getInt("fireTurn");s.fireFailures=n.getInt("fireFailures");
            // A sand run that was going when the world closed simply ends; the fires are relit on the next tick.
            s.firePhase=n.getInt("firePhase")!=0?3:0;
            for(var v:n.getList("clockDone",8))try{s.clockDone.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
            for(var v:n.getList("fireDone",8))try{s.fireDone.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
            return s;
        }
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
            n.putBoolean("drawn",drawn);n.putInt("clockStep",clockStep);n.putInt("clockFailures",clockFailures);n.putInt("fireTurn",fireTurn);
            n.putInt("firePhase",firePhase);n.putInt("fireFailures",fireFailures);
            var a=new NbtList();for(var id:clockDone)a.add(NbtString.of(id.toString()));n.put("clockDone",a);
            var b=new NbtList();for(var id:fireDone)b.add(NbtString.of(id.toString()));n.put("fireDone",b);
            return n;
        }
    }

    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(TartarusDial::tick);
        UseBlockCallback.EVENT.register(TartarusDial::use);
        // Server QA (tools/f10_tartarus_qa.py): read the floor like a player, strike stones with a stand-in, watch the fires.
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(x->x.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("tartarus")
                .then(net.minecraft.server.command.CommandManager.literal("read").executes(x->qaRead(x.getSource())))
                .then(net.minecraft.server.command.CommandManager.literal("fires").executes(x->qaFires(x.getSource())))
                .then(net.minecraft.server.command.CommandManager.literal("strike").then(net.minecraft.server.command.CommandManager.argument("part",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,12))
                    .executes(x->qaStrike(x.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(x,"part")))))))));
    }
    private static int qaRead(net.minecraft.server.command.ServerCommandSource src){
        var s=src.getServer();var c=TartarusPit.center(s);var w=s.getWorld(World.NETHER);if(c==null||w==null||!ready(w,c)){String miss="dial=missing";src.sendFeedback(()->Text.literal(miss),false);return 0;}
        // The hands as a player sees them: how far raw gold runs along each hour's ray.
        int[] len=new int[12];
        for(int h=0;h<12;h++)for(var cell:DialRules.hand(h,DialRules.LONG_HAND)){if(!w.getBlockState(c.add(cell[0],0,cell[1])).isOf(Blocks.RAW_GOLD_BLOCK))break;len[h]++;}
        int a=-1,b=-1;for(int h=0;h<12;h++){if(a<0||len[h]>len[a]){b=a;a=h;}else if(b<0||len[h]>len[b])b=h;}
        int lng=a,shrt=b;String out="short="+shrt+" long="+lng+" lengths="+java.util.Arrays.toString(len)+" drawn="+State.get(s).drawn;
        Aetheria.LOGGER.info("[PuzzleQA] tartarus read {}",out);src.sendFeedback(()->Text.literal(out),false);return 1;
    }
    private static int qaFires(net.minecraft.server.command.ServerCommandSource src){
        var s=src.getServer();var c=TartarusPit.center(s);var w=s.getWorld(World.NETHER);if(c==null||w==null)return 0;var st=State.get(s);
        var sb=new StringBuilder("lit=");for(int h:DialRules.FIRES){var b=w.getBlockState(fire(c,h));sb.append(b.isOf(Blocks.SOUL_CAMPFIRE)&&b.get(CampfireBlock.LIT)?1:0);}
        sb.append(" phase=").append(st.firePhase).append(" index=").append(st.fireIndex).append(" clockStep=").append(st.clockStep).append(" failures=").append(st.clockFailures).append("/").append(st.fireFailures);
        String out=sb.toString();src.sendFeedback(()->Text.literal(out),false);return 1;
    }
    private static int qaStrike(net.minecraft.server.command.ServerCommandSource src,int part){
        var s=src.getServer();var c=TartarusPit.center(s);var w=s.getWorld(World.NETHER);if(c==null||w==null)return 0;
        var at=part==12?c.add(0,1,TartarusPit.R-5):fire(c,part);
        strike(net.fabricmc.fabric.api.entity.FakePlayer.get(w),w,c,part,at);Aetheria.LOGGER.info("[PuzzleQA] tartarus strike {}",part);return 1;
    }
    private static long seed(ServerWorld w,BlockPos c){return w.getSeed()^c.asLong()*0x9E3779B97F4A7C15L;}
    private static int[] hands(ServerWorld w,BlockPos c){return DialRules.hands(seed(w,c));}
    private static BlockPos fire(BlockPos c,int hour){int[] s=DialRules.stoneXZ(hour);return c.add(s[0],DialRules.top(hour)+1,s[1]);}
    private static void lit(ServerWorld w,BlockPos at,boolean on){var st=w.getBlockState(at);if(st.isOf(Blocks.SOUL_CAMPFIRE)&&st.get(CampfireBlock.LIT)!=on)w.setBlockState(at,st.with(CampfireBlock.LIT,on),Block.NOTIFY_ALL);}
    private static boolean ready(ServerWorld w,BlockPos c){int r=TartarusPit.R;return w.isChunkLoaded(c.add(r,0,r))&&w.isChunkLoaded(c.add(-r,0,r))&&w.isChunkLoaded(c.add(r,0,-r))&&w.isChunkLoaded(c.add(-r,0,-r));}

    private static void tick(MinecraftServer s){
        if(s.getTicks()%4!=1)return;
        var c=TartarusPit.center(s);if(c==null)return;var w=s.getWorld(World.NETHER);if(w==null||!ready(w,c))return;
        var st=State.get(s);
        if(!st.drawn){
            int[] h=hands(w,c);
            for(var cell:DialRules.hand(h[1],DialRules.LONG_HAND))w.setBlockState(c.add(cell[0],0,cell[1]),Blocks.RAW_GOLD_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
            for(var cell:DialRules.hand(h[0],DialRules.SHORT_HAND))w.setBlockState(c.add(cell[0],0,cell[1]),Blocks.RAW_GOLD_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
            UnderworldSteles.ensureStele(w,c.add(-3,1,-20),Blocks.DARK_OAK_SIGN,0,"stele.aetheria.tartarus_dial");
            st.drawn=true;st.markDirty();Aetheria.LOGGER.info("[TartarusDial] hands short={} long={} at {}",h[0],h[1],c.toShortString());
        }
        long now=w.getTime();
        if(st.firePhase==3){for(int h:DialRules.FIRES)lit(w,fire(c,h),true);st.firePhase=0;st.markDirty();}
        if(st.firePhase==1&&now>=st.fireClock){
            // Showing: one fire goes out at a time, with a hiss, in this turn's order.
            int[] order=DialRules.fireOrder(seed(w,c),st.fireTurn);var at=fire(c,order[st.fireIndex]);
            lit(w,at,false);w.playSound(null,at,SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.BLOCKS,1.4F,.8F);
            w.spawnParticles(ParticleTypes.LARGE_SMOKE,at.getX()+.5,at.getY()+.6,at.getZ()+.5,12,.2,.4,.2,.02);
            if(++st.fireIndex>=4){st.firePhase=2;st.fireIndex=0;st.fireClock=now+SAND;}else st.fireClock=now+SHOW_STEP;
            st.markDirty();
        }
        if(st.firePhase==2){
            if(now>=st.fireClock){endFire(w,c,st,"message.aetheria.tartarus.sand_out");return;}
            if(now%20==1){var g=c.add(0,5,TartarusPit.R-5);w.spawnParticles(ParticleTypes.ASH,g.getX()+.5,g.getY()+.5,g.getZ()+.5,6,.1,.6,.1,0);}
            if(st.fireFailures>=HINT_AFTER&&now%20==1){int[] order=DialRules.fireOrder(seed(w,c),st.fireTurn);var at=fire(c,order[st.fireIndex]);
                w.spawnParticles(ParticleTypes.SOUL,at.getX()+.5,at.getY()+.8,at.getZ()+.5,6,.2,.4,.2,.02);}
        }
        if(st.clockFailures>=HINT_AFTER&&now%20==1){int[] h=hands(w,c);var at=fire(c,h[Math.min(st.clockStep,1)]);
            w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,at.getX()+.5,at.getY()+.8,at.getZ()+.5,6,.2,.4,.2,.02);}
    }
    private static void endFire(ServerWorld w,BlockPos c,State st,String why){
        for(int h:DialRules.FIRES)lit(w,fire(c,h),true);
        st.firePhase=0;st.fireIndex=0;st.markDirty();
        for(var p:w.getPlayers(p->p.squaredDistanceTo(Vec3d.ofCenter(c))<(TartarusPit.R+4)*(TartarusPit.R+4)))p.sendMessage(Text.translatable(why).formatted(Formatting.GRAY),true);
    }
    /** Whose stone, hourglass or neither a used block is: hour 0..11, 12 for the hourglass, -1 otherwise. */
    static int part(BlockPos c,BlockPos at){
        int dx=at.getX()-c.getX(),dy=at.getY()-c.getY(),dz=at.getZ()-c.getZ();
        if(dy<1||dy>9)return -1;
        int hz=TartarusPit.R-5;if(Math.abs(dx)<=2&&Math.abs(dz-hz)<=2)return 12;
        int h=DialRules.stone(dx,dz);return h>=0&&dy<=DialRules.top(h)+1?h:-1;
    }
    private static ActionResult use(PlayerEntity player,World world,Hand hand,BlockHitResult hit){
        if(world.isClient||hand!=Hand.MAIN_HAND||world.getRegistryKey()!=World.NETHER||!(player instanceof ServerPlayerEntity p))return ActionResult.PASS;
        var c=TartarusPit.center(world.getServer());if(c==null)return ActionResult.PASS;
        int part=part(c,hit.getBlockPos());if(part<0)return ActionResult.PASS;
        strike(p,(ServerWorld)world,c,part,hit.getBlockPos());return ActionResult.SUCCESS;
    }
    /** A player uses a stone (0..11) or the hourglass (12). Public for the server QA. */
    public static void strike(ServerPlayerEntity p,ServerWorld w,BlockPos c,int part,BlockPos at){
        var st=State.get(w.getServer());long now=w.getTime();
        if(part==12){
            if(st.firePhase!=0)return;
            st.fireTurn++;st.firePhase=1;st.fireIndex=0;st.fireClock=now+10;st.markDirty();
            w.playSound(null,at,SoundEvents.BLOCK_SAND_FALL,SoundCategory.BLOCKS,1.5F,.6F);w.playSound(null,at,SoundEvents.BLOCK_BELL_RESONATE,SoundCategory.BLOCKS,1F,.5F);
            return;
        }
        var stone=fire(c,part);
        w.playSound(null,stone,SoundEvents.BLOCK_BELL_USE,SoundCategory.BLOCKS,1.2F,.5F+part*.05F);
        if(st.firePhase==2&&DialRules.isFire(part)){
            int[] order=DialRules.fireOrder(seed(w,c),st.fireTurn);
            if(order[st.fireIndex]!=part){st.fireFailures++;w.playSound(null,stone,SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(),SoundCategory.BLOCKS,1.5F,.5F);
                endFire(w,c,st,st.fireFailures>=HINT_AFTER?"message.aetheria.tartarus.fire_wrong_hint":"message.aetheria.tartarus.fire_wrong");return;}
            lit(w,stone,true);st.fireIndex++;st.markDirty();
            if(st.fireIndex>=4){st.firePhase=0;st.fireIndex=0;st.fireFailures=0;st.markDirty();
                w.playSound(null,c,SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,SoundCategory.BLOCKS,1F,1F);
                reward(w,c,st.fireDone,"fire");Aetheria.LOGGER.info("[TartarusDial] fires solved on turn {}",st.fireTurn);}
            return;
        }
        if(st.firePhase!=0)return;
        int[] h=hands(w,c);
        if(part==h[st.clockStep]){
            w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,stone.getX()+.5,stone.getY()+.8,stone.getZ()+.5,20,.3,.5,.3,.03);
            if(++st.clockStep>=2){st.clockStep=0;st.clockFailures=0;st.markDirty();
                w.playSound(null,c,SoundEvents.BLOCK_BELL_RESONATE,SoundCategory.BLOCKS,2F,1.2F);
                reward(w,c,st.clockDone,"clock");Aetheria.LOGGER.info("[TartarusDial] hours solved");}
        }else{st.clockStep=0;st.clockFailures++;w.playSound(null,stone,SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(),SoundCategory.BLOCKS,1.5F,.5F);
            p.sendMessage(Text.translatable(st.clockFailures>=HINT_AFTER?"message.aetheria.tartarus.hours_wrong_hint":"message.aetheria.tartarus.hours_wrong").formatted(Formatting.GRAY),true);}
        st.markDirty();
    }
    /** Once per player and puzzle: everyone in the vault who has not had it gets a roll of the Asphodel chest, a clock and experience. */
    private static void reward(ServerWorld w,BlockPos c,Set<UUID> done,String which){
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/asphodel")));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(Vec3d.ofCenter(c))<(TartarusPit.R+4)*(TartarusPit.R+4))){
            if(!done.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.tartarus.solved_again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            var clock=new ItemStack(Items.CLOCK);if(!p.giveItemStack(clock))p.dropItem(clock,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.tartarus."+which+"_solved").formatted(Formatting.LIGHT_PURPLE),false);
        }
        State.get(w.getServer()).markDirty();
    }
    private TartarusDial(){}
}
