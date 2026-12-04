package com.aetheria.comfort;

import com.aetheria.Aetheria;
import com.aetheria.accessory.Accessories;
import com.aetheria.backpack.BackpackItem;
import com.aetheria.backpack.BackpackTier;
import com.aetheria.backpack.Backpacks;
import com.aetheria.mining.VeinMining;
import com.aetheria.worldcontent.WorldContent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

import java.util.*;

import static net.minecraft.server.command.CommandManager.literal;

/**
 * QA, só em desenvolvimento, das comodidades, montado em volta do jogador (fique em 0.5 -60 0.5 num mundo plano antes):
 * {@code /qolqa vein build|run|check} (veios de minério a leste do jogador quebrados pelo caminho real de sobrevivência),
 * {@code /qolqa crops build|check} (uma fileira de plantações maduras ao norte do jogador, clicadas pelo bot cliente),
 * {@code /qolqa pack prep|check|fill|pickup} (uma mochila equipada bagunçada para organizar, depois um inventário cheio pegando diamantes),
 * {@code /qolqa death check|near}. Toda checagem registra "[QolQA] PASS/FAIL name detail" e um "[QolQA] DONE pass=N fail=M".
 */
public final class ComfortTestCommands {
    private record Vein(String name,BlockPos origin,Box box,Set<Block> blocks,int size,int want){}
    private static final Map<String,Vein> VEINS=new LinkedHashMap<>();
    private static ItemStack pick=ItemStack.EMPTY,worn=ItemStack.EMPTY;private static int pickWant;
    private static BlockPos crops;private static ServerWorld world;
    private static int pass,fail;

    public static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("qolqa").requires(s->s.hasPermissionLevel(2))
            .then(literal("vein").then(literal("build").executes(c->{veinBuild(c.getSource().getPlayerOrThrow());return 1;}))
                .then(literal("run").executes(c->{veinRun(c.getSource().getPlayerOrThrow());return 1;}))
                .then(literal("check").executes(c->{veinCheck();return done();})))
            .then(literal("crops").then(literal("build").executes(c->{cropsBuild(c.getSource().getPlayerOrThrow());return 1;}))
                .then(literal("check").executes(c->{cropsCheck(c.getSource().getPlayerOrThrow());return done();})))
            .then(literal("pack").then(literal("prep").executes(c->{packPrep(c.getSource().getPlayerOrThrow());return 1;}))
                .then(literal("check").executes(c->{packCheck(c.getSource().getPlayerOrThrow());return done();}))
                .then(literal("fill").executes(c->{packFill(c.getSource().getPlayerOrThrow());return 1;}))
                .then(literal("pickup").executes(c->{pickupCheck(c.getSource().getPlayerOrThrow());return done();})))
            .then(literal("death").then(literal("check").executes(c->{deathCheck(c.getSource().getPlayerOrThrow());return done();}))
                .then(literal("near").executes(c->{var p=c.getSource().getPlayerOrThrow();
                    result("death_hint_cleared_near",p.getAttached(DeathPoint.POINT)==null,"at="+p.getBlockPos().toShortString());return done();})))));
    }

    // ---------------------------------------------------------------- veins

    private static void clear(ServerWorld w,BlockPos a,BlockPos b){
        for(var at:BlockPos.iterate(a,b))w.setBlockState(at,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        var box=Box.enclosing(a,b).expand(2);
        for(var i:w.getEntitiesByClass(ItemEntity.class,box,x->true))i.discard();
        for(var o:w.getEntitiesByClass(ExperienceOrbEntity.class,box,x->true))o.discard();
    }
    private static void veinBuild(ServerPlayerEntity p){
        var w=p.getServerWorld();world=w;VEINS.clear();var o=p.getBlockPos();
        clear(w,o.add(6,0,-6),o.add(46,8,6));
        w.getGameRules().get(VeinMining.ENABLED).set(true,w.getServer());
        // Ferro, pedra e ardósia misturados, com um minério de carvão encostado que precisa ficar.
        vein(w,"iron_mixed",o.add(8,0,-1),o.add(10,1,1),o.add(9,0,0),Blocks.IRON_ORE,Blocks.DEEPSLATE_IRON_ORE,0);
        w.setBlockState(o.add(11,0,0),Blocks.COAL_ORE.getDefaultState());
        vein(w,"iron_sneak",o.add(14,0,0),o.add(15,1,0),o.add(14,0,0),Blocks.IRON_ORE,Blocks.IRON_ORE,3);
        vein(w,"aetherite",o.add(18,0,0),o.add(20,1,0),o.add(18,0,0),WorldContent.AETHERITE_ORE,WorldContent.DEEPSLATE_AETHERITE_ORE,0);
        vein(w,"copper_cap",o.add(23,0,-2),o.add(27,4,2),o.add(25,0,0),Blocks.COPPER_ORE,Blocks.DEEPSLATE_COPPER_ORE,125-64);
        vein(w,"gold_rule_off",o.add(31,0,0),o.add(32,0,1),o.add(31,0,0),Blocks.GOLD_ORE,Blocks.GOLD_ORE,3);
        vein(w,"redstone_creative",o.add(35,0,0),o.add(37,0,0),o.add(35,0,0),Blocks.REDSTONE_ORE,Blocks.REDSTONE_ORE,2);
        vein(w,"lapis_wear",o.add(40,0,0),o.add(44,1,0),o.add(40,0,0),Blocks.LAPIS_ORE,Blocks.DEEPSLATE_LAPIS_ORE,10-4);
        var sb=new StringBuilder();VEINS.forEach((k,v)->sb.append(' ').append(k).append('=').append(v.size()));
        Aetheria.LOGGER.info("[QolQA] BUILD veins{}",sb);
    }
    private static void vein(ServerWorld w,String name,BlockPos a,BlockPos b,BlockPos origin,Block stone,Block deep,int want){
        int n=0;for(var at:BlockPos.iterate(a,b)){w.setBlockState(at,((at.getX()+at.getY()+at.getZ())&1)==0?stone.getDefaultState():deep.getDefaultState(),Block.NOTIFY_LISTENERS);n++;}
        VEINS.put(name,new Vein(name,origin.toImmutable(),Box.enclosing(a,b),Set.copyOf(List.of(stone,deep)),n,want));
    }
    private static void veinRun(ServerPlayerEntity p){
        var w=p.getServerWorld();var inv=p.getInventory();
        p.changeGameMode(GameMode.SURVIVAL);p.getHungerManager().setFoodLevel(20);
        pick=new ItemStack(Items.DIAMOND_PICKAXE);inv.selectedSlot=0;inv.setStack(0,pick);
        breakAt(p,VEINS.get("iron_mixed").origin(),false);
        breakAt(p,VEINS.get("iron_sneak").origin(),true);
        breakAt(p,VEINS.get("aetherite").origin(),false);
        breakAt(p,VEINS.get("copper_cap").origin(),false);
        w.getGameRules().get(VeinMining.ENABLED).set(false,w.getServer());
        breakAt(p,VEINS.get("gold_rule_off").origin(),false);
        w.getGameRules().get(VeinMining.ENABLED).set(true,w.getServer());
        p.changeGameMode(GameMode.CREATIVE);breakAt(p,VEINS.get("redstone_creative").origin(),false);p.changeGameMode(GameMode.SURVIVAL);
        pickWant=18+1+6+64+1;
        // Uma picareta gasta a cinco usos de quebrar: três blocos extras, o quebrado, e ela fica em max-1.
        var worn=new ItemStack(Items.DIAMOND_PICKAXE);worn.setDamage(worn.getMaxDamage()-5);inv.setStack(1,worn);inv.selectedSlot=1;ComfortTestCommands.worn=worn;
        breakAt(p,VEINS.get("lapis_wear").origin(),false);
        inv.selectedSlot=0;
    }
    private static void breakAt(ServerPlayerEntity p,BlockPos pos,boolean sneak){
        boolean was=p.isSneaking();p.setSneaking(sneak);
        boolean ok;try{ok=p.interactionManager.tryBreakBlock(pos);}finally{p.setSneaking(was);}
        Aetheria.LOGGER.info("[QolQA] BREAK {} sneak={} mode={} broken={}",pos.toShortString(),sneak,p.interactionManager.getGameMode(),ok);
    }
    private static int left(Vein v){int n=0;for(var at:BlockPos.iterate((int)v.box().minX,(int)v.box().minY,(int)v.box().minZ,(int)v.box().maxX-1,(int)v.box().maxY-1,(int)v.box().maxZ-1))if(v.blocks().contains(world.getBlockState(at).getBlock()))n++;return n;}
    private static int items(Box b,Item item){int n=0;for(var i:world.getEntitiesByClass(ItemEntity.class,b,x->x.getStack().isOf(item)))n+=i.getStack().getCount();return n;}
    private static void veinCheck(){
        if(world==null||VEINS.isEmpty()){result("vein_build",false,"run /qolqa vein build first");return;}
        for(var v:VEINS.values()){int l=left(v);result("vein_"+v.name(),l==v.want(),"size="+v.size()+" left="+l+" want="+v.want());}
        var iron=VEINS.get("iron_mixed");
        result("vein_other_ore_stays",world.getBlockState(iron.origin().add(2,0,0)).isOf(Blocks.COAL_ORE),"");
        int raw=items(new Box(iron.origin()).expand(1.5),Items.RAW_IRON),elsewhere=items(iron.box().expand(1),Items.RAW_IRON)-raw;
        result("vein_drops_at_first_block",raw>=18&&elsewhere==0,"raw_iron="+raw+" elsewhere="+elsewhere);
        var ae=VEINS.get("aetherite");int xp=0;
        // Orbes iguais se fundem em um com contagem, então lê valor x contagem do orbe salvo.
        for(var o:world.getEntitiesByClass(ExperienceOrbEntity.class,new Box(ae.origin()).expand(2),x->true)){var nbt=o.writeNbt(new net.minecraft.nbt.NbtCompound());xp+=nbt.getShort("Value")*Math.max(1,nbt.getInt("Count"));}
        result("vein_xp_dropped",xp>=6*2,"xp="+xp+" want>=12 (6 aetherite, 2-5 each)");
        int aeDrops=0;for(var i:world.getEntitiesByClass(ItemEntity.class,new Box(ae.origin()).expand(1.5),x->true))aeDrops+=i.getStack().getCount();
        result("vein_mod_ore_drops",aeDrops>=6,"items="+aeDrops);
        result("vein_pickaxe_wear",pick.getDamage()==pickWant,"damage="+pick.getDamage()+" want="+pickWant);
        result("vein_stops_before_breaking",!worn.isEmpty()&&worn.getDamage()==worn.getMaxDamage()-1,"damage="+worn.getDamage()+" max="+worn.getMaxDamage());
    }

    // ---------------------------------------------------------------- crops

    private static void cropsBuild(ServerPlayerEntity p){
        var w=p.getServerWorld();world=w;var o=p.getBlockPos();crops=o.add(0,0,3);
        w.getGameRules().get(GameRules.RANDOM_TICK_SPEED).set(0,w.getServer());
        clear(w,crops.add(-4,0,-1),crops.add(4,2,1));
        for(int x=-3;x<=3;x++)w.setBlockState(crops.add(x,-1,0),x==3?Blocks.SOUL_SAND.getDefaultState():Blocks.FARMLAND.getDefaultState().with(net.minecraft.block.FarmlandBlock.MOISTURE,7),Block.NOTIFY_LISTENERS);
        set(w,-3,((CropBlock)Blocks.WHEAT).withAge(7));set(w,-2,((CropBlock)Blocks.CARROTS).withAge(7));set(w,-1,((CropBlock)Blocks.POTATOES).withAge(7));
        set(w,0,((CropBlock)Blocks.BEETROOTS).withAge(3));set(w,1,((CropBlock)Blocks.WHEAT).withAge(3));set(w,2,((CropBlock)Blocks.WHEAT).withAge(7));
        set(w,3,Blocks.NETHER_WART.getDefaultState().with(NetherWartBlock.AGE,3));
        var inv=p.getInventory();inv.selectedSlot=0;inv.setStack(0,ItemStack.EMPTY);
        Aetheria.LOGGER.info("[QolQA] BUILD crops at {} (click x-3..3 at z+3; x+2 sneaking)",crops.toShortString());
    }
    private static void set(ServerWorld w,int x,BlockState s){w.setBlockState(crops.add(x,0,0),s,Block.NOTIFY_LISTENERS);}
    private static void cropsCheck(ServerPlayerEntity p){
        if(crops==null){result("crops_build",false,"run /qolqa crops build first");return;}
        age("crops_wheat_replanted",-3,Blocks.WHEAT,0);age("crops_carrots_replanted",-2,Blocks.CARROTS,0);age("crops_potatoes_replanted",-1,Blocks.POTATOES,0);
        age("crops_beetroot_replanted",0,Blocks.BEETROOTS,0);age("crops_unripe_untouched",1,Blocks.WHEAT,3);age("crops_sneak_untouched",2,Blocks.WHEAT,7);
        var wart=world.getBlockState(crops.add(3,0,0));
        result("crops_nether_wart_replanted",wart.isOf(Blocks.NETHER_WART)&&wart.get(NetherWartBlock.AGE)==0,"state="+wart);
        var box=new Box(crops).expand(6,3,6);var inv=p.getInventory();
        int wheat=items(box,Items.WHEAT)+inv.count(Items.WHEAT),beet=items(box,Items.BEETROOT)+inv.count(Items.BEETROOT),wartItems=items(box,Items.NETHER_WART)+inv.count(Items.NETHER_WART);
        result("crops_drops",wheat>=1&&beet>=1&&wartItems>=1,"wheat="+wheat+" beetroot="+beet+" nether_wart="+wartItems);
        world.getGameRules().get(GameRules.RANDOM_TICK_SPEED).set(3,world.getServer());
    }
    private static void age(String name,int x,Block crop,int want){
        var s=world.getBlockState(crops.add(x,0,0));
        result(name,s.isOf(crop)&&((CropBlock)crop).getAge(s)==want,"state="+s+" want age "+want);
    }

    // ---------------------------------------------------------------- backpack

    private static final Item[] MESSY={Items.DIRT,null,Items.APPLE,null,Items.DIRT,Items.COBBLESTONE,null,Items.APPLE,null,Items.BREAD,null,null,Items.DIRT,null,null,null,null,Items.ARROW};
    private static final int[] MESSY_COUNT={10,0,5,0,20,64,0,30,0,3,0,0,40,0,0,0,0,16};
    private static void packPrep(ServerPlayerEntity p){
        if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        var t=BackpackTier.COPPER;var pack=new ItemStack(Backpacks.item(t));var list=DefaultedList.ofSize(t.slots(),ItemStack.EMPTY);
        for(int i=0;i<MESSY.length;i++)if(MESSY[i]!=null)list.set(i,new ItemStack(MESSY[i],MESSY_COUNT[i]));
        pack.set(DataComponentTypes.CONTAINER,ContainerComponent.fromStacks(list));Accessories.setBack(p,pack);
        Aetheria.LOGGER.info("[QolQA] PACK prep worn={} used={}",Registries.ITEM.getId(pack.getItem()),BackpackItem.used(pack));
    }
    private static List<ItemStack> contents(ServerPlayerEntity p){
        var w=Accessories.stack(p,Accessories.BACK);if(!(w.getItem() instanceof BackpackItem b))return List.of();
        var list=DefaultedList.ofSize(b.tier().slots(),ItemStack.EMPTY);w.getOrDefault(DataComponentTypes.CONTAINER,ContainerComponent.DEFAULT).copyTo(list);return list;
    }
    private static String describe(List<ItemStack> l){var sb=new StringBuilder();for(var s:l)if(!s.isEmpty())sb.append(Registries.ITEM.getId(s.getItem()).getPath()).append('x').append(s.getCount()).append(',');else sb.append("_,");return sb.toString();}
    private static void packCheck(ServerPlayerEntity p){
        var l=contents(p);
        Item[] want={Items.APPLE,Items.ARROW,Items.BREAD,Items.COBBLESTONE,Items.DIRT,Items.DIRT};int[] count={35,16,3,64,64,6};
        boolean ok=l.size()==18;
        for(int i=0;ok&&i<l.size();i++)ok=i<want.length?l.get(i).isOf(want[i])&&l.get(i).getCount()==count[i]:l.get(i).isEmpty();
        result("pack_sorted_merged",ok,describe(l));
        result("pack_tooltip_key",BackpackItem.used(Accessories.stack(p,Accessories.BACK))==6,"used="+BackpackItem.used(Accessories.stack(p,Accessories.BACK))+"/18");
    }
    private static void packFill(ServerPlayerEntity p){
        if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();
        var inv=p.getInventory();for(int i=0;i<36;i++)inv.setStack(i,new ItemStack(Items.STONE,64));
        var w=p.getServerWorld();
        var gems=new ItemEntity(w,p.getX(),p.getY()+.2,p.getZ(),new ItemStack(Items.DIAMOND,5),0,0,0);gems.setPickupDelay(0);w.spawnEntity(gems);
        var bag=new ItemEntity(w,p.getX(),p.getY()+.2,p.getZ(),new ItemStack(Backpacks.item(BackpackTier.LEATHER)),0,0,0);bag.setPickupDelay(0);w.spawnEntity(bag);
        Aetheria.LOGGER.info("[QolQA] PACK fill inventory full, 5 diamonds and a leather backpack dropped at {}",p.getBlockPos().toShortString());
    }
    private static void pickupCheck(ServerPlayerEntity p){
        var l=contents(p);int inPack=0;for(var s:l)if(s.isOf(Items.DIAMOND))inPack+=s.getCount();
        var inv=p.getInventory();var box=p.getBoundingBox().expand(4);
        int ground=0;for(var i:p.getServerWorld().getEntitiesByClass(ItemEntity.class,box,x->x.getStack().isOf(Items.DIAMOND)))ground+=i.getStack().getCount();
        int stone=0;for(int i=0;i<36;i++)if(inv.getStack(i).isOf(Items.STONE)&&inv.getStack(i).getCount()==64)stone++;
        result("pickup_into_worn_pack",inPack==5&&ground==0&&inv.count(Items.DIAMOND)==0,"pack="+inPack+" ground="+ground+" inventory="+inv.count(Items.DIAMOND));
        result("pickup_no_dupe",inPack+ground+inv.count(Items.DIAMOND)==5&&stone==36,"total="+(inPack+ground+inv.count(Items.DIAMOND))+" stoneStacks="+stone);
        boolean bagStays=!p.getServerWorld().getEntitiesByClass(ItemEntity.class,box,x->x.getStack().getItem() instanceof BackpackItem).isEmpty();
        result("pickup_refuses_backpack_in_pack",bagStays&&l.stream().noneMatch(s->s.getItem() instanceof BackpackItem),"");
        inv.clear();
        for(var i:p.getServerWorld().getEntitiesByClass(ItemEntity.class,box,x->true))i.discard();
    }

    // ---------------------------------------------------------------- ponto de morte

    private static void deathCheck(ServerPlayerEntity p){
        var pt=p.getAttached(DeathPoint.POINT);
        result("death_point_recorded",pt!=null&&pt.dimension().equals("minecraft:overworld")&&pt.x()==40&&pt.y()==-60&&pt.z()==40,"point="+pt);
        if(pt==null)return;
        long now=DeathPoint.now(p.server);
        result("death_hint_five_minutes",pt.until()-now>ComfortRules.DEATH_HINT_TICKS-20*30&&pt.until()-now<=ComfortRules.DEATH_HINT_TICKS,"left="+(pt.until()-now));
        String msg=DeathPoint.LAST_MESSAGE.getOrDefault(p.getUuid(),"");
        result("death_message",msg.contains("40")&&msg.contains("-60"),"\""+msg+"\"");
        result("death_respawned_away",!ComfortRules.near(p.getX()-40.5,p.getY()+60,p.getZ()-40.5),"at="+p.getBlockPos().toShortString());
        var round=DeathPoint.Point.CODEC.encodeStart(NbtOps.INSTANCE,pt).flatMap(n->DeathPoint.Point.CODEC.parse(NbtOps.INSTANCE,n)).result();
        result("death_point_saved",round.isPresent()&&round.get().equals(pt),"");
    }

    private static int done(){Aetheria.LOGGER.info("[QolQA] DONE pass={} fail={}",pass,fail);return fail==0?1:0;}
    private static void result(String name,boolean ok,String detail){
        if(ok)pass++;else fail++;
        if(ok)Aetheria.LOGGER.info("[QolQA] PASS {} {}",name,detail);else Aetheria.LOGGER.error("[QolQA] FAIL {} {}",name,detail);
    }
    private ComfortTestCommands(){}
}
