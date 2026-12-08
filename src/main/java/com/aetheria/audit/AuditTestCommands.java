package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.wildlife.*;
import com.aetheria.character.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.command.CommandManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import java.util.UUID;

/** Nunca registrado fora do desenvolvimento; as asserções rodam num mundo de QA descartável. */
public final class AuditTestCommands {
    private static BlockPos oceanView,oceanCamera;private static float oceanYaw;
    private static UUID dimensionPlayer;private static int checkTick;private static String preparedAbility;
    private static void check(boolean ok,String reason){if(!ok){Aetheria.LOGGER.error("[AuditQA] FAIL {}",reason);throw new IllegalStateException(reason);}}
    public static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("auditqa").requires(s->s.hasPermissionLevel(4))
            .then(CommandManager.literal("spawns").executes(c->{
                var w=c.getSource().getWorld();var s=c.getSource().getServer();var at=new BlockPos(0,160,0);w.getChunk(at);
                var original=w.getBlockState(at);var oldDifficulty=w.getDifficulty();long oldTime=w.getTimeOfDay();
                try{
                    w.setBlockState(at,Blocks.WATER.getDefaultState(),3);
                    var hostile=CreatureCatalog.TYPES.get("tide_serpent");var peaceful=CreatureCatalog.TYPES.get("coral_hippocampus");
                    s.setDifficulty(Difficulty.PEACEFUL,true);w.setTimeOfDay(14000);
                    check(!AetherCreatureEntity.canSpawn(hostile,w,SpawnReason.NATURAL,at,w.random),"aquatic hostile in peaceful");
                    check(AetherCreatureEntity.canSpawn(peaceful,w,SpawnReason.NATURAL,at,w.random),"peaceful aquatic fauna in water");
                    s.setDifficulty(Difficulty.NORMAL,true);w.setTimeOfDay(14000);
                    check(AetherCreatureEntity.canSpawn(hostile,w,SpawnReason.NATURAL,at,w.random),"aquatic hostile denied at night");
                    w.setBlockState(at,Blocks.AIR.getDefaultState(),3);
                    check(!AetherCreatureEntity.canSpawn(hostile,w,SpawnReason.NATURAL,at,w.random),"aquatic hostile outside water");
                    Aetheria.LOGGER.info("[AuditQA] aquaticPeaceful=PASS aquaticNight=PASS aquaticWaterRequired=PASS");
                }finally{w.setBlockState(at,original,3);s.setDifficulty(oldDifficulty,true);w.setTimeOfDay(oldTime);}
                return 1;
            }))
            .then(CommandManager.literal("seals").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();var at=new BlockPos(4,160,0);var clicked=at.east();
                w.setBlockState(at,com.aetheria.ocean.OceanContent.ALTAR.getDefaultState(),3);
                w.setBlockState(clicked,com.aetheria.ocean.OceanContent.SEAL_PEARL.getDefaultState(),3);
                var altar=(com.aetheria.ocean.TideAltarBlockEntity)w.getBlockEntity(at);check(altar!=null,"altar setup");
                // F10: the seals have an order; find the first one by trying (a wrong one puts all out).
                int first=0;while(first<3&&altar.seals()==0){altar.activate(p,first,clicked);if(altar.seals()==0)first++;}
                check(altar.seals()==1<<first,"first seal");
                w.setBlockState(clicked,Blocks.STONE.getDefaultState(),3);
                altar.activate(p,first,clicked);altar.activate(p,-1,clicked);altar.activate(p,32,clicked);
                check(altar.seals()==1<<first,"duplicate or invalid seal changed state");
                w.setBlockState(at,Blocks.AIR.getDefaultState(),3);w.setBlockState(clicked,Blocks.AIR.getDefaultState(),3);
                Aetheria.LOGGER.info("[AuditQA] duplicateSeal=PASS invalidSealIndex=PASS");return 1;
            }))
            .then(CommandManager.literal("formulas").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var a=CharacterService.vocation(p).skills().stream().filter(v->v.branch()>=0).findFirst().orElseThrow();
                com.aetheria.resources.ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);
                var before=com.aetheria.resources.ResourcesAttachment.get(p);long now=p.getServerWorld().getTime();
                boolean flow=CharacterService.count(p,"flow",a.branch())>0;double expected=com.aetheria.util.AbilityMath.cost(a.cost(),flow);
                check(ClassCombat.cast(p,a,now)==com.aetheria.skills.SkillService.CastResult.OK,"formula cast");
                var after=com.aetheria.resources.ResourcesAttachment.get(p);double spent=a.mana()?before.mana()-after.mana():before.vigor()-after.vigor();
                check(Math.abs(spent-expected)<.00001,"displayed cost vs real spend");
                check(com.aetheria.skills.SkillDataAttachment.get(p).remainingCooldown(a.id(),now)==com.aetheria.util.AbilityMath.cooldown(a.cooldown(),flow),"displayed cooldown vs server");
                Aetheria.LOGGER.info("[AuditQA] sharedAbilityCost=PASS sharedAbilityCooldown=PASS actualSpend={} flow={}",spent,flow);return 1;
            }))
            .then(CommandManager.literal("ocean").executes(c->{
                var w=c.getSource().getWorld();var seen=new java.util.HashSet<Long>();int verified=0;
                for(int index=0;index<5;index++){
                    var origin=new BlockPos((index-2)*8000,40,index%2==0?4000:-4000);
                    var habitat=w.locateBiome(b->b.isIn(net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.BIOME,net.minecraft.util.Identifier.of("aetheria","has_structure/tidal_sanctum"))),origin,12000,32,64);
                    check(habitat!=null,"deep-ocean habitat absent near "+origin);origin=habitat.getFirst();
                    var found=w.locateStructure(net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.STRUCTURE,net.minecraft.util.Identifier.of("aetheria","tidal_sanctum")),origin,48,true);
                    if(found==null)Aetheria.LOGGER.info("[AuditQA] oceanSearchDiagnostics {} habitat={}",com.aetheria.ocean.SubmergedSanctumStructure.diagnostics(),origin);
                    check(found!=null,"no naturally generated deep sanctuary near "+origin);
                    w.getChunk(found);net.minecraft.structure.StructureStart start=null;
                    for(var candidate:w.getChunk(found).getStructureStarts().values())if(net.minecraft.util.Identifier.of("aetheria","tidal_sanctum").equals(w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).getId(candidate.getStructure())))start=candidate;
                    check(start!=null,"natural sanctuary start absent");check(seen.add(start.getPos().toLong()),"repeated natural sample");
                    start.incrementReferences();
                    var box=start.getBoundingBox();check(w.getSeaLevel()-box.getMaxY()>=12,"sanctuary too near surface");
                    var piece=(net.minecraft.structure.PoolStructurePiece)start.getChildren().getFirst();
                    var entry=piece.getPos().add(net.minecraft.structure.StructureTemplate.transformAround(new BlockPos(32,15,0),net.minecraft.util.BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
                    var outside=piece.getPos().add(net.minecraft.structure.StructureTemplate.transformAround(new BlockPos(32,15,-1),net.minecraft.util.BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
                    w.getChunk(entry);w.getChunk(outside);
                    check(w.getFluidState(entry).isIn(net.minecraft.registry.tag.FluidTags.WATER)&&w.getFluidState(entry.up()).isIn(net.minecraft.registry.tag.FluidTags.WATER),"entry not swimmable");
                    check(w.getFluidState(outside).isIn(net.minecraft.registry.tag.FluidTags.WATER)&&w.getFluidState(outside.up()).isIn(net.minecraft.registry.tag.FluidTags.WATER),"outside entrance buried");
                    for(int cx=box.getMinX()>>4;cx<=box.getMaxX()>>4;cx++)for(int cz=box.getMinZ()>>4;cz<=box.getMaxZ()>>4;cz++){
                        var chunk=w.getChunk(cx,cz);
                        for(var other:chunk.getStructureStarts().values()){
                            var id=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).getId(other.getStructure());
                            if(other.hasChildren()&&id!=null&&id.toString().equals("minecraft:monument"))check(!other.getBoundingBox().intersects(box),"overlapping ocean monument");
                        }
                    }
                    oceanView=entry;
                    oceanCamera=piece.getPos().add(net.minecraft.structure.StructureTemplate.transformAround(new BlockPos(32,20,-24),net.minecraft.util.BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
                    oceanYaw=piece.getRotation().rotate(net.minecraft.util.math.Direction.SOUTH).asRotation();verified++;
                    Aetheria.LOGGER.info("[AuditQA] naturalDeepSanctuary sample={} entry={} roof={} sea={} cover={} biome={} rotation={}",index+1,entry,box.getMaxY(),w.getSeaLevel(),w.getSeaLevel()-box.getMaxY(),w.getBiome(entry).getKey().orElseThrow().getValue(),piece.getRotation());
                }
                Aetheria.LOGGER.info("[AuditQA] deepSanctuaryNaturalPositions={} allUnderwater=PASS allEntrances=PASS noMonumentOverlap=PASS",verified);return verified;
            }))
            .then(CommandManager.literal("oceanview").executes(c->{
                check(oceanView!=null,"ocean samples must run first");var p=c.getSource().getPlayerOrThrow();p.changeGameMode(GameMode.SPECTATOR);
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION,2400,0,true,false));
                p.teleport(p.getServerWorld(),oceanCamera.getX()+.5,oceanCamera.getY(),oceanCamera.getZ()+.5,oceanYaw,12);return 1;
            }))
            .then(CommandManager.literal("oceansurface").executes(c->{
                check(oceanView!=null,"ocean samples must run first");var p=c.getSource().getPlayerOrThrow();p.changeGameMode(GameMode.SPECTATOR);
                p.teleport(p.getServerWorld(),oceanCamera.getX()+.5,p.getServerWorld().getSeaLevel()+3,oceanCamera.getZ()+.5,oceanYaw,45);return 1;
            }))
            .then(CommandManager.literal("dimension").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var ability=CharacterCatalog.ability(CharacterService.vocation(p).starter());
                preparedAbility=ability.id();check(!ClassCombat.debugExecuted().contains(preparedAbility),"ability already executed in this QA session");
                var result=ClassCombat.cast(p,ability,p.getServerWorld().getTime());check(result==com.aetheria.skills.SkillService.CastResult.OK,"cast setup "+result);
                p.changeGameMode(GameMode.CREATIVE);var nether=c.getSource().getServer().getWorld(World.NETHER);p.teleport(nether,.5,120,.5,0,0);
                dimensionPlayer=p.getUuid();checkTick=c.getSource().getServer().getTicks()+18;return 1;
            }))));
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(dimensionPlayer!=null&&s.getTicks()>=checkTick){
                var p=s.getPlayerManager().getPlayer(dimensionPlayer);dimensionPlayer=null;
                check(!ClassCombat.debugExecuted().contains(preparedAbility),"prepared cast crossed dimensions");
                if(p!=null)p.teleport(s.getOverworld(),.5,110,.5,0,0);
                Aetheria.LOGGER.info("[AuditQA] preparedCastDimensionIsolation=PASS");
            }
        });
    }
    private AuditTestCommands(){}
}
