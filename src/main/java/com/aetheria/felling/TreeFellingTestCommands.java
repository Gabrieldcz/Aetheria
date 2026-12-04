package com.aetheria.felling;

import com.aetheria.Aetheria;
import com.mojang.brigadier.arguments.BoolArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameMode;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * QA de derrubada só para desenvolvimento. {@code /treeqa build} monta, a leste do jogador, um carvalho natural, um segundo carvalho (para ser
 * cortado agachado), um carvalho-escuro 2x2, uma parede de cabana de troncos com folhas do jogador e uma árvore de Wildwood (copa persistente), e
 * entrega um machado de ferro novo. {@code /treeqa break x y z sneak} quebra um bloco pelo caminho real do sobrevivência;
 * {@code /treeqa run} monta, corta cada toco e confere sozinho 10 segundos depois; {@code /treeqa check} registra
 * linhas "[TreeQA] PASS/FAIL ...".
 */
public final class TreeFellingTestCommands {
    private record Site(BlockPos base,Block log,int logs,Box box){}
    private static final Map<String,Site> SITES=new LinkedHashMap<>();
    private static ItemStack axe=ItemStack.EMPTY;private static ServerWorld world;private static int checkIn=-1;

    public static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("treeqa").requires(s->s.hasPermissionLevel(2))
            .then(CommandManager.literal("build").executes(c->build(c.getSource().getPlayerOrThrow())?1:0))
            .then(CommandManager.literal("check").executes(c->check()))
            // Uma árvore do mundo gerado: o tronco natural mais próximo é cortado na base, e todos os troncos dela devem ter sumido 10 s depois.
            .then(CommandManager.literal("natural").executes(c->natural(c.getSource().getPlayerOrThrow())?1:0))
            .then(CommandManager.literal("run").executes(c->{var p=c.getSource().getPlayerOrThrow();if(!build(p))return 0;cut(p);checkIn=200;return 1;}))
            .then(CommandManager.literal("break").then(CommandManager.argument("pos",BlockPosArgumentType.blockPos()).then(CommandManager.argument("sneak",BoolArgumentType.bool())
                .executes(c->breakAt(c.getSource().getPlayerOrThrow(),BlockPosArgumentType.getBlockPos(c,"pos"),BoolArgumentType.getBool(c,"sneak"))?1:0))))));
        ServerTickEvents.END_SERVER_TICK.register(s->{if(checkIn>0&&--checkIn==0)check();if(naturalCheckIn>0&&--naturalCheckIn==0)naturalCheck();});
    }

    private static java.util.Set<BlockPos> naturalLogs=java.util.Set.of();private static int naturalCheckIn=-1;
    private static boolean natural(ServerPlayerEntity p){
        var w=p.getServerWorld();world=w;BlockPos base=null;double best=Double.MAX_VALUE;
        for(var at:BlockPos.iterate(p.getBlockPos().add(-40,-20,-40),p.getBlockPos().add(40,20,40))){
            var st=w.getBlockState(at);if(!st.isIn(BlockTags.LOGS)||!w.getBlockState(at.down()).isIn(BlockTags.DIRT))continue;
            int leaves=0;for(var q:BlockPos.iterate(at.add(-3,2,-3),at.add(3,12,3))){var l=w.getBlockState(q);if(l.getBlock() instanceof LeavesBlock&&!l.get(LeavesBlock.PERSISTENT))leaves++;}
            if(leaves<8)continue;double d=at.getSquaredDistance(p.getPos());if(d<best){best=d;base=at.toImmutable();}
        }
        if(base==null){Aetheria.LOGGER.error("[TreeQA] FAIL natural no generated tree within 40 blocks");return false;}
        var log=w.getBlockState(base).getBlock();var seen=new java.util.HashSet<BlockPos>();var queue=new java.util.ArrayDeque<BlockPos>();queue.add(base);seen.add(base);
        while(!queue.isEmpty()&&seen.size()<512){var at=queue.poll();for(int dx=-1;dx<=1;dx++)for(int dy=0;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){var n=at.add(dx,dy,dz);
            if(n.getY()>=base.getY()&&!seen.contains(n)&&w.getBlockState(n).isOf(log)&&Math.abs(n.getX()-base.getX())<=8&&Math.abs(n.getZ()-base.getZ())<=8){seen.add(n);queue.add(n);}}}
        naturalLogs=seen;
        p.changeGameMode(GameMode.SURVIVAL);axe=new ItemStack(Items.IRON_AXE);p.getInventory().setStack(p.getInventory().selectedSlot,axe);
        Aetheria.LOGGER.info("[TreeQA] natural tree {} at {} with {} logs",net.minecraft.registry.Registries.BLOCK.getId(log),base.toShortString(),seen.size());
        boolean broke=breakAt(p,base,false);naturalCheckIn=200;return broke;
    }
    private static void naturalCheck(){
        int left=0;for(var at:naturalLogs)if(world.getBlockState(at).isIn(BlockTags.LOGS))left++;
        if(left==0&&naturalLogs.size()>1)Aetheria.LOGGER.info("[TreeQA] PASS natural tree fell whole ({} logs)",naturalLogs.size());
        else Aetheria.LOGGER.error("[TreeQA] FAIL natural tree: {} of {} logs still standing",left,naturalLogs.size());
    }
    private static boolean build(ServerPlayerEntity p){
        var w=p.getServerWorld();world=w;SITES.clear();
        var o=p.getBlockPos();int x0=o.getX()+6,x1=o.getX()+62,z0=o.getZ()-12,z1=o.getZ()+12,y=o.getY();
        for(var at:BlockPos.iterate(x0,y-2,z0,x1,y+40,z1))w.setBlockState(at,at.getY()==y-1?Blocks.GRASS_BLOCK.getDefaultState():at.getY()<y?Blocks.DIRT.getDefaultState():Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        for(var item:w.getEntitiesByClass(ItemEntity.class,new Box(x0,y-2,z0,x1+1,y+41,z1+1),i->true))item.discard();
        w.getGameRules().get(TreeFelling.ENABLED).set(true,w.getServer());
        var features=w.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE);var gen=w.getChunkManager().getChunkGenerator();
        var oak=features.get(TreeConfiguredFeatures.OAK);var dark=features.get(TreeConfiguredFeatures.DARK_OAK);
        boolean ok=true;
        ok&=feature(w,"oak",o.add(12,0,0),4,pos->oak.generate(w,gen,Random.create(11),pos));
        ok&=feature(w,"oakSneak",o.add(22,0,0),4,pos->oak.generate(w,gen,Random.create(12),pos));
        ok&=feature(w,"darkOak",o.add(32,0,0),6,pos->dark.generate(w,gen,Random.create(13),pos));
        ok&=feature(w,"wildwood",o.add(54,0,0),7,pos->com.aetheria.expansion.WildwoodTreeFeature.grow(w,pos,Random.create(14),"medium"));
        // Uma parede de cabana: postes de canto em pé, troncos deitados entre eles, uma janela e uma jardineira de folhas do jogador em cima.
        var cabin=o.add(43,0,0);
        for(int dy=0;dy<4;dy++)for(int dz=-2;dz<=2;dz++){var at=cabin.add(0,dy,dz);boolean post=Math.abs(dz)==2;
            w.setBlockState(at,dy==1&&dz==0?Blocks.GLASS_PANE.getDefaultState():Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS,post?Direction.Axis.Y:Direction.Axis.Z),Block.NOTIFY_ALL);}
        for(int dz=-2;dz<=2;dz++)for(int dx=-1;dx<=1;dx++)w.setBlockState(cabin.add(dx,4,dz),Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true),Block.NOTIFY_ALL);
        var cabinBase=cabin.add(0,0,-2);SITES.put("cabin",new Site(cabinBase,Blocks.OAK_LOG,count(w,new Box(cabin).expand(3,0,3).stretch(0,6,0),Blocks.OAK_LOG),new Box(cabin).expand(3,0,3).stretch(0,6,0)));
        p.changeGameMode(GameMode.SURVIVAL);p.getHungerManager().setFoodLevel(20);
        axe=new ItemStack(Items.IRON_AXE);p.getInventory().setStack(p.getInventory().selectedSlot,axe);
        var sb=new StringBuilder();SITES.forEach((k,s)->sb.append(' ').append(k).append('=').append(s.logs()).append('@').append(s.base().toShortString().replace(" ","")));
        Aetheria.LOGGER.info("[TreeQA] {} BUILD{}",ok?"PASS":"FAIL",sb);
        return ok;
    }
    private interface Grow{boolean at(BlockPos pos);}
    private static boolean feature(ServerWorld w,String name,BlockPos base,int r,Grow grow){
        if(!grow.at(base)||!w.getBlockState(base).isIn(BlockTags.LOGS)){Aetheria.LOGGER.error("[TreeQA] FAIL build {} did not grow at {}",name,base);return false;}
        var log=w.getBlockState(base).getBlock();var box=new Box(base).expand(r,0,r).stretch(0,36,0);
        SITES.put(name,new Site(base,log,count(w,box,log),box));return true;
    }
    private static int count(ServerWorld w,Box b,Block log){int n=0;for(var at:BlockPos.iterate((int)b.minX,(int)b.minY,(int)b.minZ,(int)b.maxX-1,(int)b.maxY-1,(int)b.maxZ-1))if(w.getBlockState(at).isOf(log))n++;return n;}
    private static int leaves(ServerWorld w,Box b){int n=0;for(var at:BlockPos.iterate((int)b.minX,(int)b.minY,(int)b.minZ,(int)b.maxX-1,(int)b.maxY-1,(int)b.maxZ-1))if(w.getBlockState(at).isIn(BlockTags.LEAVES))n++;return n;}

    private static void cut(ServerPlayerEntity p){
        for(var e:SITES.entrySet())breakAt(p,e.getValue().base(),e.getKey().equals("oakSneak"));
    }
    private static boolean breakAt(ServerPlayerEntity p,BlockPos pos,boolean sneak){
        boolean was=p.isSneaking();p.setSneaking(sneak);
        boolean ok;try{ok=p.interactionManager.tryBreakBlock(pos);}finally{p.setSneaking(was);}
        Aetheria.LOGGER.info("[TreeQA] BREAK {} sneak={} broken={}",pos.toShortString(),sneak,ok);
        return ok;
    }

    private static int check(){
        if(world==null||SITES.isEmpty()){Aetheria.LOGGER.error("[TreeQA] FAIL check before build");return 0;}
        if(TreeFelling.active()){Aetheria.LOGGER.info("[TreeQA] WAIT a tree is still falling");return 0;}
        int pass=0,total=0;
        for(var e:SITES.entrySet()){var s=e.getValue();int left=count(world,s.box(),s.log());
            boolean whole=!e.getKey().equals("oakSneak")&&!e.getKey().equals("cabin");int want=whole?0:s.logs()-1;
            total++;if(report(left==want&&world.getBlockState(s.base()).isAir(),e.getKey()+(whole?" felled":" only the broken log")+" logs="+s.logs()+" left="+left+" want="+want))pass++;}
        var oak=SITES.get("oak");
        if(oak!=null){int dropped=0;for(var item:world.getEntitiesByClass(ItemEntity.class,new Box(oak.base()).expand(2.5,1.5,2.5),i->i.getStack().isOf(oak.log().asItem())))dropped+=item.getStack().getCount();
            total++;if(report(dropped>=oak.logs(),"oak drops at the stump dropped="+dropped+" want>="+oak.logs()))pass++;
            int crown=leaves(world,oak.box());total++;if(report(crown==0,"oak crown shed leavesLeft="+crown))pass++;}
        var wild=SITES.get("wildwood");
        if(wild!=null){int crown=leaves(world,wild.box());total++;if(report(crown==0,"wildwood persistent crown shed leavesLeft="+crown))pass++;}
        var cabin=SITES.get("cabin");
        if(cabin!=null){int planter=leaves(world,cabin.box());total++;if(report(planter==15,"cabin player leaves kept="+planter))pass++;}
        int felled=0;for(var e:SITES.entrySet())felled+=e.getKey().equals("oakSneak")||e.getKey().equals("cabin")?1:e.getValue().logs();
        total++;if(report(axe.getDamage()==felled,"axe wear 1 per log damage="+axe.getDamage()+" want="+felled))pass++;
        Aetheria.LOGGER.info("[TreeQA] {} RESULT {}/{}",pass==total?"PASS":"FAIL",pass,total);
        return pass==total?1:0;
    }
    private static boolean report(boolean ok,String what){
        if(ok)Aetheria.LOGGER.info("[TreeQA] PASS {}",what);else Aetheria.LOGGER.error("[TreeQA] FAIL {}",what);return ok;
    }
    private TreeFellingTestCommands(){}
}
