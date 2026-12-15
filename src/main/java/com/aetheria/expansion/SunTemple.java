package com.aetheria.expansion;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.SunPath;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.server.command.CommandManager.literal;

/**
 * F14/F10: the buried temple of the Dunas de Ossos and its puzzle, "O Caminho do Sol" ({@link SunPath}; bible in
 * docs/renascimento/PUZZLES.md; the temple from tools/generate_sun_temple.py). A hidden core under the obelisk watches
 * the hall's five campfires: lit the sun's way they open the seal of smooth red sandstone over the treasure; lit out of
 * turn they all go out. Once open it stays open.
 */
public final class SunTemple {
    public static final Block CORE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","sun_temple_core"),
        new CoreBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_SANDSTONE).strength(-1F,3600000F)));
    public static final BlockEntityType<Core> CORE_BE=Registry.register(Registries.BLOCK_ENTITY_TYPE,Identifier.of("aetheria","sun_temple_core"),
        BlockEntityType.Builder.create(Core::new,CORE).build(null));
    /** How far from the core the braziers and the seal are looked for. */
    static final int REACH=10;
    private SunTemple(){}

    public static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","sun_temple_core"),new BlockItem(CORE,new Item.Settings()));
        // QA (op): solve the nearest temple as a player would - first out of turn, then the sun's way - and say what happened.
        CommandRegistrationCallback.EVENT.register((d,r,env)->d.register(literal("suntemple").requires(s->s.hasPermissionLevel(2))
            .then(literal("qa").executes(ctx->qa(ctx.getSource().getWorld(),BlockPos.ofFloored(ctx.getSource().getPosition()))))
            .then(literal("tp").executes(ctx->{var p=ctx.getSource().getPlayerOrThrow();var c=near(p.getServerWorld(),p.getBlockPos());
                if(c==null){Aetheria.LOGGER.info("[SunTemple] no temple near {}",p.getBlockPos());return 0;}
                p.teleport(p.getServerWorld(),c.getPos().getX()+.5,c.getPos().getY()+2,c.getPos().getZ()+5.5,java.util.Set.of(),180,10);
                Aetheria.LOGGER.info("[SunTemple] core at {}",c.getPos());return 1;}))
            // QA with real players: stands one where a person could light that brazier, flint in hand, then has their client use it.
            .then(literal("stand").then(net.minecraft.server.command.CommandManager.argument("who",net.minecraft.command.argument.EntityArgumentType.player())
                .then(net.minecraft.server.command.CommandManager.argument("part",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx->stand(ctx.getSource().getPlayerOrThrow(),
                    net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx,"who"),SunPath.Part.valueOf(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"part").toUpperCase(java.util.Locale.ROOT)))))))
            .then(literal("state").executes(ctx->{var c=near(ctx.getSource().getWorld(),BlockPos.ofFloored(ctx.getSource().getPosition()));
                Aetheria.LOGGER.info("[SunTemple] state done={} wrong={} solved={}",c==null?-1:c.done(),c==null?-1:c.wrong(),c!=null&&c.solved());return 1;}))
            .then(literal("look").executes(ctx->view(ctx.getSource().getPlayerOrThrow(),false)))
            .then(literal("arch").executes(ctx->view(ctx.getSource().getPlayerOrThrow(),true)))));
    }

    /**
     * QA: from the middle of the hall, look at the treasure (the seal in front of it); or, outside, look back at the arch
     * over the stair's mouth. Both read where things are from the blocks, whichever way the temple was turned: the sign
     * by the entrance faces into the hall, so the stair climbs the other way.
     */
    private static int view(net.minecraft.server.network.ServerPlayerEntity p,boolean arch){
        var w=p.getServerWorld();var c=near(w,p.getBlockPos());if(c==null)return 0;BlockPos core=c.getPos();
        BlockPos chest=null,sign=null;
        for(BlockPos q:BlockPos.iterate(core.add(-REACH,0,-REACH),core.add(REACH,REACH,REACH))){
            var s=w.getBlockState(q);
            if(s.isOf(Blocks.CHEST))chest=q.toImmutable();
            if(s.isOf(Blocks.BIRCH_WALL_SIGN))sign=q.toImmutable();
        }
        if(arch){
            if(sign==null)return 0;var out=w.getBlockState(sign).get(net.minecraft.block.WallSignBlock.FACING).getOpposite();
            BlockPos at=core.offset(out,21+7).up(15);
            p.teleport(w,at.getX()+.5,at.getY(),at.getZ()+.5,java.util.Set.of(),out.getOpposite().asRotation(),40);
            Aetheria.LOGGER.info("[SunTemple] arch view from {} (stair climbs {})",at,out);
        }else{
            if(chest==null)return 0;double dx=chest.getX()-core.getX(),dz=chest.getZ()-core.getZ();
            // From across the hall: four blocks back from the obelisk, away from the treasure.
            double l=Math.hypot(dx,dz);float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
            p.teleport(w,core.getX()+.5-dx/l*4,core.getY()+1,core.getZ()+.5-dz/l*4,java.util.Set.of(),yaw,8);
            Aetheria.LOGGER.info("[SunTemple] looking at the treasure {} from the core {}",chest,core);
        }
        return 1;
    }

    /** QA: the first spot on a floor, with room to stand, from which the eyes reach that brazier with nothing in between. */
    private static int stand(net.minecraft.server.network.ServerPlayerEntity by,net.minecraft.server.network.ServerPlayerEntity who,SunPath.Part part){
        var w=by.getServerWorld();var c=near(w,by.getBlockPos());if(c==null){Aetheria.LOGGER.info("[SunTemple] stand=FAIL no temple");return 0;}
        for(var b:c.braziers(w)){
            if(SunPath.part(b.getX()-c.getPos().getX(),b.getY()-c.getPos().getY(),b.getZ()-c.getPos().getZ())!=part)continue;
            for(BlockPos q:BlockPos.iterateOutwards(b.down(),4,4,4)){
                if(!w.getBlockState(q.down()).isSolidBlock(w,q.down())||!w.getBlockState(q).getCollisionShape(w,q).isEmpty()||!w.getBlockState(q.up()).getCollisionShape(w,q.up()).isEmpty())continue;
                var eye=new net.minecraft.util.math.Vec3d(q.getX()+.5,q.getY()+1.62,q.getZ()+.5);
                // A person aims at whatever part of it shows: the middle, or the side turned to them.
                for(double[] o:new double[][]{{.5,.2,.5},{.95,.2,.5},{.05,.2,.5},{.5,.2,.95},{.5,.2,.05}}){
                var aim=new net.minecraft.util.math.Vec3d(b.getX()+o[0],b.getY()+o[1],b.getZ()+o[2]);
                if(eye.distanceTo(aim)>4.3)continue;
                var hit=w.raycast(new net.minecraft.world.RaycastContext(eye,aim.add(aim.subtract(eye).normalize().multiply(.3)),net.minecraft.world.RaycastContext.ShapeType.OUTLINE,net.minecraft.world.RaycastContext.FluidHandling.NONE,who));
                if(hit.getType()!=net.minecraft.util.hit.HitResult.Type.BLOCK||!hit.getBlockPos().equals(b))continue;
                double dx=aim.x-eye.x,dy=aim.y-eye.y,dz=aim.z-eye.z;
                who.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);who.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,new net.minecraft.item.ItemStack(net.minecraft.item.Items.FLINT_AND_STEEL));
                who.teleport(w,eye.x,q.getY(),eye.z,java.util.Set.of(),(float)Math.toDegrees(Math.atan2(-dx,dz)),(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))));
                Aetheria.LOGGER.info("[SunTemple] {} stands at {} for {} at {} ({} blocks)",who.getName().getString(),q.toShortString(),part,b.toShortString(),String.format(java.util.Locale.ROOT,"%.1f",eye.distanceTo(aim)));
                return 1;}
            }
        }
        Aetheria.LOGGER.info("[SunTemple] stand=FAIL nowhere to light {} from",part);return 0;
    }

    public static final class CoreBlock extends BlockWithEntity {
        public static final MapCodec<CoreBlock> CODEC=createCodec(CoreBlock::new);
        public CoreBlock(Settings s){super(s);}
        @Override protected MapCodec<? extends BlockWithEntity> getCodec(){return CODEC;}
        @Override public BlockRenderType getRenderType(BlockState s){return BlockRenderType.MODEL;}
        @Override public BlockEntity createBlockEntity(BlockPos p,BlockState s){return new Core(p,s);}
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World w,BlockState s,BlockEntityType<T> t){return w.isClient?null:validateTicker(t,CORE_BE,Core::tick);}
    }

    public static final class Core extends BlockEntity {
        private int done,wrong;private boolean solved;
        /** Found once the hall is loaded: the campfires around, and which of them burned at the last look. */
        private List<BlockPos> braziers;private boolean[] wasLit;
        public Core(BlockPos p,BlockState s){super(CORE_BE,p,s);}
        public boolean solved(){return solved;}
        public int done(){return done;}
        public int wrong(){return wrong;}

        static void tick(World world,BlockPos pos,BlockState state,Core c){
            if(!(world instanceof ServerWorld w)||w.getTime()%10!=3)return;
            c.check(w);
        }

        List<BlockPos> braziers(ServerWorld w){
            if(braziers==null){
                braziers=new ArrayList<>();
                for(BlockPos q:BlockPos.iterate(pos.add(-REACH,0,-REACH),pos.add(REACH,REACH,REACH)))if(w.getBlockState(q).isOf(Blocks.CAMPFIRE))braziers.add(q.toImmutable());
                wasLit=new boolean[braziers.size()];
                for(int i=0;i<braziers.size();i++)wasLit[i]=lit(w,braziers.get(i));
            }
            return braziers;
        }
        private static boolean lit(ServerWorld w,BlockPos p){var s=w.getBlockState(p);return s.isOf(Blocks.CAMPFIRE)&&s.get(CampfireBlock.LIT);}

        /** One look at the braziers: a newly lit one moves the sun on, or puts them all out. */
        void check(ServerWorld w){
            if(solved)return;
            var list=braziers(w);
            for(int i=0;i<list.size();i++){
                BlockPos b=list.get(i);boolean now=lit(w,b);
                if(now&&!wasLit[i]){
                    var part=SunPath.part(b.getX()-pos.getX(),b.getY()-pos.getY(),b.getZ()-pos.getZ());
                    int next=SunPath.light(done,part);
                    if(next<0){fail(w);return;}
                    done=next;wasLit[i]=true;markDirty();
                    w.playSound(null,b,SoundEvents.BLOCK_BELL_RESONATE,SoundCategory.BLOCKS,.7F,1.2F+.2F*done);
                    Aetheria.LOGGER.info("[SunTemple] {} lit right ({}) at {}",part,done,b.toShortString());
                    if(SunPath.solved(done)){open(w);return;}
                }else wasLit[i]=now;
            }
        }

        private void fail(ServerWorld w){
            wrong++;done=0;markDirty();
            for(int i=0;i<braziers.size();i++){
                BlockPos b=braziers.get(i);var s=w.getBlockState(b);
                if(s.isOf(Blocks.CAMPFIRE)&&s.get(CampfireBlock.LIT)){w.setBlockState(b,s.with(CampfireBlock.LIT,false));w.spawnParticles(ParticleTypes.LARGE_SMOKE,b.getX()+.5,b.getY()+.6,b.getZ()+.5,12,.2,.3,.2,.02);}
                wasLit[i]=false;
            }
            w.playSound(null,pos,SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.BLOCKS,1F,.6F);
            say(w,Text.translatable(wrong>=SunPath.HINT_AFTER?"message.aetheria.sun_temple.hint":"message.aetheria.sun_temple.wrong").formatted(Formatting.GOLD));
            Aetheria.LOGGER.info("[SunTemple] out of turn at {} (wrong={})",pos.toShortString(),wrong);
        }

        private void open(ServerWorld w){
            solved=true;markDirty();int opened=0;
            for(BlockPos q:BlockPos.iterate(pos.add(-REACH,0,-REACH),pos.add(REACH,REACH,REACH))){
                var s=w.getBlockState(q);if(!s.isOf(Blocks.SMOOTH_RED_SANDSTONE))continue;
                w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,s),q.getX()+.5,q.getY()+.5,q.getZ()+.5,14,.3,.3,.3,.1);
                w.setBlockState(q,Blocks.AIR.getDefaultState());opened++;
            }
            w.playSound(null,pos,SoundEvents.BLOCK_BEACON_ACTIVATE,SoundCategory.BLOCKS,1F,.8F);
            say(w,Text.translatable("message.aetheria.sun_temple.open").formatted(Formatting.YELLOW));
            Aetheria.LOGGER.info("[SunTemple] opened at {} ({} seal blocks)",pos.toShortString(),opened);
        }

        private void say(ServerWorld w,Text t){for(var p:w.getPlayers(p->p.squaredDistanceTo(pos.toCenterPos())<24*24))p.sendMessage(t,true);}

        @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.writeNbt(n,l);n.putInt("done",done);n.putInt("wrong",wrong);n.putBoolean("solved",solved);}
        @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.readNbt(n,l);done=n.getInt("done");wrong=n.getInt("wrong");solved=n.getBoolean("solved");}
    }

    static Core near(ServerWorld w,BlockPos p){
        Core best=null;double d=48*48;
        for(int x=(p.getX()>>4)-3;x<=(p.getX()>>4)+3;x++)for(int z=(p.getZ()>>4)-3;z<=(p.getZ()>>4)+3;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof Core c&&c.getPos().getSquaredDistance(p)<d){best=c;d=c.getPos().getSquaredDistance(p);}
        }
        return best;
    }

    private static boolean litPart(ServerWorld w,Core c,SunPath.Part part){
        for(var b:c.braziers(w))if(SunPath.part(b.getX()-c.getPos().getX(),b.getY()-c.getPos().getY(),b.getZ()-c.getPos().getZ())==part){
            w.setBlockState(b,w.getBlockState(b).with(CampfireBlock.LIT,true));c.check(w);return true;}
        return false;
    }

    private static int qa(ServerWorld w,BlockPos at){
        var c=near(w,at);
        if(c==null){Aetheria.LOGGER.info("[SunTemple] qa=FAIL no temple near {}",at);return 0;}
        if(c.solved()){Aetheria.LOGGER.info("[SunTemple] qa=FAIL already open");return 0;}
        int n=c.braziers(w).size();
        // Out of turn: dawn, then dusk before noon - everything goes out.
        litPart(w,c,SunPath.Part.DAWN);boolean wrongOut=litPart(w,c,SunPath.Part.DUSK)&&c.done()==0&&c.wrong()==1
            &&c.braziers(w).stream().noneMatch(b->w.getBlockState(b).get(CampfireBlock.LIT));
        // The sun's way.
        for(var part:SunPath.ORDER)litPart(w,c,part);
        boolean sealGone=true;
        for(BlockPos q:BlockPos.iterate(c.getPos().add(-REACH,0,-REACH),c.getPos().add(REACH,REACH,REACH)))if(w.getBlockState(q).isOf(Blocks.SMOOTH_RED_SANDSTONE)){sealGone=false;break;}
        boolean pass=n==5&&wrongOut&&c.solved()&&sealGone;
        Aetheria.LOGGER.info("[SunTemple] qa={} braziers={} wrongPutAllOut={} solved={} sealGone={} core={}",pass?"PASS":"FAIL",n,wrongOut,c.solved(),sealGone,c.getPos().toShortString());
        return pass?1:0;
    }

}
