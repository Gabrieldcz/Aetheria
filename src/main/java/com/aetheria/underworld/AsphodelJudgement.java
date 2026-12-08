package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.JudgementRings;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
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
 * F10, the Judgement of the Three (puzzle/JudgementRings; bible in docs/renascimento/PUZZLES.md): three rings of eight
 * stones on the floor of the Cidadela de Asfódelo, south of the revanche altar, one per judge. Each ring has a soul
 * lantern on one stone and a gold stone; the judge's seal stands at its heart, its sign saying whose ring it pushes.
 * All three lanterns on gold pay each player in the hall once; ten minutes later the rings are dealt again. Laid once
 * when the hall is built and its chunks are loaded (old worlds too). The same rings can be laid anywhere for QA.
 */
public final class AsphodelJudgement {
    public static final Block SEAL=Registry.register(Registries.BLOCK,Identifier.of("aetheria","judge_seal"),
        new JudgeSealBlock(AbstractBlock.Settings.copy(Blocks.GILDED_BLACKSTONE).strength(-1F,3600000F).luminance(s->6)));
    /** The middle ring's heart, relative to the hall's centre; the other two are 6 blocks to each side. */
    static final int ORIGIN_Z=8,SPACING=6,AGAIN=12000,NEAR=34;
    /** The ring's stones, clockwise from the north. */
    static final int[][] STONE={{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1}};
    static final String[] JUDGES={"minos","radamanto","eaco"};

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        final Map<Long,NbtCompound> rings=new HashMap<>();boolean hallLaid;
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_asphodel_judgement");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){var s=new State();s.hallLaid=n.getBoolean("hallLaid");var p=n.getCompound("rings");
            for(var k:p.getKeys())try{s.rings.put(Long.parseLong(k),p.getCompound(k));}catch(NumberFormatException ignored){}return s;}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){n.putBoolean("hallLaid",hallLaid);var p=new NbtCompound();for(var e:rings.entrySet())p.put(Long.toString(e.getKey()),e.getValue());n.put("rings",p);return n;}
        NbtCompound of(BlockPos origin){return rings.computeIfAbsent(origin.asLong(),k->new NbtCompound());}
    }

    public static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","judge_seal"),new BlockItem(SEAL,new Item.Settings()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(AsphodelJudgement::tick);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(literal("puzzleqa").then(literal("judgement")
                .then(literal("lay").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->{var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");lay(c.getSource().getWorld(),o);return say(c.getSource(),"judgement lay "+o.toShortString());})))
                .then(literal("solve").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->qa(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))))));
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}

    static BlockPos heart(BlockPos origin,int ring){return origin.add((ring-1)*SPACING,0,0);}
    static BlockPos stone(BlockPos origin,int ring,int i){return heart(origin,ring).add(STONE[i][0],0,STONE[i][1]);}
    private static long seed(ServerWorld w,BlockPos origin){return w.getServer().getOverworld().getSeed()^origin.asLong()*0x2545F4914F6CDD1DL;}
    private static JudgementRings.Deal deal(ServerWorld w,BlockPos origin){return JudgementRings.deal(seed(w,origin),State.get(w.getServer()).of(origin).getInt("turn"));}
    private static int[] lights(NbtCompound n){int[] l=n.getIntArray("lights");return l.length==JudgementRings.RINGS?l:null;}

    /** Lays (or deals again) the three rings: stones, gold, lanterns, the seals with their signs, and the verdict sign. */
    public static void lay(ServerWorld w,BlockPos origin){
        var st=State.get(w.getServer());var n=st.of(origin);var d=deal(w,origin);
        for(int r=0;r<JudgementRings.RINGS;r++){
            for(int i=0;i<JudgementRings.STONES;i++){var b=stone(origin,r,i);
                w.setBlockState(b,(i==d.target()[r]?Blocks.GOLD_BLOCK:Blocks.POLISHED_BASALT).getDefaultState(),Block.NOTIFY_ALL);
                w.setBlockState(b.up(),(i==d.start()[r]?Blocks.SOUL_LANTERN:Blocks.AIR).getDefaultState(),Block.NOTIFY_ALL);
                if(!w.getBlockState(b.up(2)).isAir())w.setBlockState(b.up(2),Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);}
            var h=heart(origin,r);
            w.setBlockState(h,Blocks.POLISHED_BLACKSTONE.getDefaultState(),Block.NOTIFY_ALL);
            w.setBlockState(h.up(),SEAL.getDefaultState(),Block.NOTIFY_ALL);
            sign(w,h.up(2),"sign.aetheria.judgement."+JUDGES[r]+".");
        }
        var verdict=origin.add(0,0,4);
        w.setBlockState(verdict,Blocks.POLISHED_BLACKSTONE.getDefaultState(),Block.NOTIFY_ALL);
        sign(w,verdict.up(),"sign.aetheria.judgement.");
        n.putIntArray("lights",d.start());n.putBoolean("solved",false);n.putInt("touches",0);st.markDirty();
        Aetheria.LOGGER.info("[Judgement] rings laid at {} lights {} gold {}",origin.toShortString(),Arrays.toString(d.start()),Arrays.toString(d.target()));
    }
    private static void sign(ServerWorld w,BlockPos at,String key){
        w.setBlockState(at,Blocks.CRIMSON_SIGN.getDefaultState().with(net.minecraft.block.SignBlock.ROTATION,0),Block.NOTIFY_ALL);
        if(w.getBlockEntity(at) instanceof net.minecraft.block.entity.SignBlockEntity s){
            var text=new net.minecraft.block.entity.SignText();
            for(int i=0;i<4;i++)text=text.withMessage(i,Text.translatable(key+(i+1)));
            s.setText(text.withColor(net.minecraft.util.DyeColor.LIGHT_BLUE).withGlowing(true),true);w.updateListeners(at,s.getCachedState(),s.getCachedState(),3);}
    }
    /** The rings a seal belongs to, and which judge it is. */
    private static BlockPos originOf(ServerWorld w,BlockPos seal){
        for(long k:State.get(w.getServer()).rings.keySet()){var o=BlockPos.fromLong(k);
            for(int r=0;r<JudgementRings.RINGS;r++)if(heart(o,r).up().equals(seal))return o;}
        return null;
    }
    static void touched(ServerWorld w,BlockPos seal,PlayerEntity by){
        var o=originOf(w,seal);if(o==null)return;var st=State.get(w.getServer());var n=st.of(o);
        if(n.getBoolean("solved")){by.sendMessage(Text.translatable("message.aetheria.judgement.closed").formatted(Formatting.GRAY),true);return;}
        int ring=(seal.getX()-o.getX())/SPACING+1;int[] l=lights(n);if(l==null)return;
        int[] next=JudgementRings.touch(l,ring);
        for(int r=0;r<JudgementRings.RINGS;r++)if(next[r]!=l[r]){
            w.setBlockState(stone(o,r,l[r]).up(),Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);
            var to=stone(o,r,next[r]).up();w.setBlockState(to,Blocks.SOUL_LANTERN.getDefaultState(),Block.NOTIFY_ALL);
            w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,to.getX()+.5,to.getY()+.4,to.getZ()+.5,5,.15,.15,.15,.01);}
        w.playSound(null,seal,SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE,SoundCategory.BLOCKS,.6F,.7F+ring*.2F);
        n.putIntArray("lights",next);n.putInt("touches",n.getInt("touches")+1);st.markDirty();
        if(!JudgementRings.solved(next,deal(w,o).target()))return;
        // The verdict: soul fire rises from the three gold stones and the hall pays its witnesses.
        n.putBoolean("solved",true);n.putLong("againAt",w.getTime()+AGAIN);st.markDirty();
        for(int r=0;r<JudgementRings.RINGS;r++){var g=stone(o,r,next[r]);w.spawnParticles(ParticleTypes.SOUL,g.getX()+.5,g.getY()+1.5,g.getZ()+.5,20,.2,.6,.2,.02);}
        w.playSound(null,o,SoundEvents.BLOCK_BELL_RESONATE,SoundCategory.BLOCKS,1.2F,.6F);
        var paid=new HashSet<String>();for(var v:n.getList("paid",8))paid.add(v.asString());
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/asphodel")));
        var center=Vec3d.ofCenter(o);
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(center)<NEAR*NEAR)){
            if(!paid.add(p.getUuidAsString())){p.sendMessage(Text.translatable("message.aetheria.judgement.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.judgement.solved").formatted(Formatting.AQUA),false);
        }
        var list=new NbtList();for(var id:paid)list.add(NbtString.of(id));n.put("paid",list);st.markDirty();
        Aetheria.LOGGER.info("[Judgement] verdict at {} after {} touches",o.toShortString(),n.getInt("touches"));
    }
    private static void tick(MinecraftServer s){
        if(s.getTicks()%40!=23)return;
        var st=State.get(s);
        var hall=AsphodelCitadel.center(s);var nether=AsphodelCitadel.nether(s);
        if(!st.hallLaid&&hall!=null&&nether!=null){var o=hall.add(0,0,ORIGIN_Z);
            if(nether.isChunkLoaded((o.getX()-SPACING-1)>>4,(o.getZ()-1)>>4)&&nether.isChunkLoaded((o.getX()+SPACING+1)>>4,(o.getZ()+5)>>4)){lay(nether,o);st.hallLaid=true;st.markDirty();}}
        for(var e:new ArrayList<>(st.rings.entrySet())){var n=e.getValue();var o=BlockPos.fromLong(e.getKey());
            for(var w:s.getWorlds()){if(!w.isChunkLoaded(o.getX()>>4,o.getZ()>>4)||!w.getBlockState(o.up()).isOf(SEAL))continue;
                if(n.getBoolean("solved")&&w.getTime()>=n.getLong("againAt")){n.putInt("turn",n.getInt("turn")+1);st.markDirty();lay(w,o);}
                else if(!n.getBoolean("solved")&&n.getInt("touches")>=JudgementRings.HINT_AFTER){int[] l=lights(n);if(l==null)continue;
                    int h=JudgementRings.hint(l,deal(w,o).target());
                    if(h>=0){var b=heart(o,h).up();w.spawnParticles(ParticleTypes.GLOW,b.getX()+.5,b.getY()+1.1,b.getZ()+.5,8,.3,.2,.3,0);}}
            }}
    }
    /**
     * QA: reads the rings like a player (where each lantern stands, which stone is gold), works out the touches from the
     * signs' rule, touches each seal by using it as a player would; checks the verdict and that the seals then close.
     */
    private static int qa(ServerCommandSource src,BlockPos origin){
        var w=src.getWorld();int[] light=new int[3],gold=new int[3];
        for(int r=0;r<3;r++){light[r]=gold[r]=-1;
            if(!w.getBlockState(heart(origin,r).up()).isOf(SEAL))return say(src,"judgement=FAIL no seal for ring "+r);
            for(int i=0;i<8;i++){var b=stone(origin,r,i);if(w.getBlockState(b.up()).isOf(Blocks.SOUL_LANTERN))light[r]=i;if(w.getBlockState(b).isOf(Blocks.GOLD_BLOCK))gold[r]=i;}
            if(light[r]<0||gold[r]<0)return say(src,"judgement=FAIL ring "+r+" light="+light[r]+" gold="+gold[r]);}
        int[] plan=JudgementRings.solve(light,gold);
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);int touches=0;
        for(int r=0;r<3;r++)for(int k=0;k<plan[r];k++){var b=heart(origin,r).up();
            w.getBlockState(b).onUse(w,fake,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(b),net.minecraft.util.math.Direction.SOUTH,b,false));touches++;}
        var n=State.get(w.getServer()).of(origin);boolean solved=n.getBoolean("solved");
        int onGold=0;for(int r=0;r<3;r++)if(w.getBlockState(stone(origin,r,gold[r]).up()).isOf(Blocks.SOUL_LANTERN))onGold++;
        var b=heart(origin,0).up();int[] before=lights(n);
        w.getBlockState(b).onUse(w,fake,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(b),net.minecraft.util.math.Direction.SOUTH,b,false));
        boolean closed=Arrays.equals(before,lights(n));
        if(!solved||onGold!=3||!closed)return say(src,"judgement=FAIL solved="+solved+" onGold="+onGold+" closed="+closed);
        return say(src,"judgement=PASS light="+Arrays.toString(light)+" gold="+Arrays.toString(gold)+" touches="+touches+" plan="+Arrays.toString(plan));
    }
    private AsphodelJudgement(){}
}
