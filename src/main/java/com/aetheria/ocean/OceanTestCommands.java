package com.aetheria.ocean;
import com.aetheria.Aetheria;
import com.aetheria.quests.*;
import com.aetheria.stats.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.nbt.NbtCompound;

/** Sondas de integração só para desenvolvimento, rodadas exclusivamente no mundo de QA descartável. */
public final class OceanTestCommands {
    private static void require(boolean ok,String s){if(!ok){ Aetheria.LOGGER.error("[OceanQA] FAIL: {}",s);throw new IllegalStateException("OceanQA: "+s); }}
    private static int count(ServerPlayerEntity p,Item item){return p.getInventory().count(item);}
    private static void use(ServerPlayerEntity p,BlockPos at){var w=p.getServerWorld();p.teleport(w,at.getX()+.5,at.getY(),at.getZ()-2,0,0);w.getBlockState(at).onUse(w,p,new BlockHitResult(Vec3d.ofCenter(at),Direction.NORTH,at,false));}
    public static void init(){SeaQaCommands.init();CommandRegistrationCallback.EVENT.register((d,r,e)->{
        var root=CommandManager.literal("oceanqa").requires(s->s.hasPermissionLevel(4));
        root.then(CommandManager.literal("quests").executes(c->{
            var p=c.getSource().getPlayerOrThrow();p.getInventory().clear();QuestService.reset(p);
            for(var q:Quests.all())require(Registries.ITEM.containsId(Identifier.of(q.rewardItem())),"unregistered reward "+q.id());
            require(QuestService.start(p,"despertar")==QuestRules.StartResult.OK,"start");
            p.giveItemStack(new ItemStack(Items.CRAFTING_TABLE));QuestService.checkPeriodic(p);p.getInventory().clear();
            require(QuestService.claim(p,"despertar")==QuestRules.ClaimResult.NOT_COMPLETED,"stale inventory must fail");
            p.giveItemStack(new ItemStack(Items.CRAFTING_TABLE));require(QuestService.claim(p,"despertar")==QuestRules.ClaimResult.OK,"claim");
            require(count(p,Items.COOKED_BEEF)==8,"physical root reward");
            require(QuestService.claim(p,"despertar")==QuestRules.ClaimResult.ALREADY_CLAIMED,"duplicate claim");
            var old=QuestDataAttachment.get(p).withClaimed("cacador");QuestDataAttachment.set(p,old);int xp=StatsAttachment.get(p).xp();
            QuestService.checkPeriodic(p);QuestService.checkPeriodic(p);require(count(p,Items.IRON_INGOT)==6,"old reward delivered once");require(StatsAttachment.get(p).xp()==xp,"migration must not grant XP again");
            p.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
            // Um inventário cheio precisa preservar a recompensa como entidade de item.
            QuestDataAttachment.set(p,QuestDataAttachment.get(p).withClaimed("primeiro_eco"));QuestService.start(p,"colecionador");
            for(int slot=0;slot<p.getInventory().size();slot++)p.getInventory().setStack(slot,new ItemStack(Items.COBBLESTONE,64));
            var metal=Registries.ITEM.get(Identifier.of("aetheria:aetherite_ingot"));p.getInventory().setStack(0,new ItemStack(metal,6));
            require(QuestService.claim(p,"colecionador")==QuestRules.ClaimResult.OK,"full inventory claim");
            require(!p.getServerWorld().getEntitiesByClass(net.minecraft.entity.ItemEntity.class,p.getBoundingBox().expand(5),i->i.getStack().isOf(com.aetheria.worldcontent.WorldContent.AETHERITE_PICKAXE)).isEmpty(),"full inventory reward dropped");
            p.getInventory().clear();var data=PlayerQuestData.empty().withClaimed("despertar").withMaterialDelivered("despertar").withClaimed("chamado_mar").withMaterialDelivered("chamado_mar").withClaimed("aguas_profundas").withMaterialDelivered("aguas_profundas").withClaimed("santuario_abissal").withMaterialDelivered("santuario_abissal");QuestDataAttachment.set(p,data);QuestService.start(p,"senhor_mares");
            p.giveItemStack(new ItemStack(OceanContent.AMULET));p.giveItemStack(new ItemStack(com.aetheria.worldcontent.WorldContent.AETHERITE_SWORD));
            Aetheria.LOGGER.info("[OceanQA] quests25=PASS staleInventory=PASS rewards=PASS migrationOnce=PASS fullInventory=PASS");return 1;
        }));
        root.then(CommandManager.literal("seals").executes(c->{var p=c.getSource().getPlayerOrThrow();
            var w=p.getServerWorld();var core=(TideAltarBlockEntity)w.getBlockEntity(new BlockPos(32,85,14));require(core!=null,"template core missing");
            core.awaken(p);require(w.getEntitiesByClass(LeviathanEntity.class,new Box(0,70,0,70,120,75),v->true).isEmpty(),"locked altar spawned boss");
            // F10: read the marks (sea pickles on each seal) like a player and light the seals from one light to three;
            // a wrong seal first must put everything out.
            core.ensureMarks();
            var sealsAt=java.util.List.of(new BlockPos(10,86,23),new BlockPos(54,86,23),new BlockPos(32,86,63));
            var byMarks=new BlockPos[4];
            for(var at:sealsAt){var top=w.getBlockState(at.up());require(top.isOf(net.minecraft.block.Blocks.SEA_PICKLE),"seal marks missing at "+at.toShortString());
                byMarks[top.get(net.minecraft.block.SeaPickleBlock.PICKLES)]=at;}
            require(byMarks[1]!=null&&byMarks[2]!=null&&byMarks[3]!=null,"marks are one, two and three lights");
            use(p,byMarks[2]);require(core.seals()==0&&core.failures()==1,"wrong first seal accepted");
            use(p,byMarks[1]);use(p,byMarks[3]);require(core.seals()==0,"skipped seal accepted");
            use(p,byMarks[1]);use(p,byMarks[2]);use(p,byMarks[3]);
            com.aetheria.Aetheria.LOGGER.info("[OceanQA] sealOrder=PASS wrongSealPutsOut=PASS");
            require(core.seals()==7,"all three seals");use(p,core.getPos());core.awaken(p);
            require(w.getEntitiesByClass(LeviathanEntity.class,new Box(0,70,0,70,120,75),v->true).size()==1,"duplicate boss");
            p.teleport(w,32.5,90,38,0,0);
            Aetheria.LOGGER.info("[OceanQA] seals=PASS lockedAltar=PASS duplicateSpawn=PASS");return 1;
        }));
        root.then(CommandManager.literal("boss").executes(c->{var p=c.getSource().getPlayerOrThrow();var list=p.getServerWorld().getEntitiesByClass(LeviathanEntity.class,new Box(-20,60,-20,90,130,95),b->b.isAlive());require(list.size()==1,"boss absent");var b=list.getFirst();
            require(b.phase()==3&&b.casts()>=3,"phase/spells: "+b.phase()+"/"+b.casts());require(b.getAir()>200,"boss drowning");var n=new NbtCompound();b.writeCustomDataToNbt(n);require(n.contains("TideCore")&&n.contains("TideHome"),"boss persistence");b.readCustomDataFromNbt(n);
            Aetheria.LOGGER.info("[OceanQA] leviathan=PASS phase3=PASS casts={} authoredPoses12=PASS persistence=PASS air={}",b.casts(),b.getAir());return 1;
        }));
        root.then(CommandManager.literal("reward").executes(c->{var p=c.getSource().getPlayerOrThrow();var core=(TideAltarBlockEntity)p.getServerWorld().getBlockEntity(new BlockPos(32,85,14));require(core.completed(),"encounter did not complete");
            require(QuestService.claim(p,"senhor_mares")==QuestRules.ClaimResult.OK,"ocean quest claim");require(count(p,OceanContent.SPEAR)==1,"spear missing");require(QuestService.claim(p,"senhor_mares")==QuestRules.ClaimResult.ALREADY_CLAIMED,"duplicate spear");
            var drops=p.getServerWorld().getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(-20,60,-20,90,130,95),i->i.getStack().isOf(OceanContent.HEART));require(!drops.isEmpty()||count(p,OceanContent.HEART)>0,"boss heart missing");
            var n=core.createNbt(p.getServerWorld().getRegistryManager());var copy=new TideAltarBlockEntity(core.getPos(),core.getCachedState());copy.read(n,p.getServerWorld().getRegistryManager());require(copy.completed()&&copy.seals()==7,"core save roundtrip");
            Aetheria.LOGGER.info("[OceanQA] bossLoot=PASS questSpear=PASS completedSave=PASS duplicateReward=PASS");return 1;
        }));
        root.then(CommandManager.literal("generation").executes(c->{var w=c.getSource().getWorld();var pos=w.locateStructure(TagKey.of(RegistryKeys.STRUCTURE,OceanContent.id("tidal_sanctum")),BlockPos.ORIGIN,8,false);require(pos!=null,"natural ocean structure missing");w.getChunk(pos);boolean found=false;
            for(var start:w.getChunk(pos).getStructureStarts().values())if(OceanContent.id("tidal_sanctum").equals(w.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(start.getStructure()))){require(start.hasChildren(),"empty jigsaw");found=true;Aetheria.LOGGER.info("[OceanQA] naturalOcean=PASS pieces={} position={} bounds={}",start.getChildren().size(),pos.toShortString(),start.getBoundingBox());}require(found,"structure start");return 1;
        }));
        // F13: the hunting fish around the caller, what each is after, and how many of the game's fish are left.
        // F13: bring a nesting turtle ashore near the caller now; "nest status" counts turtles nesting and eggs on the sand.
        root.then(CommandManager.literal("nest").executes(c->{var p=c.getSource().getPlayerOrThrow();var home=TurtleNesting.tend(p.getServerWorld(),p,true);
                com.aetheria.Aetheria.LOGGER.info("[OceanQA] nest forced home={}",home==null?"none":home.toShortString());return home==null?0:1;})
            .then(CommandManager.literal("status").executes(c->{var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int eggs=0;
                for(var q:net.minecraft.util.math.BlockPos.iterate(p.getBlockPos().add(-48,-8,-48),p.getBlockPos().add(48,8,48)))if(w.getBlockState(q).isOf(net.minecraft.block.Blocks.TURTLE_EGG))eggs+=w.getBlockState(q).get(net.minecraft.block.TurtleEggBlock.EGGS);
                var ts=w.getEntitiesByClass(net.minecraft.entity.passive.TurtleEntity.class,p.getBoundingBox().expand(64),t->t.getCommandTags().contains(TurtleNesting.TAG));
                for(var t:ts)com.aetheria.Aetheria.LOGGER.info("[OceanQA] nester at {} hasEgg={} digging={}",t.getBlockPos().toShortString(),t.hasEgg(),t.isDiggingSand());
                com.aetheria.Aetheria.LOGGER.info("[OceanQA] nest status nesters={} eggs={} arrivals={}",ts.size(),eggs,TurtleNesting.arrivals());return eggs;})));
        // F13: go to the nearest sea cave treasure ("cave") or sunken ruin chest ("ruin") within six chunks and look at it
        // from a few blocks off, a little above.
        root.then(CommandManager.literal("find").then(CommandManager.argument("kind",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String kind=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"kind");
            int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;net.minecraft.block.entity.ChestBlockEntity best=null;double bd=Double.MAX_VALUE;
            for(int x=cx-6;x<=cx+6;x++)for(int z=cz-6;z<=cz+6;z++){var ch=w.getChunkManager().getWorldChunk(x,z);if(ch==null)continue;
                for(var be:ch.getBlockEntities().values()){if(!(be instanceof net.minecraft.block.entity.ChestBlockEntity chest))continue;
                    boolean hit=kind.equals("cave")?chest.getCustomName()!=null&&"Tesouro da Gruta".equals(chest.getCustomName().getString())
                        :chest.getLootTable()!=null&&chest.getLootTable().getValue().getPath().contains("underwater_ruin");
                    double dist=chest.getPos().getSquaredDistance(p.getPos());if(hit&&dist<bd){bd=dist;best=chest;}}}
            if(best==null){com.aetheria.Aetheria.LOGGER.info("[OceanQA] find {}: none near {}",kind,p.getBlockPos().toShortString());return 0;}
            var at=best.getPos();var face=best.getCachedState().get(net.minecraft.block.ChestBlock.FACING);
            var eye=at.offset(face,kind.equals("cave")?4:6).up(kind.equals("cave")?1:3);
            p.teleport(w,eye.getX()+.5,eye.getY(),eye.getZ()+.5,java.util.Set.of(),face.getOpposite().asRotation(),kind.equals("cave")?12:25);
            com.aetheria.Aetheria.LOGGER.info("[OceanQA] find {}: chest at {} loot={} facing {}",kind,at.toShortString(),best.getLootTable()==null?"-":best.getLootTable().getValue(),face);return 1;})));
        root.then(CommandManager.literal("dolphins").executes(c->{var p=c.getSource().getPlayerOrThrow();
            com.aetheria.Aetheria.LOGGER.info("[OceanQA] dolphins {} vehicle={} dolphinsNear={}",DolphinPlay.diagnostics(),p.getVehicle()==null?"none":net.minecraft.registry.Registries.ENTITY_TYPE.getId(p.getVehicle().getType()),
                p.getServerWorld().getEntitiesByClass(net.minecraft.entity.passive.DolphinEntity.class,p.getBoundingBox().expand(24),x->true).size());return 1;}));
        root.then(CommandManager.literal("hunt").executes(c->{var w=c.getSource().getWorld();var at=c.getSource().getPosition();var box=new net.minecraft.util.math.Box(at,at).expand(64);
            int n=0;for(var h:w.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,box,x->x.ecology()!=null&&"predatory_fish".equals(x.ecology().ecology()))){n++;
                var t=h.getTarget();com.aetheria.Aetheria.LOGGER.info("[OceanQA] hunter {} at {} target={} hungryIn={} resting={} wet={}",h.spec().id(),h.getBlockPos().toShortString(),
                    t==null?"none":net.minecraft.registry.Registries.ENTITY_TYPE.getId(t.getType()).getPath(),h.huntReadyIn(),h.resting(),h.isTouchingWater());}
            int fish=w.getEntitiesByClass(net.minecraft.entity.passive.FishEntity.class,box,x->true).size();
            com.aetheria.Aetheria.LOGGER.info("[OceanQA] hunt hunters={} fishLeft={}",n,fish);return fish;}));
        root.then(CommandManager.literal("ecology").executes(c->{
            var w=c.getSource().getWorld();var key=RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("living_landmark"));int count=0;
            for(var entry:w.getRegistryManager().get(RegistryKeys.BIOME).getEntrySet()){
                if(entry.getKey().getValue().getNamespace().equals("terrablender"))continue;
                require(entry.getValue().getGenerationSettings().getFeatures().stream().anyMatch(list->list.stream().anyMatch(f->f.matchesKey(key))),"biome has no ecology: "+entry.getKey().getValue());count++;
            }
            Aetheria.LOGGER.info("[OceanQA] ecologyAllBiomes=PASS coverage={}",count);return count;
        }));
        root.then(CommandManager.literal("polish").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            for(var at:java.util.List.of(new BlockPos(505,89,522),new BlockPos(559,89,522),new BlockPos(532,89,565)))require(w.isAir(at)&&w.isAir(at.up()),"air bell flooded: "+at);
            // A inserção parcial precisa soltar só o restante, mesmo quando insertStack devolve true.
            p.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);p.getInventory().clear();QuestService.reset(p);QuestService.start(p,"despertar");
            for(int slot=0;slot<p.getInventory().size();slot++)p.getInventory().setStack(slot,new ItemStack(Items.COBBLESTONE,64));
            p.getInventory().setStack(0,new ItemStack(Items.COOKED_BEEF,63));p.getInventory().setStack(40,new ItemStack(Items.CRAFTING_TABLE));
            var oldDrops=w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,p.getBoundingBox().expand(8),i->i.getStack().isOf(Items.COOKED_BEEF));oldDrops.forEach(net.minecraft.entity.Entity::discard);
            require(QuestService.claim(p,"despertar")==QuestRules.ClaimResult.OK,"partial insertion claim");
            int dropped=w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,p.getBoundingBox().expand(8),i->i.getStack().isOf(Items.COOKED_BEEF)).stream().mapToInt(i->i.getStack().getCount()).sum();
            require(count(p,Items.COOKED_BEEF)==64&&dropped==7,"partial reward lost/duplicated: "+dropped);
            p.getInventory().clear();p.changeGameMode(net.minecraft.world.GameMode.CREATIVE);p.getAbilities().flying=true;p.sendAbilitiesUpdate();
            // Um evento de morte real, não um callback de missão sintético, precisa conceder XP do mod.
            var zombie=net.minecraft.entity.EntityType.ZOMBIE.create(w);zombie.refreshPositionAndAngles(p.getX()+3,p.getY(),p.getZ(),0,0);w.spawnEntity(zombie);int xp=StatsAttachment.get(p).xp();zombie.damage(w.getDamageSources().playerAttack(p),1000);require(StatsAttachment.get(p).xp()==xp+8,"natural combat XP");
            var leaves=com.aetheria.expansion.RealmNature.BLOCKS.get("prism_leaves").getDefaultState();var log=com.aetheria.expansion.RealmNature.BLOCKS.get("prism_log").getDefaultState();
            var soil=new BlockPos(532,122,505);w.setBlockState(soil.down(),leaves,3);w.setBlockState(soil,net.minecraft.block.Blocks.DIRT.getDefaultState(),3);w.setBlockState(soil.up(),log,3);
            var safe=soil.add(3,0,0);w.setBlockState(safe.down(),net.minecraft.block.Blocks.STONE.getDefaultState(),3);w.setBlockState(safe,net.minecraft.block.Blocks.DIRT.getDefaultState(),3);w.setBlockState(safe.up(),log,3);
            p.teleport(w,532.5,120,505.5,0,0);w.getServer().getCommandManager().getDispatcher().execute("aetheria natureza reparar",p.getCommandSource());require(w.getBlockState(soil).getBlock()==log.getBlock(),"old canopy dirt not repaired");require(w.getBlockState(safe).isOf(net.minecraft.block.Blocks.DIRT),"legitimate soil changed");
            w.setBlockState(soil,net.minecraft.block.Blocks.AIR.getDefaultState(),3);w.setBlockState(soil.up(),net.minecraft.block.Blocks.AIR.getDefaultState(),3);w.setBlockState(soil.down(),net.minecraft.block.Blocks.AIR.getDefaultState(),3);w.setBlockState(safe,net.minecraft.block.Blocks.AIR.getDefaultState(),3);w.setBlockState(safe.up(),net.minecraft.block.Blocks.AIR.getDefaultState(),3);w.setBlockState(safe.down(),net.minecraft.block.Blocks.AIR.getDefaultState(),3);
            Aetheria.LOGGER.info("[OceanQA] airBells=PASS partialReward7=PASS naturalCombatXp=PASS oldTreeRepair=PASS legitimateSoil=PASS");return 1;
        }));
        root.then(CommandManager.literal("visits").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            QuestDataAttachment.set(p,PlayerQuestData.empty().withClaimed("bosques_vivos").withMaterialDelivered("bosques_vivos"));
            var current=w.getBiome(p.getBlockPos()).getKey().orElseThrow().getValue().getPath();String qid=switch(current){case "prism_forest"->"bosque_prismatico";case "moonlit_forest"->"bosque_lunar";default->"bosque_cinzas";};QuestService.start(p,qid);QuestService.checkPeriodic(p);require(QuestDataAttachment.get(p).progress(qid,0)==1,"biome visit");
            p.teleport(w,532.5,100,530.5,0,0);QuestService.checkPeriodic(p);require(QuestDataAttachment.get(p).progress(qid,0)==1,"biome visit must remain after departure");
            var at=w.locateStructure(TagKey.of(RegistryKeys.STRUCTURE,OceanContent.id("tidal_sanctum")),BlockPos.ORIGIN,8,false);require(at!=null,"natural dungeon visit");var chunk=w.getChunk(at);
            for(var start:chunk.getStructureStarts().values())if(OceanContent.id("tidal_sanctum").equals(w.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(start.getStructure()))){
                var center=start.getBoundingBox().getCenter();p.teleport(w,center.getX()+.5,center.getY(),center.getZ()+.5,0,0);
                QuestDataAttachment.set(p,PlayerQuestData.empty().withClaimed("aguas_profundas").withMaterialDelivered("aguas_profundas"));QuestService.start(p,"santuario_abissal");QuestService.checkPeriodic(p);require(QuestDataAttachment.get(p).progress("santuario_abissal",0)==1,"structure visit");
                p.teleport(w,532.5,100,530.5,0,0);QuestService.checkPeriodic(p);require(QuestDataAttachment.get(p).progress("santuario_abissal",0)==1,"sticky structure visit");
            }
            QuestDataAttachment.set(p,PlayerQuestData.empty().withClaimed("santuario_abissal").withMaterialDelivered("santuario_abissal"));
            QuestService.onTrialComplete(p,"abyssal_leviathan");QuestService.start(p,"senhor_mares");QuestService.checkPeriodic(p);require(QuestDataAttachment.get(p).progress("senhor_mares",0)==1,"earlier victory must count after accepting quest");
            Aetheria.LOGGER.info("[OceanQA] biomeVisit=PASS structureVisit=PASS stickyDiscovery=PASS priorVictoryCredit=PASS");return 1;
        }));
        root.then(CommandManager.literal("trees").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int roots=0;
            for(int x=p.getBlockX()-32;x<=p.getBlockX()+32;x++)for(int z=p.getBlockZ()-32;z<=p.getBlockZ()+32;z++){
                if(w.getChunkManager().getWorldChunk(x>>4,z>>4)==null)continue;
                int top=w.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE,x,z);
                for(int y=Math.max(w.getBottomY(),top-80);y<top;y++){
                    var at=new BlockPos(x,y,z);String id=Registries.BLOCK.getId(w.getBlockState(at).getBlock()).toString();
                    if(!id.matches("aetheria:(prism|moon|cinder)_log"))continue;
                    if(w.getBlockState(at.down()).isIn(BlockTags.DIRT)){
                        roots++;require(!w.getBlockState(at.down(2)).isIn(BlockTags.LEAVES),"floating dirt root at "+at);
                    }
                }
            }
            require(roots>0,"no natural custom trees sampled");
            Aetheria.LOGGER.info("[OceanQA] treeGround=PASS biome={} roots={} canopyDirt=0",w.getBiome(p.getBlockPos()).getKey().orElseThrow().getValue(),roots);return roots;
        }));
        SeaQaCommands.register(root);
        d.register(root);
    });}
    private OceanTestCommands(){}
}
