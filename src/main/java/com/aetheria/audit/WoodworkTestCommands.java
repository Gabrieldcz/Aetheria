package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.expansion.RealmNature;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.block.enums.*;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import java.nio.file.*;
import java.util.*;

/** Checagens de integração opcionais em mundo isolado; nunca registradas num ambiente de release. */
public final class WoodworkTestCommands {
    private static final String[] FAMILIES={"prism","moon","cinder"};
    private static final Map<String,String> RESULTS=new LinkedHashMap<>();
    private static final List<BlockPos> BUTTONS=new ArrayList<>(),PLATES=new ArrayList<>();
    private static long readyAt=-1;private static ServerWorld world;
    private static void check(boolean good,String key){if(!good){RESULTS.put(key,"FAIL");save();throw new IllegalStateException(key);}RESULTS.put(key,"pass");}
    private static void save(){try{Path p=Path.of("../docs/runtime-audit/woodwork-game-test.json");Files.createDirectories(p.toAbsolutePath().getParent());Files.writeString(p,new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("assertions",RESULTS,"limits",List.of("Native placement/interaction, redstone, drops, waterlogging and NBT tested in a disposable flat world.","This manual gallery is not a naturally generated biome structure."))));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
    private static BlockPos at(int family,int x,int y,int z){return new BlockPos(family*12+x,y,z);}
    public static BlockPos editable(int index){return at(index/2,index%2==0?2:6,index%2==0?101:103,0);}
    private static Block block(String family,String part){return RealmNature.BLOCKS.get(family+"_"+part);}
    private static void place(ServerPlayerEntity p,String family,String part,BlockPos support,Direction face,BlockPos target){
        var item=Registries.ITEM.get(Identifier.of("aetheria",family+"_"+(part.equals("wall_sign")?"sign":part)));p.setStackInHand(Hand.MAIN_HAND,new ItemStack(item));
        var hit=new BlockHitResult(Vec3d.ofCenter(support).add(Vec3d.of(face.getVector()).multiply(.5)),face,support,false);
        var result=item.useOnBlock(new ItemUsageContext(p,Hand.MAIN_HAND,hit));
        check(result.isAccepted()&&p.getWorld().getBlockState(target).isOf(block(family,part)),family+"_native_place_"+part);
    }
    private static void start(ServerPlayerEntity p){
        RESULTS.clear();BUTTONS.clear();PLATES.clear();world=p.getServerWorld();world.setTimeOfDay(1000);p.changeGameMode(net.minecraft.world.GameMode.CREATIVE);p.getAbilities().flying=true;p.sendAbilitiesUpdate();
        world.getGameRules().get(net.minecraft.world.GameRules.DO_DAYLIGHT_CYCLE).set(false,p.getServer());
        for(var pos:BlockPos.iterate(-3,100,-3,38,106,4)){world.getChunk(pos);world.setBlockState(pos,pos.getY()==100?Blocks.STONE_BRICKS.getDefaultState():Blocks.AIR.getDefaultState(),3);}
        for(int n=0;n<3;n++){
            String f=FAMILIES[n];p.teleport(world,n*12+4,101,-3,0,0);
            for(int x=-1;x<=10;x++)world.setBlockState(at(n,x,105,1),block(f,"planks").getDefaultState(),3);
            for(int x:new int[]{-1,10})for(int y=101;y<=104;y++)world.setBlockState(at(n,x,y,1),block(f,"log").getDefaultState(),3);
            world.setBlockState(at(n,3,101,2),Blocks.LANTERN.getDefaultState(),3);world.setBlockState(at(n,8,101,2),Blocks.LANTERN.getDefaultState(),3);
            var door=at(n,0,101,0);place(p,f,"door",door.down(),Direction.UP,door);
            check(world.getBlockState(door.up()).isOf(block(f,"door")),f+"_door_two_halves");
            world.getBlockState(door).onUse(world,p,new BlockHitResult(Vec3d.ofCenter(door),Direction.NORTH,door,false));
            check(world.getBlockState(door).get(DoorBlock.OPEN)&&world.getBlockState(door.up()).get(DoorBlock.OPEN),f+"_door_hand_open");
            ((DoorBlock)block(f,"door")).setOpen(p,world,world.getBlockState(door),door,false);
            var power=door.west();world.setBlockState(power,Blocks.REDSTONE_BLOCK.getDefaultState(),3);
            check(world.getBlockState(door).get(DoorBlock.OPEN)&&world.getBlockState(door).get(DoorBlock.POWERED),f+"_door_redstone_open");world.setBlockState(power,Blocks.AIR.getDefaultState(),3);
            check(!world.getBlockState(door).get(DoorBlock.OPEN),f+"_door_redstone_close");
            check(Block.getDroppedStacks(world.getBlockState(door),world,door,null).stream().mapToInt(ItemStack::getCount).sum()==1&&Block.getDroppedStacks(world.getBlockState(door.up()),world,door.up(),null).isEmpty(),f+"_door_single_drop");
            var trap=at(n,4,101,0);place(p,f,"trapdoor",trap.down(),Direction.UP,trap);
            world.getBlockState(trap).onUse(world,p,new BlockHitResult(Vec3d.ofCenter(trap),Direction.UP,trap,false));check(world.getBlockState(trap).get(TrapdoorBlock.OPEN),f+"_trapdoor_hand_open");
            world.getBlockState(trap).onUse(world,p,new BlockHitResult(Vec3d.ofCenter(trap),Direction.UP,trap,false));
            var button=at(n,4,101,-2);place(p,f,"button",button.down(),Direction.UP,button);((ButtonBlock)block(f,"button")).powerOn(world.getBlockState(button),world,button,p);check(world.getBlockState(button).get(ButtonBlock.POWERED),f+"_button_powered");BUTTONS.add(button);
            var plate=at(n,7,101,-2);place(p,f,"pressure_plate",plate.down(),Direction.UP,plate);
            var weight=new ItemEntity(world,plate.getX()+.5,101.02,-1.5,new ItemStack(Items.COBBLESTONE));world.spawnEntity(weight);world.getBlockState(plate).onEntityCollision(world,plate,weight);check(world.getBlockState(plate).get(PressurePlateBlock.POWERED),f+"_plate_item_activation");weight.discard();PLATES.add(plate);
            var sign=at(n,2,101,0);place(p,f,"sign",sign.down(),Direction.UP,sign);
            var wall=at(n,3,103,0);world.setBlockState(wall.south(),block(f,"planks").getDefaultState(),3);place(p,f,"wall_sign",wall.south(),Direction.NORTH,wall);
            var hanging=at(n,6,103,0);world.setBlockState(hanging.up(),block(f,"stripped_log").getDefaultState(),3);place(p,f,"hanging_sign",hanging.up(),Direction.DOWN,hanging);
            var wallHang=at(n,8,103,0);world.setBlockState(wallHang.south(),block(f,"planks").getDefaultState(),3);world.setBlockState(wallHang.east(),block(f,"planks").getDefaultState(),3);
            // O mesmo HangingSignItem escolhe a variante de parede pelas suas regras nativas de colocação.
            p.setStackInHand(Hand.MAIN_HAND,new ItemStack(Registries.ITEM.get(Identifier.of("aetheria",f+"_hanging_sign"))));
            var hit=new BlockHitResult(Vec3d.ofCenter(wallHang.south()).add(0,0,-.5),Direction.NORTH,wallHang.south(),false);
            p.getMainHandStack().getItem().useOnBlock(new ItemUsageContext(p,Hand.MAIN_HAND,hit));check(world.getBlockState(wallHang).isOf(block(f,"wall_hanging_sign")),f+"_native_place_wall_hanging_sign");
            for(var pos:List.of(sign,wall,hanging,wallHang)){
                check(world.getBlockEntity(pos) instanceof SignBlockEntity,f+"_sign_block_entity_"+pos.getX());var be=(SignBlockEntity)world.getBlockEntity(pos);
                check(be.getType().supports(world.getBlockState(pos)),f+"_sign_supported_"+pos.getX());
                be.setText(be.getFrontText().withMessage(0,Text.literal(f)).withColor(DyeColor.BLACK),true);be.setText(be.getBackText().withMessage(0,Text.literal("Verso")),false);be.setWaxed(true);
                var loaded=(SignBlockEntity)BlockEntity.createFromNbt(pos,world.getBlockState(pos),be.createNbtWithIdentifyingData(world.getRegistryManager()),world.getRegistryManager());
                check(loaded!=null&&loaded.isWaxed()&&loaded.getFrontText().getMessage(0,false).getString().equals(f)&&loaded.getBackText().getMessage(0,false).getString().equals("Verso"),f+"_sign_text_wax_nbt_"+pos.getX());be.setWaxed(false);
                var drops=Block.getDroppedStacks(world.getBlockState(pos),world,pos,be);check(drops.size()==1&&drops.getFirst().isOf(Registries.ITEM.get(Identifier.of("aetheria",f+(pos.equals(hanging)||pos.equals(wallHang)?"_hanging_sign":"_sign")))),f+"_sign_single_drop_"+pos.getX());
            }
            var wet=at(n,5,101,3);world.setBlockState(wet,block(f,"trapdoor").getDefaultState().with(Properties.WATERLOGGED,true),3);check(world.getFluidState(wet).isIn(net.minecraft.registry.tag.FluidTags.WATER),f+"_waterlogged_trapdoor");world.setBlockState(wet,Blocks.AIR.getDefaultState(),3);
            var wetSign=at(n,2,101,3);world.setBlockState(wetSign,block(f,"sign").getDefaultState().with(Properties.WATERLOGGED,true),3);check(world.getFluidState(wetSign).isIn(net.minecraft.registry.tag.FluidTags.WATER),f+"_waterlogged_sign");world.setBlockState(wetSign,Blocks.AIR.getDefaultState(),3);
            for(String part:List.of("door","trapdoor","button","pressure_plate","sign","hanging_sign")){
                var id=Identifier.of("aetheria",f+"_"+part);check(world.getRecipeManager().get(id).isPresent(),f+"_recipe_"+part);
                var plank=new ItemStack(block(f,"planks"));var stripped=new ItemStack(block(f,"stripped_log"));
                ItemStack empty=ItemStack.EMPTY,stick=new ItemStack(Items.STICK),chain=new ItemStack(Items.CHAIN);
                List<ItemStack> grid=switch(part){
                    case "door"->List.of(plank,plank,empty,plank,plank,empty,plank,plank,empty);
                    case "trapdoor"->List.of(plank,plank,plank,plank,plank,plank,empty,empty,empty);
                    case "button"->List.of(plank,empty,empty,empty,empty,empty,empty,empty,empty);
                    case "pressure_plate"->List.of(plank,plank,empty,empty,empty,empty,empty,empty,empty);
                    case "sign"->List.of(plank,plank,plank,plank,plank,plank,empty,stick,empty);
                    default->List.of(chain,empty,chain,stripped,stripped,stripped,stripped,stripped,stripped);
                };
                var input=net.minecraft.recipe.input.CraftingRecipeInput.create(3,3,grid);
                var match=world.getRecipeManager().getFirstMatch(net.minecraft.recipe.RecipeType.CRAFTING,input,world);
                var expected=Registries.ITEM.get(id);
                check(match.isPresent()&&match.get().id().equals(id)&&match.get().value().craft(input,world.getRegistryManager()).isOf(expected),f+"_actual_crafting_match_"+part);
            }
        }
        readyAt=world.getTime()+45;p.setVelocity(Vec3d.ZERO);p.teleport(world,29,101,-2,0,0);p.setStackInHand(Hand.MAIN_HAND,ItemStack.EMPTY);save();
    }
    public static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var root=CommandManager.literal("woodfinishqa").requires(s->s.hasPermissionLevel(4));
            root.then(CommandManager.literal("start").executes(c->{start(c.getSource().getPlayerOrThrow());return 1;}));
            root.then(CommandManager.literal("edit").then(CommandManager.argument("index",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,5)).executes(c->{int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"index");var p=c.getSource().getPlayerOrThrow();var pos=editable(n);p.teleport(world,pos.getX()+.5,101,pos.getZ()-2,0,0);var sign=(SignBlockEntity)world.getBlockEntity(pos);sign.setWaxed(false);sign.setEditor(p.getUuid());p.openEditSignScreen(sign,true);return 1;})));
            root.then(CommandManager.literal("verify").executes(c->{for(int n=0;n<6;n++){var sign=(SignBlockEntity)world.getBlockEntity(editable(n));check(sign.getFrontText().getMessage(0,false).getString().equals("Aetheria "+n),"network_sign_edit_"+n);}check(readyAt==-1,"scheduled_redstone_checks_finished");save();Aetheria.LOGGER.info("[WoodworkQA] {} assertions PASS, six real client sign edits.",RESULTS.size());var p=c.getSource().getPlayerOrThrow();p.changeGameMode(net.minecraft.world.GameMode.SPECTATOR);p.setVelocity(Vec3d.ZERO);p.teleport(world,17,104,-17,0,10);return 1;}));
            root.then(CommandManager.literal("camera").then(CommandManager.argument("index",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,2)).executes(c->{int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"index");var p=c.getSource().getPlayerOrThrow();p.changeGameMode(net.minecraft.world.GameMode.SPECTATOR);p.setVelocity(Vec3d.ZERO);p.teleport(world,n*12+4,103,-9,0,9);return 1;})));
            d.register(root);
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{if(readyAt<0||world.getTime()<readyAt)return;readyAt=-1;for(int n=0;n<3;n++){check(!world.getBlockState(BUTTONS.get(n)).get(ButtonBlock.POWERED),FAMILIES[n]+"_button_releases_after_30_ticks");check(!world.getBlockState(PLATES.get(n)).get(PressurePlateBlock.POWERED),FAMILIES[n]+"_plate_releases_after_item_removed");}save();});
    }
    private WoodworkTestCommands(){}
}
