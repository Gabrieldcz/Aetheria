package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.entity.EarthBoulderEntity;
import com.aetheria.resources.ResourceService;
import com.aetheria.resources.ResourcesAttachment;
import com.aetheria.skills.PlayerSkillData;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.skills.SkillService;
import com.aetheria.stats.PlayerStats;
import com.aetheria.stats.StatsService;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.LineageRules;
import com.aetheria.util.QaCounters;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.CreatureCatalog;
import com.aetheria.worldcontent.ElementalTerrainService;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.List;

/**
 * {@code /elementalqa ...}: the server half of the isolated QA scenario for the elemental classes, the terrain
 * service, the new lineages and the creature AI. Registered only with {@code -Daetheria.isolatedQa=true
 * -Daetheria.elementalQa=true} in a development environment; every line it logs starts with {@code [ElementalQA]} and
 * says PASS or FAIL, so the run is judged from the log and not from memory.
 */
public final class ElementalQaCommands {
    private static final int X0=-14,X1=14,Z0=-8,Z1=32,FLOOR=109;
    private static int pass,fail;private static int[] snapshot=new int[0];
    private static Vec3d mark=Vec3d.ZERO;private static float healthMark;
    static void ok(boolean ok,String what,Object... detail){
        String text=what+(detail.length==0?"":" "+String.join(" ",java.util.Arrays.stream(detail).map(String::valueOf).toList()));
        if(ok){pass++;Aetheria.LOGGER.info("[ElementalQA] PASS {}",text);}else{fail++;Aetheria.LOGGER.error("[ElementalQA] FAIL {}",text);}
    }
    /** Every block of the platform and of the air over it, in a fixed order. */
    private static int[] capture(ServerWorld w){
        var out=new int[11*(X1-X0+1)*(Z1-Z0+1)];int i=0;var m=new BlockPos.Mutable();
        for(int y=FLOOR-2;y<=FLOOR+8;y++)for(int x=X0;x<=X1;x++)for(int z=Z0;z<=Z1;z++)out[i++]=net.minecraft.block.Block.getRawIdFromState(w.getBlockState(m.set(x,y,z)));
        return out;
    }
    private static String name(int raw){return net.minecraft.registry.Registries.BLOCK.getId(net.minecraft.block.Block.getStateFromRawId(raw).getBlock()).getPath();}
    /** "3 changed: (0,109,3) grass_block→dirt ..." or an empty string when the platform is block for block what it was. */
    private static String differences(int[] before,int[] now){
        if(before.length!=now.length)return "no snapshot";
        int n=0,i=0;var text=new StringBuilder();
        for(int y=FLOOR-2;y<=FLOOR+8;y++)for(int x=X0;x<=X1;x++)for(int z=Z0;z<=Z1;z++,i++)if(before[i]!=now[i]){n++;if(n<=8)text.append(" (").append(x).append(',').append(y).append(',').append(z).append(") ").append(name(before[i])).append("→").append(name(now[i]));}
        return n==0?"":n+" changed:"+text;
    }
    private static void clean(ServerPlayerEntity p){
        ClassCombat.cancelActions(p);
        p.setAttached(CharacterService.PROFILE,CharacterProfile.empty());SkillService.applyToggleModifiers(p,false);SkillDataAttachment.set(p,PlayerSkillData.starting());StatsService.set(p,PlayerStats.STARTING);
    }
    public static void init(){MobBehaviourQa.init();CommandRegistrationCallback.EVENT.register((d,r,e)->{
        var root=CommandManager.literal("elementalqa").requires(s->s.hasPermissionLevel(4));
        root.then(CommandManager.literal("arena").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();var m=new BlockPos.Mutable();
            for(int x=X0;x<=X1;x++)for(int z=Z0;z<=Z1;z++){
                w.setBlockState(m.set(x,FLOOR-2,z),Blocks.STONE.getDefaultState(),2);w.setBlockState(m.set(x,FLOOR-1,z),Blocks.DIRT.getDefaultState(),2);w.setBlockState(m.set(x,FLOOR,z),Blocks.GRASS_BLOCK.getDefaultState(),2);
                for(int y=FLOOR+1;y<=FLOOR+14;y++)if(!w.getBlockState(m.set(x,y,z)).isAir())w.setBlockState(m,Blocks.AIR.getDefaultState(),2);
            }
            p.teleport(w,.5,FLOOR+1,.5,0,0);pass=fail=0;QaCounters.clear();
            Aetheria.LOGGER.info("[ElementalQA] arena built {}x{} at y={}",X1-X0+1,Z1-Z0+1,FLOOR);return 1;}));
        root.then(CommandManager.literal("snapshot").executes(c->{snapshot=capture(c.getSource().getPlayerOrThrow().getServerWorld());return 1;}));
        // Nothing an ability changed is left behind once its blocks have run out.
        root.then(CommandManager.literal("intact").then(CommandManager.argument("label",StringArgumentType.word()).executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();String changed=differences(snapshot,capture(w));
            ok(changed.isEmpty()&&ElementalTerrainService.active()==0,"terrainRestored",StringArgumentType.getString(c,"label"),"tracked="+ElementalTerrainService.active(),"sameBlocks="+changed.isEmpty(),changed);return 1;})));
        root.then(CommandManager.literal("blocks").then(CommandManager.argument("label",StringArgumentType.word()).then(CommandManager.argument("min",IntegerArgumentType.integer(0)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();int n=ElementalTerrainService.owned(p.getUuid());
            ok(n>=IntegerArgumentType.getInteger(c,"min"),"conjuredBlocks",StringArgumentType.getString(c,"label"),"standing="+n);return n;}))));
        root.then(CommandManager.literal("planks").executes(c->{var w=c.getSource().getPlayerOrThrow().getServerWorld();for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++)w.setBlockState(new BlockPos(x,FLOOR,z),Blocks.OAK_PLANKS.getDefaultState(),2);return 1;}));
        root.then(CommandManager.literal("grass").executes(c->{var w=c.getSource().getPlayerOrThrow().getServerWorld();for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++)w.setBlockState(new BlockPos(x,FLOOR,z),Blocks.GRASS_BLOCK.getDefaultState(),2);return 1;}));
        // On a man-made floor the rock is a copy of the floor and the floor is not opened.
        root.then(CommandManager.literal("plankcheck").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();boolean whole=true;
            for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++)whole&=w.getBlockState(new BlockPos(x,FLOOR,z)).isOf(Blocks.OAK_PLANKS);
            var rocks=w.getEntitiesByClass(EarthBoulderEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->true);
            boolean copy=!rocks.isEmpty()&&rocks.getFirst().blockState().isOf(Blocks.OAK_PLANKS);
            ok(whole&&copy&&ElementalTerrainService.active()==0,"rockOnPlanksIsACopy","floorWhole="+whole,"rockShowsPlanks="+copy,"rocks="+rocks.size());return 1;}));
        // On natural ground the block is really taken (and tracked for restoration).
        root.then(CommandManager.literal("rockcheck").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var rocks=w.getEntitiesByClass(EarthBoulderEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->true);
            int holes=0,crept=0;
            for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++){
                var hole=new BlockPos(x,FLOOR,z);if(!w.getBlockState(hole).isAir())continue;
                holes++;
                // What the game does now and then while a hole stands open: grass creeps onto the earth at its bottom. Done
                // here every time, so the check of the restored ground that follows always meets it.
                if(w.getBlockState(hole.down()).isOf(Blocks.DIRT)){w.setBlockState(hole.down(),Blocks.GRASS_BLOCK.getDefaultState(),2);crept++;}
            }
            boolean grass=!rocks.isEmpty()&&rocks.getFirst().blockState().isOf(Blocks.GRASS_BLOCK);
            ok(holes==1&&grass&&ElementalTerrainService.active()>=1,"rockTornFromTheGround","holes="+holes,"rockShowsGrass="+grass,"tracked="+ElementalTerrainService.active(),"grassCreptUnderTheHole="+crept);return 1;}));
        // A skeleton's arrow at the caster, for the deflecting gust.
        root.then(CommandManager.literal("arrow").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var owner=w.getEntitiesByClass(ZombieEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->v.getCommandTags().contains("classqa")).stream().findFirst().orElse(null);
            // From the caster's front right, clear of the line of targets, slow and level so it is still in the air
            // when the gust goes off.
            var arrow=new ArrowEntity(w,6.5,p.getEyeY(),5.5,new ItemStack(Items.ARROW),null);if(owner!=null)arrow.setOwner(owner);arrow.setNoGravity(true);
            Vec3d to=p.getEyePos().subtract(arrow.getPos()).normalize();arrow.setVelocity(to.x,to.y,to.z,.3F,0);arrow.addCommandTag("elementalqa");w.spawnEntity(arrow);return 1;}));
        root.then(CommandManager.literal("deflected").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var arrows=w.getEntitiesByClass(ArrowEntity.class,new Box(X0-8,FLOOR-2,Z0-8,X1+8,FLOOR+30,Z1+16),v->v.getCommandTags().contains("elementalqa"));
            boolean mine=QaCounters.get("deflected_owned")>0||arrows.stream().anyMatch(a->a.getOwner()==p);
            ok(QaCounters.get("deflected")>0&&mine,"arrowTurnedBackAndCredited","deflections="+QaCounters.get("deflected"),"ownerIsCaster="+mine);arrows.forEach(net.minecraft.entity.Entity::discard);return 1;}));
        root.then(CommandManager.literal("counter").then(CommandManager.argument("key",StringArgumentType.word()).then(CommandManager.argument("min",IntegerArgumentType.integer(0)).executes(c->{
            String key=StringArgumentType.getString(c,"key");int n=QaCounters.get(key);ok(n>=IntegerArgumentType.getInteger(c,"min"),"counter",key+"="+n);return n;}))));
        root.then(CommandManager.literal("counters").executes(c->{Aetheria.LOGGER.info("[ElementalQA] counters {}",QaCounters.all());return 1;}));
        // A conjured block is worth nothing and stays where it is: no drops by any road, no piston carries it off, and a
        // player who mines it gets the ground back as it was, not an item. A plain dirt block beside it is the control.
        root.then(CommandManager.literal("conjured").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();BlockPos wall=null;
            for(BlockPos at:BlockPos.iterate(-6,FLOOR+1,1,6,FLOOR+3,8))if(ElementalTerrainService.isTemp(w,at)){wall=at.toImmutable();break;}
            if(wall==null){ok(false,"conjuredBlockIsWorthless","no conjured block standing");return 0;}
            var state=w.getBlockState(wall);
            var control=new BlockPos(10,FLOOR+1,-6);w.setBlockState(control,Blocks.DIRT.getDefaultState(),2);
            var loot=new net.minecraft.loot.context.LootContextParameterSet.Builder(w).add(net.minecraft.loot.context.LootContextParameters.ORIGIN,Vec3d.ofCenter(wall)).add(net.minecraft.loot.context.LootContextParameters.TOOL,ItemStack.EMPTY);
            var plain=new net.minecraft.loot.context.LootContextParameterSet.Builder(w).add(net.minecraft.loot.context.LootContextParameters.ORIGIN,Vec3d.ofCenter(control)).add(net.minecraft.loot.context.LootContextParameters.TOOL,ItemStack.EMPTY);
            int drops=state.getDroppedStacks(loot).size(),plainDrops=Blocks.DIRT.getDefaultState().getDroppedStacks(plain).size();
            boolean pushed=net.minecraft.block.PistonBlock.isMovable(state,w,wall,net.minecraft.util.math.Direction.NORTH,false,net.minecraft.util.math.Direction.NORTH);
            boolean plainPushed=net.minecraft.block.PistonBlock.isMovable(Blocks.DIRT.getDefaultState(),w,control,net.minecraft.util.math.Direction.NORTH,false,net.minecraft.util.math.Direction.NORTH);
            int before=ElementalTerrainService.active();
            p.interactionManager.tryBreakBlock(wall);
            int items=w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(wall).expand(3),v->v.age<5).size();
            boolean gone=!ElementalTerrainService.isTemp(w,wall)&&w.getBlockState(wall).isAir()&&ElementalTerrainService.active()==before-1;
            w.setBlockState(control,Blocks.AIR.getDefaultState(),2);
            ok(drops==0&&plainDrops>0&&!pushed&&plainPushed&&gone&&items==0,"conjuredBlockIsWorthless","block="+Registries.BLOCK.getId(state.getBlock()).getPath(),"drops="+drops+" (plain dirt "+plainDrops+")",
                "pistonMoves="+pushed+" (plain dirt "+plainPushed+")","minedAway="+gone,"itemsOnTheGround="+items);return 1;}));
        // A walled lane from the hunter to the player, exactly as wide as a wide earth wall: nothing can walk round.
        root.then(CommandManager.literal("corridor").then(CommandManager.argument("build",com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();var block=com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"build")?Blocks.STONE_BRICKS.getDefaultState():Blocks.AIR.getDefaultState();
            for(int y=FLOOR+1;y<=FLOOR+5;y++){
                for(int z=-3;z<=21;z++){w.setBlockState(new BlockPos(-4,y,z),block,2);w.setBlockState(new BlockPos(4,y,z),block,2);}
                for(int x=-4;x<=4;x++){w.setBlockState(new BlockPos(x,y,-3),block,2);w.setBlockState(new BlockPos(x,y,21),block,2);}
            }
            return 1;})));
        // The profile's two ability sets as the server holds them.
        root.then(CommandManager.literal("slot").then(CommandManager.argument("index",IntegerArgumentType.integer(0,CharacterProfile.SLOTS-1)).then(CommandManager.argument("ability",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();int i=IntegerArgumentType.getInteger(c,"index");String want=StringArgumentType.getString(c,"ability"),have=CharacterService.get(p).slots().get(i);
            ok(have.equals(want)&&CharacterService.get(p).slots().size()==CharacterProfile.SLOTS,"abilitySlot","slot="+i,"holds="+(have.isEmpty()?"(empty)":have),"slots="+CharacterService.get(p).slots().size());return 1;}))));
        // What the client driver saw with its own eyes (lock-on, floating numbers) is filed with everything else.
        root.then(CommandManager.literal("client").then(CommandManager.argument("label",StringArgumentType.word()).then(CommandManager.argument("ok",com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c->{
            ok(com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"ok"),"client",StringArgumentType.getString(c,"label"));return 1;}))));
        root.then(CommandManager.literal("mark").executes(c->{mark=c.getSource().getPlayerOrThrow().getPos();return 1;}));
        root.then(CommandManager.literal("moved").then(CommandManager.argument("label",StringArgumentType.word()).then(CommandManager.argument("min",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();double gone=p.getPos().distanceTo(mark);
            ok(gone>=com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"min"),"playerMoved",StringArgumentType.getString(c,"label"),"distance="+Math.round(gone*100)/100.0);return 1;}))));
        // The dodge through the real damage pipeline: a mob's blow inside the window passes through, a fall does not,
        // and (hitnow, a second later) the same blow lands once the window is over. Needs survival mode.
        root.then(CommandManager.literal("dodgehit").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var foe=net.minecraft.entity.EntityType.HUSK.create(w);if(foe==null)return 0;
            foe.refreshPositionAndAngles(p.getX(),p.getY(),p.getZ()+6,180,0);foe.setAiDisabled(true);foe.setSilent(true);foe.setPersistent();foe.addCommandTag("elementalqa");foe.addCommandTag("dodgefoe");w.spawnEntity(foe);
            p.setHealth(p.getMaxHealth());p.timeUntilRegen=0;ResourceService.refill(p);float before=p.getHealth();int avoided=QaCounters.get("dodge_avoided"),dodges=QaCounters.get("dodge");
            Dodge.handle(p,0,0);
            boolean struck=p.damage(p.getDamageSources().mobAttack(foe),4);float afterBlow=p.getHealth();
            boolean fell=p.damage(p.getDamageSources().fall(),2);healthMark=p.getHealth();
            ok(QaCounters.get("dodge")==dodges+1&&Dodge.dodging(p)&&!struck&&afterBlow==before&&QaCounters.get("dodge_avoided")==avoided+1&&fell&&healthMark<before,"dodgeLetsTheBlowThrough",
                "dodged="+(QaCounters.get("dodge")-dodges),"blowLanded="+struck,"health="+before+"→"+afterBlow,"fallStillHurts="+fell+" ("+healthMark+")");return 1;}));
        root.then(CommandManager.literal("hitnow").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var foe=w.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class,new Box(X0-8,FLOOR-2,Z0-8,X1+8,FLOOR+20,Z1+8),v->v.getCommandTags().contains("dodgefoe")).stream().findFirst().orElse(null);
            if(foe==null){ok(false,"dodgeWindowEnds","no foe");return 0;}
            p.timeUntilRegen=0;float before=p.getHealth();boolean struck=p.damage(p.getDamageSources().mobAttack(foe),4);
            ok(!Dodge.dodging(p)&&struck&&p.getHealth()<before,"dodgeWindowEnds","blowLanded="+struck,"health="+before+"→"+p.getHealth());foe.discard();return 1;}));
        // For the aim lock: something of the player's own and a bystander (neither may be locked), then three foes in a row.
        root.then(CommandManager.literal("friends").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var wolf=net.minecraft.entity.EntityType.WOLF.create(w);
            if(wolf!=null){wolf.refreshPositionAndAngles(.5,FLOOR+1,3.5,180,0);wolf.setOwner(p);wolf.setTamed(true,true);wolf.setAiDisabled(true);wolf.setPersistent();wolf.addCommandTag("elementalqa");w.spawnEntity(wolf);}
            var villager=net.minecraft.entity.EntityType.VILLAGER.create(w);
            if(villager!=null){villager.refreshPositionAndAngles(2.5,FLOOR+1,4.5,180,0);villager.setAiDisabled(true);villager.setPersistent();villager.addCommandTag("elementalqa");w.spawnEntity(villager);}
            return 1;}));
        root.then(CommandManager.literal("lineup").executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();
            for(double x:new double[]{-3.5,.5,4.5}){var mob=net.minecraft.entity.EntityType.HUSK.create(w);if(mob==null)continue;
                mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(500);mob.setHealth(500);mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");mob.refreshPositionAndAngles(x,FLOOR+1,6.5,180,0);w.spawnEntity(mob);}
            return 1;}));
        // A creature of the mod hunting the player: an ordinary brawler, or an elite heavy enough to break a wall.
        root.then(CommandManager.literal("hunter").then(CommandManager.argument("kind",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String kind=StringArgumentType.getString(c,"kind");boolean elite=kind.equals("elite"),leaper=kind.equals("leaper"),flyer=kind.equals("flyer");
            var spec=CreatureCatalog.SPECS.stream().filter(s->flyer?s.movement().equals("fly")&&s.role().equals("hostile")&&s.ability().equals("sting")
                :s.movement().equals("ground")&&(elite?s.elite():s.role().equals("hostile")&&s.health()<60&&s.width()<1.3
                &&(leaper?s.ability().equals("leap"):List.of("bite","claw","venom","sting").contains(s.ability())))).findFirst().orElse(null);
            if(spec==null){ok(false,"hunterSpecies",kind);return 0;}
            AetherCreatureEntity mob=CreatureCatalog.TYPES.get(spec.id()).create(w);if(mob==null)return 0;
            mob.refreshPositionAndAngles(.5,FLOOR+(flyer?6:1),14.5,180,0);mob.initialize(w,w.getLocalDifficulty(mob.getBlockPos()),SpawnReason.COMMAND,null);mob.setPersistent();mob.addCommandTag("elementalqa");
            w.spawnEntity(mob);mob.setTarget(p);
            Aetheria.LOGGER.info("[ElementalQA] hunter {} ({}, {} hp, ability {}) set on {}",spec.id(),spec.role(),spec.health(),spec.ability(),p.getName().getString());return 1;})));
        // A pool that hurts to stand in, laid under the hunter exactly as a burning ability registers one.
        root.then(CommandManager.literal("hazard").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var mob=w.getEntitiesByClass(AetherCreatureEntity.class,new Box(X0-8,FLOOR-2,Z0-8,X1+8,FLOOR+20,Z1+8),v->v.getCommandTags().contains("elementalqa")&&v.isAlive()).stream().findFirst().orElse(null);
            if(mob==null){ok(false,"hazardLaid","no hunter");return 0;}
            com.aetheria.util.HazardZones.add(w,mob.getPos(),4,200,p.getUuid(),false);
            Aetheria.LOGGER.info("[ElementalQA] hazard laid under {} at {}",mob.spec().id(),mob.getBlockPos().toShortString());return 1;}));
        root.then(CommandManager.literal("clearmobs").executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();int n=0;
            for(var m:w.getEntitiesByClass(AetherCreatureEntity.class,new Box(X0-40,FLOOR-20,Z0-40,X1+40,FLOOR+40,Z1+40),v->v.getCommandTags().contains("elementalqa"))){m.discard();n++;}
            return n;}));
        root.then(CommandManager.literal("health").then(CommandManager.argument("label",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();
            Aetheria.LOGGER.info("[ElementalQA] health {} {}/{} absorption={}",StringArgumentType.getString(c,"label"),p.getHealth(),p.getMaxHealth(),p.getAbsorptionAmount());return 1;})));
        // The absorption abilities promise is really granted (it was silently zero before the fix in ClassCombat.absorb).
        root.then(CommandManager.literal("absorption").then(CommandManager.argument("min",IntegerArgumentType.integer(1)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();ok(p.getAbsorptionAmount()>=IntegerArgumentType.getInteger(c,"min"),"absorptionGranted","amount="+p.getAbsorptionAmount());return 1;})));
        root.then(CommandManager.literal("lineage").then(CommandManager.argument("id",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();String id=StringArgumentType.getString(c,"id");clean(p);
            ok(CharacterService.create(p,"warrior",id),"lineageCreated",id);return 1;})));
        // A character of a given class and lineage, made the way the creation screen makes it (for the story dialogues).
        root.then(CommandManager.literal("character").then(CommandManager.argument("vocation",StringArgumentType.word()).then(CommandManager.argument("lineage",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();String vocation=StringArgumentType.getString(c,"vocation"),lineage=StringArgumentType.getString(c,"lineage");clean(p);
            ok(CharacterService.create(p,vocation,lineage),"characterCreated",vocation,lineage);return 1;}))));
        root.then(CommandManager.literal("lineagecheck").then(CommandManager.argument("id",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();String id=StringArgumentType.getString(c,"id");
            switch(id){
                case "cinderborn" -> ok(Math.abs(p.getAttributeValue(EntityAttributes.GENERIC_BURNING_TIME)-.5)<1e-6,"lineage",id,"burningTime="+p.getAttributeValue(EntityAttributes.GENERIC_BURNING_TIME));
                case "terran" -> {var armor=p.getAttributeInstance(EntityAttributes.GENERIC_ARMOR).getModifier(Identifier.of("aetheria","lineage/terran"));
                    ok(armor!=null&&armor.value()==LineageRules.TERRAN_ARMOR&&Lineages.grounded(p),"lineage",id,"grounded="+Lineages.grounded(p),"armorBonus="+(armor==null?0:armor.value()),"knockbackResistance="+p.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE));}
                case "atlantean" -> ok(p.getAttributeValue(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY)>=LineageRules.ATLANTEAN_SWIM-1e-6&&p.getAttributeValue(EntityAttributes.GENERIC_OXYGEN_BONUS)>=LineageRules.ATLANTEAN_BREATH,"lineage",id,
                    "swim="+p.getAttributeValue(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY),"oxygen="+p.getAttributeValue(EntityAttributes.GENERIC_OXYGEN_BONUS));
                case "zephyr" -> {var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).getModifier(Identifier.of("aetheria","lineage/zephyr"));
                    ok(speed!=null&&p.getAttributeValue(EntityAttributes.GENERIC_JUMP_STRENGTH)>=.42+LineageRules.ZEPHYR_JUMP-1e-6,"lineage",id,"speedBonus="+(speed==null?0:speed.value()),"jump="+p.getAttributeValue(EntityAttributes.GENERIC_JUMP_STRENGTH));}
                case "echoborn" -> {
                    // Empty the mana, set off the return a reaction gives, and read it back.
                    double max=ResourceService.maxMana(p);var res=ResourcesAttachment.get(p);ResourcesAttachment.set(p,res.withMana(0,max));
                    Lineages.reacted(p,p.getServerWorld().getTime()+1000);double got=ResourcesAttachment.get(p).mana();
                    ok(Math.abs(got-max*LineageRules.ECHO_MANA)<.5,"lineage",id,"manaReturned="+got,"of="+max);}
                case "titanborn" -> {var hp=p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).getModifier(Identifier.of("aetheria","lineage/titanborn"));
                    ok(hp!=null&&hp.value()==LineageRules.TITAN_HEALTH,"lineage",id,"maxHealth="+p.getMaxHealth(),"bonus="+(hp==null?0:hp.value()));}
                default -> ok(false,"lineage",id,"unknown");
            }
            return 1;})));
        // Every one of the 42 elemental abilities ran its own server execution during this run.
        root.then(CommandManager.literal("finish").executes(c->{
            var executed=ClassCombat.debugExecuted();int done=0;var missing=new java.util.ArrayList<String>();
            for(var a:CharacterCatalog.abilities())if(AbilityMath.ELEMENTAL.contains(a.effect())){if(executed.contains(a.id()))done++;else missing.add(a.id());}
            ok(done==42,"elementalAbilitiesExecuted",done+"/42",missing.isEmpty()?"":"missing="+missing);
            Aetheria.LOGGER.info("[ElementalQA] reactions {}",ClassCombat.debugReactions());
            Aetheria.LOGGER.info("[ElementalQA] counters {}",QaCounters.all());
            if(fail==0)Aetheria.LOGGER.info("[ElementalQA] COMPLETE PASS checks={}",pass);else Aetheria.LOGGER.error("[ElementalQA] COMPLETE FAIL passed={} failed={}",pass,fail);
            return fail==0?1:0;}));
        d.register(root);
    });}
    private ElementalQaCommands(){}
}
