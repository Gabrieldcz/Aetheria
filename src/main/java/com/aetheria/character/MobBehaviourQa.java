package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.entity.ModEntities;
import com.aetheria.util.QaCounters;
import com.aetheria.wildlife.CreatureCatalog;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /behaviourqa ...}: the part of the isolated QA scenario that watches creatures behave, for the mob fixes that
 * unit tests cannot see. Animals are put on the QA platform (a glass tank of water or lava with obstacles for the
 * swimmers), followed for a while, and judged by what they actually did: how far they went, how long they stood
 * still, whether they stayed in their element. Registered only together with {@code /elementalqa}; every verdict goes
 * through the same PASS/FAIL count.
 */
final class MobBehaviourQa {
    private static final int FLOOR=109;
    /** One followed creature: where it started, how far it has gone, its longest pause, and the share of the time in its element. */
    private static final class Track {
        final Entity entity;final String label,medium;final Vec3d start;Vec3d last;double path;int stalled,worstStall,airStall,worstAirStall,samples,inMedium;
        Track(Entity e,String label,String medium){entity=e;this.label=label;this.medium=medium;start=last=e.getPos();}
        String report(){return label+"(path="+Math.round(path*10)/10.0+" stall="+worstStall+" airStall="+worstAirStall+" from="+Math.round(entity.getPos().distanceTo(start)*10)/10.0+(medium.isEmpty()?"":" in"+medium+"="+(samples==0?0:100*inMedium/samples)+"%")+(entity.isAlive()?"":" DEAD")+")";}
    }
    private static final List<Track> TRACKS=new ArrayList<>();
    private static final Map<String,Integer> BASELINE=new HashMap<>();
    private static LivingEntity foe;private static float foeHealth;
    /** Server tick until which every QA creature's state is logged once a second. */
    private static int watchUntil;

    private static void tick(MinecraftServer server){
        if(server.getTicks()<watchUntil&&server.getTicks()%20==0)for(var w:server.getWorlds())
            for(var c:w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,new Box(-48,FLOOR-8,-48,48,FLOOR+40,64),v->v.getCommandTags().contains("elementalqa")&&v.isAlive()))
                Aetheria.LOGGER.info("[ElementalQA] watch {} at {}",c.qaState(),c.getBlockPos().toShortString());
        if(TRACKS.isEmpty()||server.getTicks()%10!=0)return;
        for(var t:TRACKS){
            var e=t.entity;if(!e.isAlive())continue;
            double d=e.getPos().distanceTo(t.last);t.path+=d;t.last=e.getPos();t.samples++;
            boolean wet=e.isTouchingWater(),molten=e.isInLava();
            if(d<.12){t.stalled+=10;if(!e.isOnGround()&&!wet&&!molten)t.airStall+=10;else t.airStall=0;}else{t.stalled=0;t.airStall=0;}
            t.worstStall=Math.max(t.worstStall,t.stalled);t.worstAirStall=Math.max(t.worstAirStall,t.airStall);
            if(t.medium.equals("water")?wet:t.medium.equals("lava")&&molten)t.inMedium++;
        }
    }
    private static <T extends Entity> T put(ServerWorld w,EntityType<T> type,double x,double y,double z,String label,String medium){
        T e=type.create(w);if(e==null)return null;
        e.refreshPositionAndAngles(x,y,z,w.random.nextFloat()*360,0);
        if(e instanceof MobEntity mob){mob.initialize(w,w.getLocalDifficulty(e.getBlockPos()),SpawnReason.COMMAND,null);mob.setPersistent();}
        e.addCommandTag("elementalqa");w.spawnEntity(e);TRACKS.add(new Track(e,label,medium));return e;
    }
    private static void creature(ServerWorld w,String id,double x,double y,double z,String medium){
        var type=CreatureCatalog.TYPES.get(id);
        if(type==null){ElementalQaCommands.ok(false,"behaviourSpecies",id);return;}
        put(w,type,x,y,z,id,medium);
    }
    /** A glass tank on the platform, 13 by 11 by 5, with a pillar, a post and a low wall inside for the swimmers to go round. */
    private static void pool(ServerWorld w,String kind){
        BlockState fluid=kind.equals("water")?Blocks.WATER.getDefaultState():kind.equals("lava")?Blocks.LAVA.getDefaultState():null,air=Blocks.AIR.getDefaultState();
        // Emptied first: lava set down beside water that is still there turns to obsidian on the spot.
        for(int x=-7;x<=7;x++)for(int z=19;z<=31;z++)for(int y=FLOOR+1;y<=FLOOR+6;y++)w.setBlockState(new BlockPos(x,y,z),air,2);
        for(int x=-7;x<=7;x++)for(int z=19;z<=31;z++)for(int y=FLOOR+1;y<=FLOOR+6;y++){
            boolean wall=x==-7||x==7||z==19||z==31;
            w.setBlockState(new BlockPos(x,y,z),fluid==null||y>FLOOR+5?air:wall?Blocks.GLASS.getDefaultState():fluid,2);
        }
        if(fluid==null)return;
        for(int y=FLOOR+1;y<=FLOOR+5;y++){w.setBlockState(new BlockPos(0,y,25),Blocks.STONE.getDefaultState(),2);w.setBlockState(new BlockPos(-3,y,22),Blocks.STONE.getDefaultState(),2);}
        for(int x=2;x<=5;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new BlockPos(x,y,27),Blocks.STONE.getDefaultState(),2);
    }
    /**
     * Sets one structure piece down in a box of air or of still water and counts what it left there:
     * {waterlogged blocks, blocks that can be waterlogged}. The box is emptied again before returning, in the same tick.
     */
    private static int[] piece(ServerWorld w,net.minecraft.structure.pool.StructurePoolElement element,net.minecraft.structure.StructureTemplate plain,BlockPos at,net.minecraft.util.math.BlockBox box,boolean flooded){
        BlockState fill=flooded?Blocks.WATER.getDefaultState():Blocks.AIR.getDefaultState(),air=Blocks.AIR.getDefaultState();
        var around=box.expand(1);
        for(BlockPos p:BlockPos.iterate(around.getMinX(),around.getMinY(),around.getMinZ(),around.getMaxX(),around.getMaxY(),around.getMaxZ()))w.setBlockState(p,fill,2|16);
        if(element!=null)element.generate(w.getStructureTemplateManager(),w,w.getStructureAccessor(),w.getChunkManager().getChunkGenerator(),at,at,net.minecraft.util.BlockRotation.NONE,box,w.random,net.minecraft.structure.StructureLiquidSettings.APPLY_WATERLOGGING,false);
        else plain.place(w,at,at,new net.minecraft.structure.StructurePlacementData(),w.random,2);
        int logged=0,loggable=0;
        for(BlockPos p:BlockPos.iterate(box.getMinX(),box.getMinY(),box.getMinZ(),box.getMaxX(),box.getMaxY(),box.getMaxZ())){
            var state=w.getBlockState(p);
            if(state.contains(net.minecraft.state.property.Properties.WATERLOGGED)){loggable++;if(state.get(net.minecraft.state.property.Properties.WATERLOGGED))logged++;}
        }
        for(var e:w.getOtherEntities(null,new Box(around.getMinX(),around.getMinY(),around.getMinZ(),around.getMaxX()+1,around.getMaxY()+1,around.getMaxZ()+1),x->!(x instanceof net.minecraft.entity.player.PlayerEntity)))e.discard();
        for(BlockPos p:BlockPos.iterate(around.getMinX(),around.getMinY(),around.getMinZ(),around.getMaxX(),around.getMaxY(),around.getMaxZ())){
            // Chests and the like give up their contents with the block: emptied first so nothing falls out.
            if(w.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv)inv.clear();
            w.setBlockState(p,air,2|16);
        }
        return new int[]{logged,loggable};
    }
    private static LivingEntity bystander;private static float bystanderHealth;private static com.aetheria.wildlife.AetherCreatureEntity caster;
    private static List<Track> of(String medium){return TRACKS.stream().filter(t->t.medium.equals(medium)).toList();}
    private static String reports(List<Track> tracks){var text=new StringBuilder();for(var t:tracks)text.append(' ').append(t.report());return text.toString().trim();}

    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(MobBehaviourQa::tick);
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var root=CommandManager.literal("behaviourqa").requires(s->s.hasPermissionLevel(4));
            root.then(CommandManager.literal("baseline").executes(c->{BASELINE.clear();BASELINE.putAll(QaCounters.all());return 1;}));
            root.then(CommandManager.literal("gained").then(CommandManager.argument("key",StringArgumentType.word()).then(CommandManager.argument("min",IntegerArgumentType.integer(0)).executes(c->{
                String key=StringArgumentType.getString(c,"key");int n=QaCounters.get(key)-BASELINE.getOrDefault(key,0);
                ElementalQaCommands.ok(n>=IntegerArgumentType.getInteger(c,"min"),"counterGained",key+"=+"+n);return n;}))));
            root.then(CommandManager.literal("pool").then(CommandManager.argument("kind",StringArgumentType.word()).executes(c->{pool(c.getSource().getPlayerOrThrow().getServerWorld(),StringArgumentType.getString(c,"kind"));return 1;})));
            root.then(CommandManager.literal("swimmers").then(CommandManager.argument("kind",StringArgumentType.word()).executes(c->{
                var w=c.getSource().getPlayerOrThrow().getServerWorld();
                if(StringArgumentType.getString(c,"kind").equals("lava")){creature(w,"stradpole",-3.5,FLOOR+3,24.5,"lava");creature(w,"laviathan",3.5,FLOOR+3,23.5,"lava");}
                else if(StringArgumentType.getString(c,"kind").equals("hunters")){creature(w,"frilled_shark",3.5,FLOOR+3,29.5,"water");creature(w,"skelewag",4.5,FLOOR+4,22.5,"water");}
                else{creature(w,"catfish",-3.5,FLOOR+3,24.5,"water");creature(w,"blobfish",-1.5,FLOOR+2,28.5,"water");creature(w,"comb_jelly",-4.5,FLOOR+2,29.5,"water");creature(w,"flying_fish",2.5,FLOOR+4,21.5,"water");}
                return 1;})));
            // A new stretch of watching from where everything is now (day species first, then the same tank at night).
            root.then(CommandManager.literal("retrack").executes(c->{
                for(var t:TRACKS){t.path=0;t.stalled=t.worstStall=t.airStall=t.worstAirStall=t.samples=t.inMedium=0;t.last=t.entity.getPos();}return 1;}));
            root.then(CommandManager.literal("watch").then(CommandManager.argument("seconds",IntegerArgumentType.integer(1,120)).executes(c->{
                watchUntil=c.getSource().getServer().getTicks()+IntegerArgumentType.getInteger(c,"seconds")*20;return 1;})));
            // Swimmers kept moving, went round what stood in their way, and never left their element.
            root.then(CommandManager.literal("swimcheck").then(CommandManager.argument("kind",StringArgumentType.word()).then(CommandManager.argument("when",StringArgumentType.word()).executes(c->{
                String kind=StringArgumentType.getString(c,"kind"),when=StringArgumentType.getString(c,"when");var tracks=of(kind);
                // A tank is small water: what is judged is that everything in it keeps swimming (three blocks in the fifteen
                // seconds watched: a fish that idles a while between two swims passes, one that hangs in place does not) and stays in its element
                // (the lava grazer is amphibious and may walk out; the hunters that join at night must not freeze the rest).
                boolean ok=!tracks.isEmpty();
                for(var t:tracks){boolean grazer=t.label.equals("laviathan");ok&=t.entity.isAlive()&&t.samples>0&&t.path>=3&&(grazer||t.inMedium*10>=t.samples*9);}
                ElementalQaCommands.ok(ok,kind.equals("lava")?"lavaCreaturesSwimFreely":"seaCreaturesSwimFreely_"+when,reports(tracks));return 1;}))));
            root.then(CommandManager.literal("herd").executes(c->{
                var w=c.getSource().getPlayerOrThrow().getServerWorld();
                for(double[] at:new double[][]{{-1.5,12.5},{1.5,12.5},{-1.5,14.5},{1.5,14.5}})put(w,ModEntities.CRYSTAL_DEER,at[0],FLOOR+1,at[1],"deer","herd");
                return 1;}));
            root.then(CommandManager.literal("scare").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var herd=of("herd");if(herd.isEmpty())return 0;
                // Where each stood when the blow fell is what the flight is measured from.
                var struck=(LivingEntity)herd.getFirst().entity;struck.damage(p.getDamageSources().playerAttack(p),1F);return 1;}));
            // One deer struck: the whole herd runs, not only the one that was hit.
            root.then(CommandManager.literal("herdcheck").executes(c->{
                var herd=of("herd");boolean ok=herd.size()==4;int fled=0;
                for(var t:herd)if(t.entity.isAlive()&&t.entity.getPos().distanceTo(t.start)>=4)fled++;
                ElementalQaCommands.ok(ok&&fled==herd.size(),"herdFleesTogether","fled="+fled+"/"+herd.size(),reports(herd));return 1;}));
            root.then(CommandManager.literal("birds").executes(c->{
                var w=c.getSource().getPlayerOrThrow().getServerWorld();
                put(w,ModEntities.SONGBIRD,-2.5,FLOOR+2,8.5,"songbird","bird");put(w,ModEntities.SONGBIRD,2.5,FLOOR+2,9.5,"songbird","bird");return 1;}));
            // A songbird goes somewhere (flies, perches, flies on) and is never left hanging motionless in mid-air.
            root.then(CommandManager.literal("birdcheck").executes(c->{
                // A bird may sit out the whole watch on a perch; what it may never do is hang still in mid-air.
                var birds=of("bird");boolean ok=birds.size()==2;double flown=0;
                for(var t:birds){ok&=t.entity.isAlive()&&t.worstAirStall<=80;flown+=t.path;}
                ok&=flown>=6;
                ElementalQaCommands.ok(ok,"songbirdsFlyAndPerch",reports(birds));return 1;}));
            // A husk with a mind of its own sent at the owner: the summoned servant must go for it.
            root.then(CommandManager.literal("foe").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var husk=EntityType.HUSK.create(w);if(husk==null)return 0;
                husk.refreshPositionAndAngles(3.5,FLOOR+1,8.5,180,0);husk.setPersistent();husk.addCommandTag("elementalqa");w.spawnEntity(husk);husk.setTarget(p);
                foe=husk;foeHealth=husk.getHealth();BASELINE.put("companion_target",QaCounters.get("companion_target"));return 1;}));
            root.then(CommandManager.literal("companioncheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                int servants=w.getEntitiesByClass(ClassCompanions.Companion.class,new Box(p.getPos(),p.getPos()).expand(32),v->v.isAlive()).size();
                int chose=QaCounters.get("companion_target")-BASELINE.getOrDefault("companion_target",0);
                boolean hurt=foe!=null&&(!foe.isAlive()||foe.getHealth()<foeHealth);
                ElementalQaCommands.ok(chose>=1&&hurt,"companionDefendsOwner","servantsAlive="+servants,"choseTarget="+chose,"foeHealth="+(foe==null?"none":foeHealth+"→"+(foe.isAlive()?foe.getHealth():0)));return 1;}));
            // A dragon bonded to the player (through the same call sparing one makes), then the player is carried far away.
            root.then(CommandManager.literal("dragon").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var dragon=com.aetheria.dragon.Dragons.spawn(w,new Vec3d(4.5,FLOOR+1,6.5),1);if(dragon==null){ElementalQaCommands.ok(false,"dragonFollowsTeleport","no dragon");return 0;}
                dragon.spare(p);dragon.addCommandTag("elementalqa");TRACKS.add(new Track(dragon,"dragon","dragon"));return 1;}));
            root.then(CommandManager.literal("dragoncheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var tracks=of("dragon");
                if(tracks.isEmpty()){ElementalQaCommands.ok(false,"dragonFollowsTeleport","none");return 0;}
                var dragon=tracks.getFirst().entity;double far=dragon.getPos().distanceTo(p.getPos()),moved=dragon.getPos().distanceTo(tracks.getFirst().start);
                ElementalQaCommands.ok(dragon.isAlive()&&dragon.getWorld()==p.getWorld()&&far<=24&&moved>=64,"dragonFollowsTeleport","distanceToOwner="+Math.round(far*10)/10.0,"carried="+Math.round(moved)+" blocks");return 1;}));
            // ---- elemental gear, champions and world events (given, summoned and started by the mod's own commands)
            root.then(CommandManager.literal("gearcheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();int have=0;var missing=new StringBuilder();
                String[] ids={"essence_earth","essence_fire","essence_water","essence_air","living_earth_ring","eternal_flame_ring","deep_tide_ring","gale_ring","convergence_mask","tectonic_hammer","ember_catalyst","tide_trident","zephyr_blade"};
                for(String id:ids){var item=net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",id));if(item!=net.minecraft.item.Items.AIR&&p.getInventory().count(item)>0)have++;else missing.append(' ').append(id);}
                p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,new net.minecraft.item.ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria","tectonic_hammer"))));
                double earth=com.aetheria.gear.ElementalGear.power(p,"earth"),fire=com.aetheria.gear.ElementalGear.power(p,"fire");
                ElementalQaCommands.ok(have==ids.length&&earth>=1.09&&fire<1.01,"elementalGearGiven","items="+have+"/"+ids.length+missing,"hammerInHand earth=x"+earth+" fire=x"+fire);return 1;}));
            // The hammer's own strike, through the same call a right click makes, beside a foe of 500 health.
            root.then(CommandManager.literal("hammeruse").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var husk=EntityType.HUSK.create(w);if(husk==null)return 0;
                husk.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(500);husk.setHealth(500);husk.setAiDisabled(true);husk.setSilent(true);husk.setPersistent();husk.addCommandTag("elementalqa");
                husk.refreshPositionAndAngles(p.getX(),p.getY(),p.getZ()+2,180,0);w.spawnEntity(husk);foe=husk;foeHealth=husk.getHealth();
                ResourceServiceRefill.refill(p);
                var result=p.interactionManager.interactItem(p,w,p.getMainHandStack(),net.minecraft.util.Hand.MAIN_HAND);
                Aetheria.LOGGER.info("[ElementalQA] hammer used: {}",result);return 1;}));
            root.then(CommandManager.literal("hammercheck").executes(c->{
                boolean hurt=foe!=null&&(!foe.isAlive()||foe.getHealth()<foeHealth);
                ElementalQaCommands.ok(hurt,"elementalWeaponStrikes","foeHealth="+(foe==null?"none":foeHealth+"→"+(foe.isAlive()?foe.getHealth():0)));if(foe!=null){foe.discard();foe=null;}return 1;}));
            // Any of the elemental weapons, through the same call a right click makes, facing a foe of 500 health two blocks ahead.
            root.then(CommandManager.literal("weaponuse").then(CommandManager.argument("id",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String id=StringArgumentType.getString(c,"id");
                var item=net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",id));if(item==net.minecraft.item.Items.AIR)return 0;
                if(foe!=null){foe.discard();foe=null;}
                p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,new net.minecraft.item.ItemStack(item));
                var husk=EntityType.HUSK.create(w);if(husk==null)return 0;
                husk.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(500);husk.setHealth(500);husk.setAiDisabled(true);husk.setSilent(true);husk.setPersistent();husk.addCommandTag("elementalqa");
                husk.refreshPositionAndAngles(p.getX(),p.getY(),p.getZ()+2,180,0);w.spawnEntity(husk);foe=husk;foeHealth=husk.getHealth();
                p.setYaw(0);p.setPitch(0);ResourceServiceRefill.refill(p);
                var result=p.interactionManager.interactItem(p,w,p.getMainHandStack(),net.minecraft.util.Hand.MAIN_HAND);
                Aetheria.LOGGER.info("[ElementalQA] weapon {} used: {}",id,result);return 1;})));
            root.then(CommandManager.literal("weaponcheck").then(CommandManager.argument("id",StringArgumentType.word()).executes(c->{
                boolean hurt=foe!=null&&(!foe.isAlive()||foe.getHealth()<foeHealth);
                ElementalQaCommands.ok(hurt,"elementalWeaponStrikes_"+StringArgumentType.getString(c,"id"),"foeHealth="+(foe==null?"none":foeHealth+"→"+(foe.isAlive()?foe.getHealth():0)));if(foe!=null){foe.discard();foe=null;}return 1;})));
            // The four rings and the mask, set in the accessory slots the way the accessory screen stores them; the hand is emptied
            // so what is measured is what is worn.
            root.then(CommandManager.literal("wear").executes(c->{
                var p=c.getSource().getPlayerOrThrow();p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.ItemStack.EMPTY);
                var bare=new StringBuilder();for(String el:com.aetheria.util.ElementalGearRules.ELEMENTS)bare.append(' ').append(el).append("=x").append(com.aetheria.gear.ElementalGear.power(p,el));
                var inv=com.aetheria.accessory.Accessories.inventory(p);int slot=0;
                for(String ring:new String[]{"living_earth_ring","eternal_flame_ring","deep_tide_ring","gale_ring"})inv.setStack(slot++,new net.minecraft.item.ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",ring))));
                inv.setStack(com.aetheria.accessory.Accessories.MASK,new net.minecraft.item.ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria","convergence_mask"))));
                Aetheria.LOGGER.info("[ElementalQA] worn four rings and the mask; bare{}",bare);return 1;}));
            root.then(CommandManager.literal("wearcheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();boolean ok=true;var text=new StringBuilder();
                var rings=java.util.List.copyOf(com.aetheria.util.ElementalGearRules.RING_ELEMENT.keySet());
                for(String el:com.aetheria.util.ElementalGearRules.ELEMENTS){
                    double live=com.aetheria.gear.ElementalGear.power(p,el),rule=com.aetheria.util.ElementalGearRules.power(el,rings,true,null,null,0);
                    ok&=live>1.1&&Math.abs(live-rule)<1e-6;text.append(' ').append(el).append("=x").append(live);
                }
                boolean slots=com.aetheria.accessory.Accessories.mask(com.aetheria.accessory.Accessories.stack(p,com.aetheria.accessory.Accessories.MASK));
                for(int i=0;i<4;i++)slots&=com.aetheria.accessory.Accessories.ring(com.aetheria.accessory.Accessories.stack(p,i));
                ElementalQaCommands.ok(ok&&slots,"elementalAccessoriesWorn","slotsHoldThem="+slots,"power"+text);return 1;}));
            root.then(CommandManager.literal("wearscreen").executes(c->{com.aetheria.accessory.Accessories.open(c.getSource().getPlayerOrThrow());return 1;}));
            // Rings and mask off again: what they give (the fire ring halves burning) must not colour the checks that follow.
            root.then(CommandManager.literal("unwear").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var inv=com.aetheria.accessory.Accessories.inventory(p);
                for(int i=0;i<com.aetheria.accessory.Accessories.RINGS;i++)inv.setStack(i,net.minecraft.item.ItemStack.EMPTY);
                inv.setStack(com.aetheria.accessory.Accessories.MASK,net.minecraft.item.ItemStack.EMPTY);
                Aetheria.LOGGER.info("[ElementalQA] rings and mask taken off; earth=x{}",com.aetheria.gear.ElementalGear.power(p,"earth"));return 1;}));
            // Stands the player a few blocks from the champion, looking at it, for the captures that show its body: "front" turns
            // it to face the player and holds it still, "side" walks the player a quarter of the way round, "release" lets it go.
            root.then(CommandManager.literal("championface").then(CommandManager.argument("view",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String view=StringArgumentType.getString(c,"view");
                var list=w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,new Box(p.getPos(),p.getPos()).expand(96),com.aetheria.worldevents.ElementalChampions::champion);
                if(list.isEmpty())return 0;
                var champion=list.getFirst();
                if(view.equals("release")){champion.setAiDisabled(false);return 1;}
                Vec3d to=p.getPos().subtract(champion.getPos());to=new Vec3d(to.x,0,to.z);
                to=to.lengthSquared()<1e-4?new Vec3d(0,0,-1):to.normalize();
                if(view.equals("side"))to=new Vec3d(-to.z,0,to.x);
                else{
                    float facing=(float)Math.toDegrees(Math.atan2(to.z,to.x))-90F;
                    champion.getNavigation().stop();champion.setAiDisabled(true);champion.setVelocity(Vec3d.ZERO);
                    champion.refreshPositionAndAngles(champion.getX(),champion.getY(),champion.getZ(),facing,0);champion.setHeadYaw(facing);champion.setBodyYaw(facing);
                }
                Vec3d at=champion.getPos().add(to.multiply(4.5+champion.getWidth()));Vec3d look=champion.getPos().add(0,champion.getHeight()*.5,0).subtract(at.add(0,1.62,0));
                float yaw=(float)Math.toDegrees(Math.atan2(look.z,look.x))-90F,pitch=(float)-Math.toDegrees(Math.atan2(look.y,Math.sqrt(look.x*look.x+look.z*look.z)));
                p.networkHandler.requestTeleport(at.x,champion.getY(),at.z,yaw,pitch);
                Aetheria.LOGGER.info("[ElementalQA] {} view of {} ({}x{}) from {} blocks",view,champion.getName().getString(),champion.getWidth(),champion.getHeight(),Math.round(champion.getPos().distanceTo(at)*10)/10.0);return 1;})));
            root.then(CommandManager.literal("championcheck").then(CommandManager.argument("element",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var list=w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,new Box(p.getPos(),p.getPos()).expand(64),com.aetheria.worldevents.ElementalChampions::champion);
                var text=new StringBuilder();for(var champion:list)text.append(' ').append(champion.getName().getString()).append('(').append(Math.round(champion.getHealth())).append('/').append(Math.round(champion.getMaxHealth())).append(')');
                ElementalQaCommands.ok(!list.isEmpty()&&com.aetheria.worldevents.ElementalChampions.active()>=1&&list.getFirst().getMaxHealth()>=150,"championAwake",StringArgumentType.getString(c,"element"),text.toString().trim());return list.size();})));
            root.then(CommandManager.literal("championkill").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int n=0;
                for(var champion:w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,new Box(p.getPos(),p.getPos()).expand(96),com.aetheria.worldevents.ElementalChampions::champion)){champion.damage(p.getDamageSources().playerAttack(p),Float.MAX_VALUE);n++;}
                return n;}));
            root.then(CommandManager.literal("essencecheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int n=0;
                for(var item:w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(p.getPos(),p.getPos()).expand(48),v->com.aetheria.gear.ElementalGear.ESSENCES.containsValue(v.getStack().getItem()))){n+=item.getStack().getCount();item.discard();}
                ElementalQaCommands.ok(n>=2,"championLeavesEssence","essences="+n);return n;}));
            root.then(CommandManager.literal("stormcheck").then(CommandManager.argument("element",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String el=StringArgumentType.getString(c,"element");
                double own=com.aetheria.worldevents.WorldEvents.power(w,p.getPos(),el),other=com.aetheria.worldevents.WorldEvents.power(w,p.getPos(),el.equals("earth")?"air":"earth");
                ElementalQaCommands.ok(own>=1.19&&other<1.01&&!com.aetheria.worldevents.WorldEvents.at(w,p.getPos()).isEmpty(),"stormEmpowersItsElement",el+"=x"+own,"otherElement=x"+other,"event="+com.aetheria.worldevents.WorldEvents.at(w,p.getPos()));return 1;})));
            // An event of this kind is on somewhere within reach of the player (and, for the caravan, its people are there).
            root.then(CommandManager.literal("eventcheck").then(CommandManager.argument("kind",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String kind=StringArgumentType.getString(c,"kind");String found="";
                for(int dx=-72;dx<=72&&found.isEmpty();dx+=6)for(int dz=-72;dz<=72;dz+=6){String id=com.aetheria.worldevents.WorldEvents.at(w,p.getPos().add(dx,0,dz));if(id.contains(kind)){found=id+"@"+dx+","+dz;break;}}
                int traders=w.getEntitiesByClass(net.minecraft.entity.passive.WanderingTraderEntity.class,new Box(p.getPos(),p.getPos()).expand(72),v->v.isAlive()).size();
                // The caravan's raiders are creatures of the mod's own bestiary, not the game's pillagers.
                int raiders=w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,new Box(p.getPos(),p.getPos()).expand(72),v->v.isAlive()&&v.spec()!=null&&v.spec().hostile()).size();
                boolean people=!kind.equals("caravan")||traders>=1&&raiders>=3;
                ElementalQaCommands.ok(!found.isEmpty()&&com.aetheria.worldevents.WorldEvents.active()>=1&&people,"worldEventStarted",kind,"at="+(found.isEmpty()?"nowhere":found),"traders="+traders,"raiders="+raiders);return 1;})));
            // To the middle of an event, the way a player walks into it.
            root.then(CommandManager.literal("eventgo").then(CommandManager.argument("kind",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();var centre=com.aetheria.worldevents.WorldEvents.centre(w,StringArgumentType.getString(c,"kind"));
                if(centre==null){ElementalQaCommands.ok(false,"eventReached",StringArgumentType.getString(c,"kind"));return 0;}
                p.networkHandler.requestTeleport(centre.x+3,centre.y+.2,centre.z+3,135,10);return 1;})));
            // Fells what the event sent, by the player's hand (the event counts its own creatures, not who killed them).
            root.then(CommandManager.literal("eventkill").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int n=0;
                for(var mob:w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,new Box(p.getPos(),p.getPos()).expand(72),v->v.isAlive()&&v.getCommandTags().contains("aetheria_event")&&!com.aetheria.worldevents.ElementalChampions.champion(v))){mob.damage(p.getDamageSources().playerAttack(p),Float.MAX_VALUE);n++;}
                Aetheria.LOGGER.info("[ElementalQA] event creatures felled: {}",n);return n;}));
            // The rift after its three waves: closed by winning, and what it leaves lies where it stood.
            root.then(CommandManager.literal("riftcheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int essences=0,shards=0;
                for(var item:w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(p.getPos(),p.getPos()).expand(24),v->true)){
                    if(com.aetheria.gear.ElementalGear.ESSENCES.containsValue(item.getStack().getItem()))essences+=item.getStack().getCount();
                    if(item.getStack().isOf(net.minecraft.item.Items.ECHO_SHARD))shards+=item.getStack().getCount();
                    item.discard();
                }
                ElementalQaCommands.ok(com.aetheria.worldevents.WorldEvents.centre(w,"rift")==null&&shards>=1,"riftSealedByItsThreeWaves","riftStillOpen="+(com.aetheria.worldevents.WorldEvents.centre(w,"rift")!=null),"echoShards="+shards,"essences="+essences);return 1;}));
            // The caravan after its raiders fell: over, paid in emeralds, and the one who stood by it is a hero to merchants.
            root.then(CommandManager.literal("caravancheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int emeralds=0;
                for(var item:w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(p.getPos(),p.getPos()).expand(32),v->v.getStack().isOf(net.minecraft.item.Items.EMERALD))){emeralds+=item.getStack().getCount();item.discard();}
                boolean hero=p.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.HERO_OF_THE_VILLAGE),over=com.aetheria.worldevents.WorldEvents.centre(w,"caravan")==null;
                ElementalQaCommands.ok(over&&hero&&emeralds>=1,"caravanRescued","over="+over,"heroOfTheVillage="+hero,"emeralds="+emeralds);
                p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.HERO_OF_THE_VILLAGE);return 1;}));
            // The four inscriptions, cut into the piece each belongs to: what the player's gear gives must be what the rule says.
            root.then(CommandManager.literal("inscriptioncheck").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();boolean all=true;var text=new StringBuilder();
                var enchantments=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.ENCHANTMENT);
                var weapons=java.util.Map.of("earth","tectonic_hammer","fire","ember_catalyst","water","tide_trident","air","zephyr_blade");
                for(var cut:new java.util.TreeMap<>(com.aetheria.util.ElementalGearRules.ENCHANT_ELEMENT).entrySet()){
                    var entry=enchantments.getEntry(net.minecraft.util.Identifier.of("aetheria",cut.getKey())).orElse(null);boolean boots=cut.getKey().equals("zephyr_stride");
                    if(entry==null){all=false;text.append(' ').append(cut.getKey()).append("(not registered)");continue;}
                    var piece=new net.minecraft.item.ItemStack(boots?net.minecraft.item.Items.DIAMOND_BOOTS:net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",weapons.get(cut.getValue()))));
                    piece.addEnchantment(entry,2);
                    p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,boots?net.minecraft.item.ItemStack.EMPTY:piece);
                    p.equipStack(net.minecraft.entity.EquipmentSlot.FEET,boots?piece:net.minecraft.item.ItemStack.EMPTY);
                    double live=com.aetheria.gear.ElementalGear.power(p,cut.getValue()),rule=com.aetheria.util.ElementalGearRules.power(cut.getValue(),java.util.List.of(),false,boots?null:cut.getValue(),cut.getValue(),2);
                    boolean ok=Math.abs(live-rule)<1e-6&&live>1.07;all&=ok;text.append(' ').append(cut.getKey()).append("=x").append(live).append(ok?"":"(rule x"+rule+")");
                }
                p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,net.minecraft.item.ItemStack.EMPTY);p.equipStack(net.minecraft.entity.EquipmentSlot.FEET,net.minecraft.item.ItemStack.EMPTY);
                ElementalQaCommands.ok(all,"inscriptionsAddTheirPower",text.toString().trim());return 1;}));
            // The nine recipes of the elemental gear, as the running game loaded them.
            root.then(CommandManager.literal("recipecheck").executes(c->{
                var w=c.getSource().getPlayerOrThrow().getServerWorld();int found=0;var missing=new StringBuilder();
                for(String id:new String[]{"living_earth_ring","eternal_flame_ring","deep_tide_ring","gale_ring","convergence_mask","tectonic_hammer","ember_catalyst","tide_trident","zephyr_blade"}){
                    var recipe=w.getRecipeManager().get(net.minecraft.util.Identifier.of("aetheria",id));
                    if(recipe.isPresent()&&recipe.get().value().getResult(w.getRegistryManager()).isOf(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",id))))found++;else missing.append(' ').append(id);
                }
                ElementalQaCommands.ok(found==9,"elementalRecipesLoaded","recipes="+found+"/9"+missing);return 1;}));
            // Someone who is no part of the fight stands beside the player while a hostile elite casts on the player: the blow
            // that lands in that circle must reach the bystander too (it used to look for players only).
            root.then(CommandManager.literal("bystander").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var golem=EntityType.IRON_GOLEM.create(w);if(golem==null)return 0;
                golem.setAiDisabled(true);golem.setPersistent();golem.setSilent(true);golem.addCommandTag("elementalqa");
                golem.refreshPositionAndAngles(p.getX()+1.6,p.getY(),p.getZ()+.5,180,0);w.spawnEntity(golem);bystander=golem;bystanderHealth=golem.getHealth();
                var spec=CreatureCatalog.SPECS.stream().filter(s->s.elite()&&s.movement().equals("ground")).findFirst().orElse(null);if(spec==null)return 0;
                var mob=CreatureCatalog.TYPES.get(spec.id()).create(w);if(mob==null)return 0;
                mob.refreshPositionAndAngles(p.getX(),p.getY(),p.getZ()+9,180,0);mob.initialize(w,w.getLocalDifficulty(mob.getBlockPos()),SpawnReason.COMMAND,null);mob.setPersistent();mob.addCommandTag("elementalqa");
                w.spawnEntity(mob);mob.setTarget(p);caster=mob;
                Aetheria.LOGGER.info("[ElementalQA] bystander golem beside the player, {} ({}) set on the player from nine blocks",spec.id(),spec.ability());return 1;}));
            root.then(CommandManager.literal("bystandercheck").executes(c->{
                boolean hurt=bystander!=null&&(!bystander.isAlive()||bystander.getHealth()<bystanderHealth);int casts=caster==null?-1:caster.spellsCast();
                ElementalQaCommands.ok(hurt,"mobAbilityReachesABystander","golemHealth="+bystanderHealth+"→"+(bystander==null?"none":bystander.isAlive()?bystander.getHealth():0),"spellsCastByTheElite="+casts);
                if(bystander!=null)bystander.discard();if(caster!=null)caster.discard();bystander=null;caster=null;return 1;}));
            root.then(CommandManager.literal("eventsover").executes(c->{
                ElementalQaCommands.ok(com.aetheria.worldevents.WorldEvents.active()==0,"worldEventsStopCleanly","events="+com.aetheria.worldevents.WorldEvents.active(),"champions="+com.aetheria.worldevents.ElementalChampions.active());return 1;}));
            // The cave pieces set down in water the way generation sets them (their pool entry, with its own liquid rule):
            // nothing in them may come out waterlogged that is not waterlogged when they are set down dry. The control is the
            // same template through the plain placement, which does soak it, so the check would see the old defect.
            root.then(CommandManager.literal("floodpieces").executes(c->{
                var w=c.getSource().getPlayerOrThrow().getServerWorld();var manager=w.getStructureTemplateManager();
                var pools=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.TEMPLATE_POOL);boolean all=true;var text=new StringBuilder();
                for(String name:new String[]{"caves_lookout","caves_ruin","caves_sanctuary","caves_vault","caves_waystation","caves_workshop"}){
                    var id=net.minecraft.util.Identifier.of("aetheria","regional/"+name);var pool=pools.get(id);
                    if(pool==null){all=false;text.append(' ').append(name).append("(no pool)");continue;}
                    var element=pool.getRandomElement(w.random);BlockPos at=new BlockPos(40,FLOOR+30,-60);
                    var box=element.getBoundingBox(manager,at,net.minecraft.util.BlockRotation.NONE);
                    int[] dry=piece(w,element,null,at,box,false),wet=piece(w,element,null,at,box,true),soaked=piece(w,null,manager.getTemplateOrBlank(id),at,box,true);
                    boolean ok=dry[1]>0&&wet[0]==dry[0]&&soaked[0]>dry[0];all&=ok;
                    text.append(' ').append(name).append("(loggable=").append(dry[1]).append(" dry=").append(dry[0]).append(" inWater=").append(wet[0]).append(" plainPlacement=").append(soaked[0]).append(ok?")":" WRONG)");
                }
                ElementalQaCommands.ok(all,"cavePiecesStayDryInWater",text.toString().trim());return 1;}));
            root.then(CommandManager.literal("report").executes(c->{Aetheria.LOGGER.info("[ElementalQA] behaviour {}",reports(TRACKS));return 1;}));
            root.then(CommandManager.literal("clear").executes(c->{
                for(var t:TRACKS)t.entity.discard();TRACKS.clear();if(foe!=null){foe.discard();foe=null;}
                var w=c.getSource().getPlayerOrThrow().getServerWorld();
                for(var x:w.getEntitiesByClass(HuskEntity.class,new Box(-40,FLOOR-20,-40,40,FLOOR+40,60),v->v.getCommandTags().contains("elementalqa")))x.discard();
                return 1;}));
            d.register(root);
        });
    }
    /** Mana and vigor to the brim before a paid action, as the class QA does. */
    private static final class ResourceServiceRefill { static void refill(net.minecraft.server.network.ServerPlayerEntity p){com.aetheria.resources.ResourceService.refill(p);} }
    private MobBehaviourQa(){}
}
