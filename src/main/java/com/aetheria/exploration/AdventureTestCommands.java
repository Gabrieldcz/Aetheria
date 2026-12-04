package com.aetheria.exploration;

import com.aetheria.Aetheria;
import com.aetheria.dungeon.*;
import com.aetheria.entity.*;
import com.aetheria.worldcontent.WorldContent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.command.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;

/** Sondas de integração registradas exclusivamente pelo inicializador de desenvolvimento. */
public final class AdventureTestCommands {
    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment) -> {
            var root=CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2));
            var qa=CommandManager.literal("adventureqa");
            qa.then(CommandManager.literal("compassfull").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                var inventory=player.getInventory();
                var saved=new java.util.ArrayList<net.minecraft.item.ItemStack>();
                for(int i=0;i<36;i++)saved.add(inventory.getStack(i).copy());
                java.util.function.IntSupplier drops=()->world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,
                    player.getBoundingBox().expand(32),e->e.getStack().isOf(net.minecraft.item.Items.COMPASS)).size();
                int before=drops.getAsInt();var target=player.getBlockPos();
                try {
                    for(int i=0;i<36;i++)inventory.setStack(i,new net.minecraft.item.ItemStack(net.minecraft.item.Items.COBBLESTONE,64));
                    if(GuideService.giveCompass(player,target)||GuideService.giveCompass(player,target))
                        throw new IllegalStateException("CompassQA: full inventory accepted a new compass");
                    if(drops.getAsInt()!=before)throw new IllegalStateException("CompassQA: new dropped compass");
                    inventory.setStack(0,net.minecraft.item.ItemStack.EMPTY);
                    if(!GuideService.giveCompass(player,target))throw new IllegalStateException("CompassQA: free slot refused");
                    var updated=target.add(7,2,9);
                    if(!GuideService.giveCompass(player,updated))throw new IllegalStateException("CompassQA: existing compass not updated");
                    long count=java.util.stream.IntStream.range(0,36).mapToObj(inventory::getStack)
                        .filter(s->s.isOf(net.minecraft.item.Items.COMPASS)).mapToInt(net.minecraft.item.ItemStack::getCount).sum();
                    var tracker=inventory.getStack(0).get(net.minecraft.component.DataComponentTypes.LODESTONE_TRACKER);
                    if(count!=1||tracker==null||tracker.target().isEmpty()||!tracker.target().get().pos().equals(updated))
                        throw new IllegalStateException("CompassQA: duplicate compass or wrong target");
                    Aetheria.LOGGER.info("[CompassQA] fullInventoryRejectedTwice=PASS noDroppedCompass=PASS freeSlotDelivery=PASS existingTargetUpdate=PASS");
                } finally {
                    for(int i=0;i<36;i++)inventory.setStack(i,saved.get(i));
                    inventory.markDirty();player.playerScreenHandler.sendContentUpdates();
                }
                return 1;
            }));
            qa.then(CommandManager.literal("reset").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                var center=new BlockPos(39,101,22);
                if(world.getBlockEntity(center) instanceof DungeonCoreBlockEntity core)core.boss().ifPresent(net.minecraft.entity.Entity::kill);
                var state=EchoWorldState.get(world);state.credits.removeIf(s->s.startsWith(center.asLong()+":"+player.getUuid()+":"));state.markDirty();return 1;
            }));
            qa.then(CommandManager.literal("status").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                var state=EchoWorldState.get(world);BlockPos center=new BlockPos(39,101,22);
                boolean puzzle=state.has(center,player.getUuid(),"puzzle"),waves=state.has(center,player.getUuid(),"waves");
                Aetheria.LOGGER.info("[AdventureQA] puzzle={} waves={} reward={} guides={}",puzzle,waves,state.has(center,player.getUuid(),"reward"),state.guides.size());
                if(world.getBlockEntity(center) instanceof DungeonCoreBlockEntity core) core.boss().ifPresent(b -> Aetheria.LOGGER.info("[AdventureQA] bossPhase={} shield={} health={}",b.phase(),b.shielded(),b.getHealth()));
                return 1;
            }));
            qa.then(CommandManager.literal("village").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                var pos=world.locateStructure(StructureTags.VILLAGE,new BlockPos(48000,0,48000),64,false);
                if(pos==null) throw new IllegalStateException("AdventureQA: village not found");
                world.getChunk(pos);BlockPos top=world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,pos);
                player.teleport(world,top.getX()+.5,top.getY()+2,top.getZ()+.5,0,0);
                Aetheria.LOGGER.info("[AdventureQA] naturalVillage={}",pos.toShortString());return 1;
            }));
            qa.then(CommandManager.literal("guide").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                var guides=world.getEntitiesByClass(EchoGuideEntity.class,player.getBoundingBox().expand(160),e->e.isAlive());
                if(guides.isEmpty()) throw new IllegalStateException("AdventureQA: natural village has no guide");
                EchoGuideEntity guide=guides.getFirst();player.teleport(world,guide.getX()+1.5,guide.getY(),guide.getZ(),90,0);
                guide.interactMob(player,Hand.MAIN_HAND);
                Aetheria.LOGGER.info("[AdventureQA] guideConversation=PASS guideCount={}",guides.size());return 1;
            }));
            qa.then(CommandManager.literal("ores").executes(ctx -> {
                ServerWorld overworld=ctx.getSource().getServer().getOverworld();
                ServerWorld nether=ctx.getSource().getServer().getWorld(World.NETHER);
                int a=scan(overworld,false),b=nether==null?0:scan(nether,true);
                Aetheria.LOGGER.info("[AdventureQA] generatedAetherite={} generatedEmbersteel={}",a,b);
                if(a<=0||b<=0) throw new IllegalStateException("AdventureQA: ore worldgen failed");return 1;
            }));
            qa.then(CommandManager.literal("villageview").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                var locate=world.locateStructure(StructureTags.VILLAGE,new BlockPos(48000,0,48000),64,false);
                if(locate==null)throw new IllegalStateException("Village unavailable");
                var chunk=world.getChunk(locate);
                for(var start:chunk.getStructureStarts().values())if(start.hasChildren()&&world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).getEntry(start.getStructure()).isIn(StructureTags.VILLAGE)){
                    var center=start.getChildren().getFirst().getBoundingBox().getCenter();
                    int custom=0;
                    for(var piece:start.getChildren())if(piece instanceof net.minecraft.structure.PoolStructurePiece pool && pool.getPoolElement().toString().contains("enchanted_village"))custom++;
                    if(custom<4)throw new IllegalStateException("Custom village pools not used");
                    player.teleport(world,center.getX()+38,center.getY()+26,center.getZ()-38,45,28);
                    player.getAbilities().flying=true;player.sendAbilitiesUpdate();
                    Aetheria.LOGGER.info("[FantasyQA] enchantedVillagePieces={} totalPieces={} center={}",custom,start.getChildren().size(),center);return 1;
                }
                throw new IllegalStateException("Village start missing");
            }));
            qa.then(CommandManager.literal("fauna").executes(ctx -> {
                var world=ctx.getSource().getWorld();int total=0;
                for(var spec:com.aetheria.wildlife.CreatureCatalog.SPECS){
                    int index=total++;var mob=com.aetheria.wildlife.CreatureCatalog.TYPES.get(spec.id()).create(world);
                    if(mob==null||Math.abs(mob.getMaxHealth()-spec.health())>.01)throw new IllegalStateException("Invalid creature attributes: "+spec.id());
                    var pos=new BlockPos(220+(index%6)*12,101,12+(index/6)*12);
                    for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
                        world.setBlockState(pos.add(dx,-1,dz),net.minecraft.block.Blocks.STONE_BRICKS.getDefaultState(),3);
                        for(int y=0;y<=5;y++)world.setBlockState(pos.add(dx,y,dz),(spec.aquatic()&&y<3?net.minecraft.block.Blocks.WATER:net.minecraft.block.Blocks.AIR).getDefaultState(),3);
                        for(int y=0;y<5;y++)if(Math.abs(dx)==4||Math.abs(dz)==4)world.setBlockState(pos.add(dx,y,dz),net.minecraft.block.Blocks.GLASS.getDefaultState(),3);
                        world.setBlockState(pos.add(dx,6,dz),net.minecraft.block.Blocks.GLASS.getDefaultState(),3);
                    }
                    mob.refreshPositionAndAngles(pos.getX()+.5,101.1,pos.getZ()+.5,0,0);mob.setPersistent();mob.addCommandTag("fantasyqa");
                    if(!world.spawnEntity(mob))throw new IllegalStateException("Creature did not spawn: "+spec.id());
                    var saved=new net.minecraft.nbt.NbtCompound();mob.writeNbt(saved);
                    var copy=com.aetheria.wildlife.CreatureCatalog.TYPES.get(spec.id()).create(world);copy.readNbt(saved);
                    if(!copy.getType().equals(mob.getType())||copy.getMaxHealth()!=mob.getMaxHealth())throw new IllegalStateException("Creature persistence failed");
                }
                Aetheria.LOGGER.info("[FantasyQA] creatureRegistry=PASS spawnAndPersistence={}",total);return total;
            }));
            qa.then(CommandManager.literal("combat").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                for(int x=302;x<=330;x++)for(int z=100;z<=130;z++){
                    world.setBlockState(new BlockPos(x,100,z),net.minecraft.block.Blocks.STONE_BRICKS.getDefaultState(),3);
                    for(int y=101;y<110;y++)world.setBlockState(new BlockPos(x,y,z),net.minecraft.block.Blocks.AIR.getDefaultState(),3);
                }
                player.teleport(world,316.5,101,104.5,0,-5);
                var drake=com.aetheria.wildlife.CreatureCatalog.TYPES.get("ember_drake").create(world);
                drake.refreshPositionAndAngles(316.5,101,116.5,180,0);drake.addCommandTag("fantasyqa_combat");drake.setPersistent();
                world.spawnEntity(drake);drake.setTarget(player);return 1;
            }));
            qa.then(CommandManager.literal("combatcheck").executes(ctx -> {
                int casts=0;
                for(var entity:ctx.getSource().getWorld().iterateEntities())if(entity instanceof com.aetheria.wildlife.AetherCreatureEntity mob&&mob.getCommandTags().contains("fantasyqa_combat"))casts+=mob.spellsCast();
                if(casts==0)throw new IllegalStateException("Creature combat did not cast any spell");
                Aetheria.LOGGER.info("[FantasyQA] elementalCombat=PASS spellCasts={}",casts);return casts;
            }));
            root.then(qa);dispatcher.register(root);
        });
    }
    private static int scan(ServerWorld world,boolean nether) {
        int count=0;
        for(int cx=8;cx<11;cx++)for(int cz=8;cz<11;cz++){
            var chunk=world.getChunk(cx,cz);
            for(int x=0;x<16;x++)for(int z=0;z<16;z++)for(int y=nether?8:-48;y<=(nether?64:32);y++){
                var block=chunk.getBlockState(new BlockPos(cx*16+x,y,cz*16+z));
                if(nether?block.isOf(WorldContent.EMBERSTEEL_ORE):block.isOf(WorldContent.AETHERITE_ORE)||block.isOf(WorldContent.DEEPSLATE_AETHERITE_ORE))count++;
            }
        }
        return count;
    }
    private AdventureTestCommands() { }
}
