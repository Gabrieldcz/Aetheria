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
 * {@code /elementalqa ...}: a metade servidor do cenário de QA isolado para as classes elementais, o serviço de
 * terreno, as novas linhagens e a IA das criaturas. Registrado só com {@code -Daetheria.isolatedQa=true
 * -Daetheria.elementalQa=true} em ambiente de desenvolvimento; toda linha que ele registra começa com {@code [ElementalQA]} e
 * diz PASS ou FAIL, para que a execução seja julgada pelo log e não pela memória.
 */
public final class ElementalQaCommands {
    private static final int X0=-14,X1=14,Z0=-8,Z1=32,FLOOR=109;
    private static int pass,fail;private static int[] snapshot=new int[0];
    private static Vec3d mark=Vec3d.ZERO;private static float healthMark;
    static void ok(boolean ok,String what,Object... detail){
        String text=what+(detail.length==0?"":" "+String.join(" ",java.util.Arrays.stream(detail).map(String::valueOf).toList()));
        if(ok){pass++;Aetheria.LOGGER.info("[ElementalQA] PASS {}",text);}else{fail++;Aetheria.LOGGER.error("[ElementalQA] FAIL {}",text);}
    }
    /** Todo bloco da plataforma e do ar acima dela, numa ordem fixa. */
    private static int[] capture(ServerWorld w){
        var out=new int[11*(X1-X0+1)*(Z1-Z0+1)];int i=0;var m=new BlockPos.Mutable();
        for(int y=FLOOR-2;y<=FLOOR+8;y++)for(int x=X0;x<=X1;x++)for(int z=Z0;z<=Z1;z++)out[i++]=net.minecraft.block.Block.getRawIdFromState(w.getBlockState(m.set(x,y,z)));
        return out;
    }
    private static String name(int raw){return net.minecraft.registry.Registries.BLOCK.getId(net.minecraft.block.Block.getStateFromRawId(raw).getBlock()).getPath();}
    /** "3 changed: (0,109,3) grass_block→dirt ..." ou uma string vazia quando a plataforma está bloco a bloco como era. */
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
    public static void init(){MobBehaviourQa.init();net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(AimTest::tick);net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(ClassBench::tick);net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(AimSweep::tick);ClassBench.init();net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(LeapChainTest::tick);LeapChainTest.init();net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(FoeTest::tick);CommandRegistrationCallback.EVENT.register((d,r,e)->{
        var root=CommandManager.literal("elementalqa").requires(s->s.hasPermissionLevel(4));
        root.then(AimTest.command());root.then(AimSweep.command());root.then(ClassBench.command());root.then(LeapChainTest.command());root.then(FoeTest.command());
        root.then(CommandManager.literal("arena").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();var m=new BlockPos.Mutable();
            for(int x=X0;x<=X1;x++)for(int z=Z0;z<=Z1;z++){
                w.setBlockState(m.set(x,FLOOR-2,z),Blocks.STONE.getDefaultState(),2);w.setBlockState(m.set(x,FLOOR-1,z),Blocks.DIRT.getDefaultState(),2);w.setBlockState(m.set(x,FLOOR,z),Blocks.GRASS_BLOCK.getDefaultState(),2);
                for(int y=FLOOR+1;y<=FLOOR+14;y++)if(!w.getBlockState(m.set(x,y,z)).isAir())w.setBlockState(m,Blocks.AIR.getDefaultState(),2);
            }
            p.teleport(w,.5,FLOOR+1,.5,0,0);pass=fail=0;QaCounters.clear();
            Aetheria.LOGGER.info("[ElementalQA] arena built {}x{} at y={}",X1-X0+1,Z1-Z0+1,FLOOR);return 1;}));
        root.then(CommandManager.literal("snapshot").executes(c->{snapshot=capture(c.getSource().getPlayerOrThrow().getServerWorld());return 1;}));
        // Nada que uma habilidade mudou fica para trás depois que seus blocos acabam.
        root.then(CommandManager.literal("intact").then(CommandManager.argument("label",StringArgumentType.word()).executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();String changed=differences(snapshot,capture(w));
            ok(changed.isEmpty()&&ElementalTerrainService.active()==0,"terrainRestored",StringArgumentType.getString(c,"label"),"tracked="+ElementalTerrainService.active(),"sameBlocks="+changed.isEmpty(),changed);return 1;})));
        root.then(CommandManager.literal("blocks").then(CommandManager.argument("label",StringArgumentType.word()).then(CommandManager.argument("min",IntegerArgumentType.integer(0)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();int n=ElementalTerrainService.owned(p.getUuid());
            ok(n>=IntegerArgumentType.getInteger(c,"min"),"conjuredBlocks",StringArgumentType.getString(c,"label"),"standing="+n);return n;}))));
        root.then(CommandManager.literal("planks").executes(c->{var w=c.getSource().getPlayerOrThrow().getServerWorld();for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++)w.setBlockState(new BlockPos(x,FLOOR,z),Blocks.OAK_PLANKS.getDefaultState(),2);return 1;}));
        root.then(CommandManager.literal("grass").executes(c->{var w=c.getSource().getPlayerOrThrow().getServerWorld();for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++)w.setBlockState(new BlockPos(x,FLOOR,z),Blocks.GRASS_BLOCK.getDefaultState(),2);return 1;}));
        // Num piso feito pelo homem a rocha é uma cópia do piso e o piso não é aberto.
        root.then(CommandManager.literal("plankcheck").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();boolean whole=true;
            for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++)whole&=w.getBlockState(new BlockPos(x,FLOOR,z)).isOf(Blocks.OAK_PLANKS);
            var rocks=w.getEntitiesByClass(EarthBoulderEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->true);
            boolean copy=!rocks.isEmpty()&&rocks.getFirst().blockState().isOf(Blocks.OAK_PLANKS);
            ok(whole&&copy&&ElementalTerrainService.active()==0,"rockOnPlanksIsACopy","floorWhole="+whole,"rockShowsPlanks="+copy,"rocks="+rocks.size());return 1;}));
        // Em terreno natural o bloco é tirado de verdade (e rastreado para restauração).
        root.then(CommandManager.literal("rockcheck").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var rocks=w.getEntitiesByClass(EarthBoulderEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->true);
            int holes=0,crept=0;
            for(int x=-2;x<=2;x++)for(int z=-1;z<=4;z++){
                var hole=new BlockPos(x,FLOOR,z);if(!w.getBlockState(hole).isAir())continue;
                holes++;
                // O que o jogo faz de vez em quando enquanto um buraco fica aberto: a grama avança sobre a terra do fundo. Feito
                // aqui toda vez, para que a checagem do chão restaurado que vem depois sempre a encontre.
                if(w.getBlockState(hole.down()).isOf(Blocks.DIRT)){w.setBlockState(hole.down(),Blocks.GRASS_BLOCK.getDefaultState(),2);crept++;}
            }
            boolean grass=!rocks.isEmpty()&&rocks.getFirst().blockState().isOf(Blocks.GRASS_BLOCK);
            ok(holes==1&&grass&&ElementalTerrainService.active()>=1,"rockTornFromTheGround","holes="+holes,"rockShowsGrass="+grass,"tracked="+ElementalTerrainService.active(),"grassCreptUnderTheHole="+crept);return 1;}));
        // A staircase for the fissure: one block up, then two more at once, then a drop of three, with a target on each level.
        root.then(CommandManager.literal("steps").executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();
            for(int x=-1;x<=1;x++)for(int z=3;z<=8;z++)for(int y=1;y<=(z>=6?3:1);y++)w.setBlockState(new BlockPos(x,FLOOR+y,z),Blocks.STONE.getDefaultState(),2);
            for(double[] s:new double[][]{{4.5,FLOOR+2},{7.5,FLOOR+4},{10.5,FLOOR+1}}){var mob=net.minecraft.entity.EntityType.HUSK.create(w);if(mob==null)continue;
                mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(100);mob.setHealth(100);mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");mob.addCommandTag("stepsqa");mob.refreshPositionAndAngles(.5,s[1],s[0],180,0);w.spawnEntity(mob);}
            return 1;}));
        root.then(CommandManager.literal("stepscheck").executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();
            var mobs=w.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->v.getCommandTags().contains("stepsqa"));
            var hurt=new java.util.ArrayList<String>();for(var m:mobs)if(m.getHealth()<m.getMaxHealth())hurt.add("y"+(int)Math.round(m.getY()-FLOOR-1));
            ok(mobs.size()==3&&hurt.size()==3,"fissureClimbsStepsAndDropsDown","targets="+mobs.size(),"hurtOnLevels="+hurt);
            mobs.forEach(net.minecraft.entity.Entity::discard);
            // (The grass that lay under the stone of the staircase may have died meanwhile, as grass does: the floor is put back as it was.)
            for(int x=-1;x<=1;x++)for(int z=3;z<=8;z++){for(int y=1;y<=3;y++)w.setBlockState(new BlockPos(x,FLOOR+y,z),Blocks.AIR.getDefaultState(),2);w.setBlockState(new BlockPos(x,FLOOR,z),Blocks.GRASS_BLOCK.getDefaultState(),2);}
            return 1;}));
        // Uma flecha de esqueleto em quem conjura, para a rajada que desvia.
        root.then(CommandManager.literal("arrow").executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();
            var owner=w.getEntitiesByClass(ZombieEntity.class,new Box(X0,FLOOR,Z0,X1,FLOOR+12,Z1),v->v.getCommandTags().contains("classqa")).stream().findFirst().orElse(null);
            // Vinda da frente-direita de quem conjura, longe da linha de alvos, lenta e reta para ainda estar no ar
            // quando a rajada disparar.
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
        // Um bloco conjurado não vale nada e fica onde está: nenhum drop por caminho algum, nenhum pistão o leva, e um
        // jogador que o minera recebe o chão de volta como era, não um item. Um bloco de terra comum ao lado é o controle.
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
        // Um corredor murado do caçador até o jogador, exatamente da largura de uma parede de terra larga: nada consegue contornar.
        root.then(CommandManager.literal("corridor").then(CommandManager.argument("build",com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c->{
            var w=c.getSource().getPlayerOrThrow().getServerWorld();var block=com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"build")?Blocks.STONE_BRICKS.getDefaultState():Blocks.AIR.getDefaultState();
            for(int y=FLOOR+1;y<=FLOOR+5;y++){
                for(int z=-3;z<=21;z++){w.setBlockState(new BlockPos(-4,y,z),block,2);w.setBlockState(new BlockPos(4,y,z),block,2);}
                for(int x=-4;x<=4;x++){w.setBlockState(new BlockPos(x,y,-3),block,2);w.setBlockState(new BlockPos(x,y,21),block,2);}
            }
            return 1;})));
        // Os dois conjuntos de habilidades do perfil como o servidor os guarda.
        root.then(CommandManager.literal("slot").then(CommandManager.argument("index",IntegerArgumentType.integer(0,CharacterProfile.SLOTS-1)).then(CommandManager.argument("ability",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();int i=IntegerArgumentType.getInteger(c,"index");String want=StringArgumentType.getString(c,"ability"),have=CharacterService.get(p).slots().get(i);
            ok(have.equals(want)&&CharacterService.get(p).slots().size()==CharacterProfile.SLOTS,"abilitySlot","slot="+i,"holds="+(have.isEmpty()?"(empty)":have),"slots="+CharacterService.get(p).slots().size());return 1;}))));
        // O que o driver do cliente viu com os próprios olhos (trava de mira, números flutuantes) é registrado com todo o resto.
        root.then(CommandManager.literal("client").then(CommandManager.argument("label",StringArgumentType.word()).then(CommandManager.argument("ok",com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c->{
            ok(com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"ok"),"client",StringArgumentType.getString(c,"label"));return 1;}))));
        root.then(CommandManager.literal("mark").executes(c->{mark=c.getSource().getPlayerOrThrow().getPos();return 1;}));
        root.then(CommandManager.literal("moved").then(CommandManager.argument("label",StringArgumentType.word()).then(CommandManager.argument("min",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();double gone=p.getPos().distanceTo(mark);
            ok(gone>=com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"min"),"playerMoved",StringArgumentType.getString(c,"label"),"distance="+Math.round(gone*100)/100.0);return 1;}))));
        // A esquiva passando pelo pipeline real de dano: o golpe de um mob dentro da janela atravessa, uma queda não,
        // e (hitnow, um segundo depois) o mesmo golpe acerta quando a janela acaba. Precisa do modo sobrevivência.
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
        // Para a trava de mira: algo do próprio jogador e um espectador (nenhum dos dois pode ser travado), depois três inimigos em fila.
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
        // Uma criatura do mod caçando o jogador: um brigão comum, ou uma elite pesada o bastante para quebrar uma parede.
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
        // Uma poça que machuca quem fica nela, posta sob o caçador exatamente como uma habilidade de fogo registra uma.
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
        // A absorção que as habilidades prometem é concedida de verdade (era silenciosamente zero antes da correção em ClassCombat.absorb).
        root.then(CommandManager.literal("absorption").then(CommandManager.argument("min",IntegerArgumentType.integer(1)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();ok(p.getAbsorptionAmount()>=IntegerArgumentType.getInteger(c,"min"),"absorptionGranted","amount="+p.getAbsorptionAmount());return 1;})));
        root.then(CommandManager.literal("lineage").then(CommandManager.argument("id",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrThrow();String id=StringArgumentType.getString(c,"id");clean(p);
            ok(CharacterService.create(p,"warrior",id),"lineageCreated",id);return 1;})));
        // Um personagem de uma dada classe e linhagem, feito do jeito que a tela de criação o faz (para os diálogos da história).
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
                    // Esvazia a mana, dispara o retorno que uma reação dá e o lê de volta.
                    double max=ResourceService.maxMana(p);var res=ResourcesAttachment.get(p);ResourcesAttachment.set(p,res.withMana(0,max));
                    Lineages.reacted(p,p.getServerWorld().getTime()+1000);double got=ResourcesAttachment.get(p).mana();
                    ok(Math.abs(got-max*LineageRules.ECHO_MANA)<.5,"lineage",id,"manaReturned="+got,"of="+max);}
                case "titanborn" -> {var hp=p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).getModifier(Identifier.of("aetheria","lineage/titanborn"));
                    ok(hp!=null&&hp.value()==LineageRules.TITAN_HEALTH,"lineage",id,"maxHealth="+p.getMaxHealth(),"bonus="+(hp==null?0:hp.value()));}
                default -> ok(false,"lineage",id,"unknown");
            }
            return 1;})));
        // Every ability of the seven classes with an element (AbilityMath.CLASS_ELEMENT, 49) ran its own server execution during this run.
        root.then(CommandManager.literal("finish").executes(c->{
            var executed=ClassCombat.debugExecuted();int done=0;var missing=new java.util.ArrayList<String>();
            int all=0;for(var a:CharacterCatalog.abilities())if(AbilityMath.CLASS_ELEMENT.containsKey(a.owner())){all++;if(executed.contains(a.id()))done++;else missing.add(a.id());}
            // Only the full run casts every ability; a run of one scenario (AETHERIA_QA_ONLY) checks what it set out to check.
            String only=System.getenv("AETHERIA_QA_ONLY");
            if(only==null||only.isBlank())ok(done==all,"elementalAbilitiesExecuted",done+"/"+all,missing.isEmpty()?"":"missing="+missing);
            else Aetheria.LOGGER.info("[ElementalQA] scenario {} alone: {} of {} abilities cast (not checked)",only,done,all);
            Aetheria.LOGGER.info("[ElementalQA] reactions {}",ClassCombat.debugReactions());
            Aetheria.LOGGER.info("[ElementalQA] counters {}",QaCounters.all());
            if(fail==0)Aetheria.LOGGER.info("[ElementalQA] COMPLETE PASS checks={}",pass);else Aetheria.LOGGER.error("[ElementalQA] COMPLETE FAIL passed={} failed={}",pass,fail);
            return fail==0?1:0;}));
        d.register(root);
    });}
    private ElementalQaCommands(){}
}
