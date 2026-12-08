package com.aetheria.lair;

import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.*;

/**
 * F10, the Eyes of the Serpent (bible: docs/renascimento/PUZZLES.md). Three closed eyes are set in the back walls of
 * dead ends of the Naja's labyrinth (tools/generate_lairs.py, four maze layouts). Opening all three wakes the heart:
 * everyone inside the maze who has not had it gets a roll of the hidden cache and experience. Closed eyes breathe green
 * spores that rise over the walls, so they can be sought from afar; open ones glow gold. Ten minutes after the eyes are
 * all open they close again for whoever comes next. The maze is found from its named chest (LabyrinthLock), so this
 * works in any rotation and in any of the four layouts.
 */
public final class LabyrinthEyes {
    public static final BooleanProperty OPEN=BooleanProperty.of("open");
    static final int AGAIN=12000;

    public static final class EyeBlock extends HorizontalFacingBlock {
        public static final MapCodec<EyeBlock> CODEC=createCodec(EyeBlock::new);
        public EyeBlock(Settings s){super(s);setDefaultState(getDefaultState().with(FACING,Direction.NORTH).with(OPEN,false));}
        @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec(){return CODEC;}
        @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(FACING,OPEN);}
        @Override public BlockState getPlacementState(ItemPlacementContext c){return getDefaultState().with(FACING,c.getHorizontalPlayerFacing().getOpposite());}
        @Override protected BlockState rotate(BlockState s,BlockRotation r){return s.with(FACING,r.rotate(s.get(FACING)));}
        @Override protected BlockState mirror(BlockState s,BlockMirror m){return s.rotate(m.getRotation(s.get(FACING)));}
        @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){
            if(p instanceof ServerPlayerEntity sp&&!state.get(OPEN))open(sp.getServerWorld(),pos,sp);
            return ActionResult.SUCCESS;
        }
        @Override public void randomDisplayTick(BlockState state,World w,BlockPos pos,Random r){
            if(state.get(OPEN)||r.nextInt(3)!=0)return;
            var f=state.get(FACING);
            w.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,pos.getX()+.5+f.getOffsetX()*.6,pos.getY()+.5,pos.getZ()+.5+f.getOffsetZ()*.6,0,.04,0);
            if(r.nextInt(4)==0)w.addParticle(ParticleTypes.GLOW,pos.getX()+.5+f.getOffsetX()*.6,pos.getY()+.7,pos.getZ()+.5+f.getOffsetZ()*.6,0,.25,0);
        }
    }

    public static final Block EYE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","serpent_eye"),
        new EyeBlock(AbstractBlock.Settings.copy(Blocks.MOSSY_STONE_BRICKS).strength(-1F,3600000F).luminance(s->s.get(OPEN)?13:6)));

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        final Map<Long,Set<UUID>> rewarded=new HashMap<>();final Map<Long,Long> closeAt=new HashMap<>();
        static State get(ServerWorld w){return w.getPersistentStateManager().getOrCreate(TYPE,"aetheria_serpent_eyes");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){
            var s=new State();var mazes=n.getCompound("mazes");
            for(var k:mazes.getKeys()){long key;try{key=Long.parseLong(k);}catch(NumberFormatException e){continue;}
                var m=mazes.getCompound(k);var set=new HashSet<UUID>();
                for(var v:m.getList("rewarded",8))try{set.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
                s.rewarded.put(key,set);if(m.contains("closeAt"))s.closeAt.put(key,m.getLong("closeAt"));}
            return s;
        }
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
            var mazes=new NbtCompound();var keys=new HashSet<Long>(rewarded.keySet());keys.addAll(closeAt.keySet());
            for(long key:keys){var m=new NbtCompound();var a=new NbtList();for(var id:rewarded.getOrDefault(key,Set.of()))a.add(NbtString.of(id.toString()));
                m.put("rewarded",a);if(closeAt.containsKey(key))m.putLong("closeAt",closeAt.get(key));mazes.put(Long.toString(key),m);}
            n.put("mazes",mazes);return n;
        }
    }

    static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","serpent_eye"),new BlockItem(EYE,new Item.Settings()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->{if(s.getTicks()%200==37)closeDue(s.getOverworld());});
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("eyes")
                .then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->qa(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos"))))))));
    }
    /**
     * QA: finds the maze around a position, checks it holds three closed eyes, each facing an open corridor with stone
     * behind it, opens them one by one and checks the heart answers only after the third and the eyes close again.
     */
    private static int qa(net.minecraft.server.command.ServerCommandSource src,BlockPos pos){
        var w=src.getWorld();var m=LabyrinthLock.mazeAround(w,pos);
        String out;
        if(m==null)out="eyes=FAIL no maze";
        else{
            var all=eyes(w,m.box());var problem=new StringBuilder();
            if(all.size()!=3)problem.append(" count=").append(all.size());
            for(var p:all){var st=w.getBlockState(p);var f=st.get(HorizontalFacingBlock.FACING);
                if(st.get(OPEN))problem.append(" open@").append(p.toShortString());
                if(!w.getBlockState(p.offset(f)).isAir()&&!w.getBlockState(p.offset(f)).isOf(Blocks.VINE))problem.append(" blocked@").append(p.toShortString());
                if(w.getBlockState(p.offset(f.getOpposite())).isAir())problem.append(" hollow@").append(p.toShortString());}
            var st=State.get(w);boolean early=false;
            for(int i=0;i<all.size();i++){open(w,all.get(i),null);if(i<all.size()-1&&st.closeAt.containsKey(m.key()))early=true;}
            boolean woke=st.closeAt.containsKey(m.key());
            st.closeAt.put(m.key(),w.getTime()-1);closeDue(w);
            boolean shut=eyes(w,m.box()).stream().noneMatch(p->w.getBlockState(p).get(OPEN));
            if(early)problem.append(" woke-early");if(!woke)problem.append(" never-woke");if(!shut)problem.append(" stayed-open");
            out="eyes="+(problem.length()==0?"PASS":"FAIL"+problem)+" count="+all.size()+" maze="+BlockPos.fromLong(m.key()).toShortString()+" at="+all.stream().map(BlockPos::toShortString).toList();
        }
        com.aetheria.Aetheria.LOGGER.info("[PuzzleQA] {}",out);String fin=out;src.sendFeedback(()->Text.literal(fin),false);return out.startsWith("eyes=PASS")?1:0;
    }
    /** Every serpent eye inside a maze's box. */
    static List<BlockPos> eyes(ServerWorld w,BlockBox b){
        var out=new ArrayList<BlockPos>();var cur=new BlockPos.Mutable();
        for(int x=b.getMinX();x<=b.getMaxX();x++)for(int z=b.getMinZ();z<=b.getMaxZ();z++)for(int y=b.getMinY()+2;y<=b.getMinY()+6;y++){
            cur.set(x,y,z);if(w.getBlockState(cur).isOf(EYE))out.add(cur.toImmutable());}
        return out;
    }
    static void open(ServerWorld w,BlockPos at,ServerPlayerEntity by){
        var m=LabyrinthLock.mazeAround(w,at);if(m==null)return;
        w.setBlockState(at,w.getBlockState(at).with(OPEN,true),Block.NOTIFY_ALL);
        w.playSound(null,at,SoundEvents.ENTITY_EVOKER_FANGS_ATTACK,SoundCategory.BLOCKS,1F,.6F);
        w.playSound(null,at,SoundEvents.BLOCK_END_PORTAL_FRAME_FILL,SoundCategory.BLOCKS,1.2F,.7F);
        var all=eyes(w,m.box());long open=all.stream().filter(p->w.getBlockState(p).get(OPEN)).count();
        com.aetheria.Aetheria.LOGGER.info("[SerpentEyes] eye {} opened, {}/{} in maze {}",at.toShortString(),open,all.size(),BlockPos.fromLong(m.key()).toShortString());
        for(var p:w.getPlayers(q->m.within(q.getBlockPos())))p.sendMessage(Text.translatable("message.aetheria.serpent_eye.opened",open,all.size()).formatted(Formatting.DARK_GREEN),true);
        if(open<all.size()||all.isEmpty())return;
        // All open: the heart answers.
        var st=State.get(w);var done=st.rewarded.computeIfAbsent(m.key(),k->new HashSet<>());st.closeAt.put(m.key(),w.getTime()+AGAIN);st.markDirty();
        var h=m.heart();w.playSound(null,h,SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE,SoundCategory.BLOCKS,1.5F,1.4F);
        w.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING,h.getX()+.5,h.getY()+1.5,h.getZ()+.5,80,1.5,1.5,1.5,.3);
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/hidden_cache")));
        var near=new ArrayList<ServerPlayerEntity>(w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&m.within(q.getBlockPos())));
        if(by!=null&&!near.contains(by)&&!(by instanceof net.fabricmc.fabric.api.entity.FakePlayer))near.add(by);
        for(var p:near){
            if(!done.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.serpent_eye.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.serpent_eye.solved").formatted(Formatting.GOLD),false);
        }
        st.markDirty();
        com.aetheria.Aetheria.LOGGER.info("[SerpentEyes] all {} eyes open in maze {}",all.size(),BlockPos.fromLong(m.key()).toShortString());
    }
    /** Mazes whose eyes have been open long enough close them again, once their area is loaded. */
    private static void closeDue(ServerWorld w){
        var st=State.get(w);if(st.closeAt.isEmpty())return;
        for(var it=st.closeAt.entrySet().iterator();it.hasNext();){var e=it.next();if(w.getTime()<e.getValue())continue;
            var m=LabyrinthLock.mazeOf(w,e.getKey());if(m==null)continue;
            for(var p:eyes(w,m.box()))w.setBlockState(p,w.getBlockState(p).with(OPEN,false),Block.NOTIFY_ALL);
            it.remove();st.markDirty();}
    }
    private LabyrinthEyes(){}
}
