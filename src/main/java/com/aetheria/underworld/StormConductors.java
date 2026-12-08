package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.StormGrid;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BulbBlock;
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

/**
 * F10, the Storm Conductors (puzzle/StormGrid; bible in docs/renascimento/PUZZLES.md): a 5x5 plate of copper pieces on
 * Olympus's summit, between the northern lightning mast and Zeus's temple. A small rod marks where the storm comes in
 * (north of the top row), a copper bulb where it must come out (south of the bottom row). Turning pieces until a chain
 * joins them strikes the rod, lights the chain and the bulb, and pays each player on the plate once; ten minutes later
 * the plate is dealt again. The plate is laid once on a raised summit (new and old worlds alike, when its chunks are
 * loaded). The same plate can be laid anywhere for QA.
 */
public final class StormConductors {
    public static final Block PIECE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","storm_conductor"),
        new StormConductorBlock(AbstractBlock.Settings.copy(Blocks.CUT_COPPER).strength(-1F,3600000F).luminance(s->s.get(StormConductorBlock.LIT)?10:0)));
    /** The plate's north-west cell, relative to the summit: two rows of grass in front of the northern mast at z -31. */
    static final int X0=-2,Z0=-28,AGAIN=12000,NEAR=12;

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        /** Plates by their north-west cell: turn, solved, when to deal again, who was paid, turns made. */
        final Map<Long,NbtCompound> plates=new HashMap<>();boolean summitLaid;
        static State get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_storm_conductors");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){var s=new State();s.summitLaid=n.getBoolean("summitLaid");var p=n.getCompound("plates");
            for(var k:p.getKeys())try{s.plates.put(Long.parseLong(k),p.getCompound(k));}catch(NumberFormatException ignored){}return s;}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){n.putBoolean("summitLaid",summitLaid);var p=new NbtCompound();for(var e:plates.entrySet())p.put(Long.toString(e.getKey()),e.getValue());n.put("plates",p);return n;}
        NbtCompound plate(BlockPos origin){return plates.computeIfAbsent(origin.asLong(),k->new NbtCompound());}
    }

    public static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","storm_conductor"),new BlockItem(PIECE,new Item.Settings()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(StormConductors::tick);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("storm")
                .then(net.minecraft.server.command.CommandManager.literal("lay").then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->{var w=c.getSource().getWorld();var o=net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos");lay(w,o);return say(c.getSource(),"storm lay "+o.toShortString());})))
                .then(net.minecraft.server.command.CommandManager.literal("solve").then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->qa(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))))));
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}

    static BlockPos cell(BlockPos origin,int i){return origin.add(i%StormGrid.SIZE,0,i/StormGrid.SIZE);}
    static BlockPos entry(BlockPos origin,int col){return origin.add(col,0,-1);}
    static BlockPos exit(BlockPos origin,int col){return origin.add(col,0,StormGrid.SIZE);}
    private static long seed(ServerWorld w,BlockPos origin){return w.getServer().getOverworld().getSeed()^origin.asLong()*0x3C6EF372FE94F82BL;}
    private static StormGrid.Layout layout(ServerWorld w,BlockPos origin){return StormGrid.layout(seed(w,origin),State.get(w.getServer()).plate(origin).getInt("turn"));}

    /** Lays (or deals again) the plate: pieces turned at random, the entry rod and the exit bulb, a sign to the west. */
    public static void lay(ServerWorld w,BlockPos origin){
        var st=State.get(w.getServer());var plate=st.plate(origin);var l=layout(w,origin);
        for(int i=0;i<StormGrid.CELLS;i++){var b=cell(origin,i);
            w.setBlockState(b,PIECE.getDefaultState().with(StormConductorBlock.SHAPE,l.shape()[i]).with(StormConductorBlock.TURN,l.start()[i]),Block.NOTIFY_ALL);
            for(int y=1;y<=2;y++)if(!w.getBlockState(b.up(y)).isAir())w.setBlockState(b.up(y),Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);}
        for(int c=0;c<StormGrid.SIZE;c++){
            var in=entry(origin,c);var out=exit(origin,c);
            w.setBlockState(in,(c==l.entry()?Blocks.CUT_COPPER:Blocks.CALCITE).getDefaultState(),Block.NOTIFY_ALL);
            w.setBlockState(in.up(),(c==l.entry()?Blocks.LIGHTNING_ROD:Blocks.AIR).getDefaultState(),Block.NOTIFY_ALL);
            w.setBlockState(out,(c==l.exit()?Blocks.WAXED_COPPER_BULB.getDefaultState().with(BulbBlock.LIT,false):Blocks.CALCITE.getDefaultState()),Block.NOTIFY_ALL);
            if(!w.getBlockState(out.up()).isAir())w.setBlockState(out.up(),Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);
        }
        var sign=origin.add(-2,1,2);
        w.setBlockState(sign.down(),Blocks.CALCITE.getDefaultState(),Block.NOTIFY_ALL);
        w.setBlockState(sign,Blocks.BIRCH_SIGN.getDefaultState().with(net.minecraft.block.SignBlock.ROTATION,0),Block.NOTIFY_ALL);
        if(w.getBlockEntity(sign) instanceof net.minecraft.block.entity.SignBlockEntity s){
            var text=new net.minecraft.block.entity.SignText();
            for(int i=0;i<4;i++)text=text.withMessage(i,Text.translatable("sign.aetheria.storm_conductors."+(i+1)));
            s.setText(text.withColor(net.minecraft.util.DyeColor.BLUE),true);w.updateListeners(sign,s.getCachedState(),s.getCachedState(),3);}
        plate.putBoolean("solved",false);plate.putInt("turns",0);st.markDirty();
        Aetheria.LOGGER.info("[Storm] plate laid at {} entry {} exit {}",origin.toShortString(),l.entry(),l.exit());
    }
    /** The plate a piece belongs to (its north-west cell), from the plates this world knows. */
    static BlockPos plateOf(ServerWorld w,BlockPos piece){
        for(long k:State.get(w.getServer()).plates.keySet()){var o=BlockPos.fromLong(k);
            int dx=piece.getX()-o.getX(),dz=piece.getZ()-o.getZ();
            if(piece.getY()==o.getY()&&dx>=0&&dz>=0&&dx<StormGrid.SIZE&&dz<StormGrid.SIZE)return o;}
        return null;
    }
    /** A solved plate stays as it is until it is dealt again. */
    static boolean locked(ServerWorld w,BlockPos piece){var o=plateOf(w,piece);return o!=null&&State.get(w.getServer()).plate(o).getBoolean("solved");}
    static void turned(ServerWorld w,BlockPos piece,PlayerEntity by){
        var o=plateOf(w,piece);if(o==null)return;var st=State.get(w.getServer());var plate=st.plate(o);
        plate.putInt("turns",plate.getInt("turns")+1);st.markDirty();
        var l=layout(w,o);int[] shape=new int[StormGrid.CELLS],rot=new int[StormGrid.CELLS];
        for(int i=0;i<StormGrid.CELLS;i++){var s=w.getBlockState(cell(o,i));if(!s.isOf(PIECE))return;shape[i]=s.get(StormConductorBlock.SHAPE);rot[i]=s.get(StormConductorBlock.TURN);}
        if(!StormGrid.connected(shape,rot,l.entry(),l.exit()))return;
        // Joined: the storm comes down the rod, runs the chain and lights the bulb.
        plate.putBoolean("solved",true);plate.putLong("againAt",w.getTime()+AGAIN);st.markDirty();
        var rod=entry(o,l.entry()).up();
        var bolt=net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(w);if(bolt!=null){bolt.refreshPositionAfterTeleport(Vec3d.ofBottomCenter(rod.up()));bolt.setCosmetic(true);w.spawnEntity(bolt);}
        int cellAt=l.entry(),in=StormGrid.N;
        for(int guard=0;guard<StormGrid.CELLS;guard++){var b=cell(o,cellAt);w.setBlockState(b,w.getBlockState(b).with(StormConductorBlock.LIT,true),Block.NOTIFY_ALL);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK,b.getX()+.5,b.getY()+1.1,b.getZ()+.5,6,.3,.1,.3,.05);
            int out=StormGrid.sides(shape[cellAt],rot[cellAt])&~in;if(cellAt==(StormGrid.SIZE-1)*StormGrid.SIZE+l.exit()&&out==StormGrid.S)break;
            int x=cellAt%StormGrid.SIZE+(out==StormGrid.E?1:out==StormGrid.W?-1:0),z=cellAt/StormGrid.SIZE+(out==StormGrid.S?1:out==StormGrid.N?-1:0);
            cellAt=z*StormGrid.SIZE+x;in=out==StormGrid.N?StormGrid.S:out==StormGrid.S?StormGrid.N:out==StormGrid.E?StormGrid.W:StormGrid.E;}
        var bulb=exit(o,l.exit());w.setBlockState(bulb,Blocks.WAXED_COPPER_BULB.getDefaultState().with(BulbBlock.LIT,true),Block.NOTIFY_ALL);
        w.playSound(null,bulb,SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,SoundCategory.WEATHER,1.2F,1.4F);
        var paid=new HashSet<String>();for(var v:plate.getList("paid",8))paid.add(v.asString());
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/realm_cache")));
        var center=Vec3d.ofCenter(o.add(2,0,2));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(center)<NEAR*NEAR)){
            if(!paid.add(p.getUuidAsString())){p.sendMessage(Text.translatable("message.aetheria.storm_conductors.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.storm_conductors.solved").formatted(Formatting.GOLD),false);
        }
        var list=new NbtList();for(var id:paid)list.add(NbtString.of(id));plate.put("paid",list);st.markDirty();
        Aetheria.LOGGER.info("[Storm] plate at {} joined after {} turns",o.toShortString(),plate.getInt("turns"));
    }
    private static void tick(MinecraftServer s){
        if(s.getTicks()%40!=17)return;
        var st=State.get(s);
        // The summit's plate, laid once the summit is raised and its chunks are loaded (old worlds too).
        var sky=OlympusSky.world(s);
        if(!st.summitLaid&&sky!=null&&OlympusSky.ready(s)){var o=OlympusSky.SUMMIT.add(X0,0,Z0);
            if(sky.isChunkLoaded(o.getX()>>4,(o.getZ()-2)>>4)&&sky.isChunkLoaded((o.getX()+StormGrid.SIZE)>>4,(o.getZ()+StormGrid.SIZE)>>4)){lay(sky,o);st.summitLaid=true;st.markDirty();}}
        for(var e:new ArrayList<>(st.plates.entrySet())){var plate=e.getValue();var o=BlockPos.fromLong(e.getKey());
            for(var w:s.getWorlds()){if(!w.isChunkLoaded(o.getX()>>4,o.getZ()>>4)||!w.getBlockState(o).isOf(PIECE))continue;
                if(plate.getBoolean("solved")&&w.getTime()>=plate.getLong("againAt")){plate.putInt("turn",plate.getInt("turn")+1);st.markDirty();lay(w,o);}
                else if(!plate.getBoolean("solved")&&plate.getInt("turns")>=StormGrid.HINT_AFTER){
                    int[] shape=new int[StormGrid.CELLS],rot=new int[StormGrid.CELLS];boolean ok=true;
                    for(int i=0;i<StormGrid.CELLS;i++){var b=w.getBlockState(cell(o,i));if(!b.isOf(PIECE)){ok=false;break;}shape[i]=b.get(StormConductorBlock.SHAPE);rot[i]=b.get(StormConductorBlock.TURN);}
                    var l=layout(w,o);int h=ok?StormGrid.hint(shape,rot,l.entry(),l.exit()):-1;
                    if(h>=0){var b=cell(o,h);w.spawnParticles(ParticleTypes.GLOW,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,8,.25,.2,.25,0);}
                }
            }}
    }
    /**
     * QA: reads the plate like a player (shapes, turns, the rod, the bulb), works out a chain from what it sees, and turns
     * each piece by using it as a player would; checks the bulb lights and the plate locks.
     */
    private static int qa(ServerCommandSource src,BlockPos origin){
        var w=src.getWorld();int[] shape=new int[StormGrid.CELLS],rot=new int[StormGrid.CELLS];
        for(int i=0;i<StormGrid.CELLS;i++){var b=w.getBlockState(cell(origin,i));if(!b.isOf(PIECE))return say(src,"storm=FAIL no piece at "+cell(origin,i).toShortString());shape[i]=b.get(StormConductorBlock.SHAPE);rot[i]=b.get(StormConductorBlock.TURN);}
        int in=-1,out=-1;for(int c=0;c<StormGrid.SIZE;c++){if(w.getBlockState(entry(origin,c).up()).isOf(Blocks.LIGHTNING_ROD))in=c;if(w.getBlockState(exit(origin,c)).isOf(Blocks.WAXED_COPPER_BULB))out=c;}
        if(in<0||out<0)return say(src,"storm=FAIL rod or bulb missing ("+in+","+out+")");
        if(StormGrid.connected(shape,rot,in,out))return say(src,"storm=FAIL starts joined");
        int[] plan=StormGrid.solve(shape,rot,in,out);if(plan==null)return say(src,"storm=FAIL no way from what is shown");
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);int turns=0;
        for(int i=0;i<StormGrid.CELLS;i++)for(int k=0;k<((plan[i]-rot[i])&3);k++){var b=cell(origin,i);
            w.getBlockState(b).onUse(w,fake,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(b),net.minecraft.util.math.Direction.UP,b,false));turns++;}
        boolean lit=w.getBlockState(exit(origin,out)).get(BulbBlock.LIT),solved=State.get(w.getServer()).plate(origin).getBoolean("solved");
        var b0=cell(origin,0);var before=w.getBlockState(b0);
        before.onUse(w,fake,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(b0),net.minecraft.util.math.Direction.UP,b0,false));
        boolean locked=w.getBlockState(b0).get(StormConductorBlock.TURN)==before.get(StormConductorBlock.TURN);
        if(!lit||!solved||!locked)return say(src,"storm=FAIL lit="+lit+" solved="+solved+" locked="+locked);
        return say(src,"storm=PASS entry="+in+" exit="+out+" turns="+turns+" origin="+origin.toShortString());
    }
    private StormConductors(){}
}
