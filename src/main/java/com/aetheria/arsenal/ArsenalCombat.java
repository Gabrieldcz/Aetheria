package com.aetheria.arsenal;

import com.aetheria.resources.*;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.stats.StatsAttachment;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LodestoneTrackerComponent;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.util.*;

/** Linhas do tempo limitadas e com autoridade do servidor: sem edição de terreno, sem confiar no cliente e sem lançamentos entre mundos. */
public final class ArsenalCombat {
    private record Cast(UUID player,Arsenal.Spec spec,Hand hand,Vec3d direction,long due,RegistryKey<World> world) { }
    private record Shot(UUID player,Arsenal.Spec spec,Vec3d position,Vec3d velocity,int age,RegistryKey<World> world) { }
    private record Zone(UUID player,Arsenal.Spec spec,Vec3d center,long start,int pulses,RegistryKey<World> world) { }
    private static final List<Cast> CASTS=new ArrayList<>();
    private static final List<Shot> SHOTS=new ArrayList<>();
    private static final List<Zone> ZONES=new ArrayList<>();
    private static long now(ServerPlayerEntity p){return p.getServer().getOverworld().getTime();}
    public static float power(ServerPlayerEntity p,Arsenal.Spec s){var stats=StatsAttachment.get(p);return s.scales()?ArsenalRules.power(s.power(),s.kind().equals("sword")?stats.strength():stats.arcane()):s.power();}
    public static boolean enemy(ServerPlayerEntity p,LivingEntity e) {return com.aetheria.util.AbilityTargets.valid(p,e);}
    private static boolean visible(ServerWorld w,Vec3d a,Vec3d b,Entity observer){return w.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,observer)).getType()==HitResult.Type.MISS;}
    private static List<LivingEntity> nearby(ServerPlayerEntity p,Vec3d center,double radius) {
        var found=p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(center,center).expand(radius),e->enemy(p,e)&&e.getBoundingBox().getCenter().squaredDistanceTo(center)<=radius*radius&&visible(p.getServerWorld(),center,e.getEyePos(),p));
        found.sort(Comparator.comparingDouble(e->e.squaredDistanceTo(center)));return found;
    }
    public static LivingEntity target(ServerPlayerEntity p,Vec3d from,Vec3d dir,double range) {
        Vec3d end=p.getServerWorld().raycast(new RaycastContext(from,from.add(dir.multiply(range)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getPos();
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(from,end).expand(.5),e->enemy(p,e)&&(e.getBoundingBox().expand(.2).contains(from)||e.getBoundingBox().expand(.2).raycast(from,end).isPresent()))
            .stream().min(Comparator.comparingDouble(e->e.getBoundingBox().getCenter().squaredDistanceTo(from))).orElse(null);
    }
    public static boolean pay(ServerPlayerEntity p,Arsenal.Spec s,boolean feedback) {
        if(!p.isAlive()||p.isSpectator())return false;
        long time=now(p);var data=SkillDataAttachment.get(p);int remaining=data.remainingCooldown(s.cooldownGroup(),time);
        if(remaining>0){if(feedback)p.sendMessage(Text.translatable("arsenal.aetheria.cooldown",String.format(Locale.ROOT,"%.1f",remaining/20.0)),true);return false;}
        if(!ResourceService.spend(p,s.mana()?CostType.MANA:CostType.VIGOR,s.cost(),time)){if(feedback)p.sendMessage(Text.translatable("arsenal.aetheria.resource"),true);return false;}
        SkillDataAttachment.set(p,data.withCooldown(s.cooldownGroup(),time+s.cooldown()));
        // O cooldown de um arco só trava o tiro carregado: travar o próprio item impediria o jogador de puxá-lo.
        for(var other:Arsenal.SPECS)if(other.cooldownGroup().equals(s.cooldownGroup())&&!other.kind().equals("bow"))p.getItemCooldownManager().set(Arsenal.ITEMS.get(other.id()),s.cooldown());
        ResourceService.syncToClient(p);return true;
    }
    public static boolean cast(ServerPlayerEntity p,Arsenal.Spec s,Hand hand) {
        if(s.action().equals("locate"))return locate(p,s,hand);
        if(CASTS.stream().anyMatch(c->c.player().equals(p.getUuid()))||CASTS.size()+SHOTS.size()+ZONES.size()>=128)return false;
        if(s.action().equals("relic_heal")&&p.getHealth()>=p.getMaxHealth()){p.sendMessage(Text.translatable("arsenal.aetheria.no_heal"),true);return false;}
        if(!pay(p,s,true))return false;
        p.getStackInHand(hand).damage(1,p,hand==Hand.MAIN_HAND?EquipmentSlot.MAINHAND:EquipmentSlot.OFFHAND);
        CASTS.add(new Cast(p.getUuid(),s,hand,p.getRotationVector().normalize(),now(p)+6,p.getWorld().getRegistryKey()));
        p.swingHand(hand,true);fx(p.getServerWorld(),p.getEyePos().add(p.getRotationVector().multiply(.6)),s,4,.08);
        sound(p,s,.45F,1.35F);return true;
    }
    private static boolean locate(ServerPlayerEntity p,Arsenal.Spec s,Hand hand) {
        var stack=p.getStackInHand(hand);var tracker=stack.get(DataComponentTypes.LODESTONE_TRACKER);
        GlobalPos destination=tracker==null?null:tracker.target().orElse(null);
        if(destination==null){
            // Find the way before paying for it: the search may still be under way (it runs a little each tick).
            var way=com.aetheria.exploration.GuideService.destination(p.getServerWorld(),p.getBlockPos());
            if(way==null){p.sendMessage(Text.translatable("arsenal.aetheria.searching"),true);return false;}
            if(way.isEmpty()){p.sendMessage(Text.translatable("arsenal.aetheria.no_destination"),true);return false;}
            if(!pay(p,s,true))return false;
            destination=GlobalPos.create(p.getWorld().getRegistryKey(),way.get());
            stack.set(DataComponentTypes.LODESTONE_TRACKER,new LodestoneTrackerComponent(Optional.of(destination),false));
            stack.damage(1,p,hand==Hand.MAIN_HAND?EquipmentSlot.MAINHAND:EquipmentSlot.OFFHAND);
        }
        if(!destination.dimension().equals(p.getWorld().getRegistryKey())){p.sendMessage(Text.translatable("arsenal.aetheria.wrong_dimension"),true);return false;}
        var delta=Vec3d.ofCenter(destination.pos()).subtract(p.getPos());var direction=Direction.getFacing(delta.x,0,delta.z);
        p.sendMessage(Text.translatable("arsenal.aetheria.destination",destination.pos().getX(),destination.pos().getZ(),(int)delta.horizontalLength(),Text.translatable("direction.aetheria."+direction.asString())),true);
        p.getServerWorld().playSound(null,p.getBlockPos(),SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,SoundCategory.PLAYERS,.4F,1.1F);return true;
    }
    private static float damage(ServerPlayerEntity p,LivingEntity e,Arsenal.Spec s,float multiplier) {
        if(!enemy(p,e)||!p.canSee(e))return 0;
        float amount=power(p,s)*multiplier;
        if(e instanceof PlayerEntity)amount=Math.min(6,amount);
        boolean hit=e.damage(s.kind().equals("sword")?p.getDamageSources().playerAttack(p):p.getDamageSources().indirectMagic(p,p),amount);
        if(hit)fx(p.getServerWorld(),e.getBoundingBox().getCenter(),s,5,.2);
        return hit?amount:0;
    }
    private static void status(LivingEntity e,RegistryEntry<StatusEffect> effect,int duration,int amplifier) {
        if(e.getMaxHealth()>=200&&effect==StatusEffects.SLOWNESS){duration=Math.min(35,duration);amplifier=0;}
        e.addStatusEffect(new StatusEffectInstance(effect,duration,amplifier,false,true));
    }
    private static void cone(ServerPlayerEntity p,Arsenal.Spec s,Vec3d direction) {
        for(var e:nearby(p,p.getEyePos(),s.range()))if(e.getEyePos().subtract(p.getEyePos()).normalize().dotProduct(direction)>.4){
            if(damage(p,e,s,1)<=0)continue;
            if(s.school().equals("fire"))e.setOnFireFor(s.duration()/20F);
            else {e.takeKnockback(.7,p.getX()-e.getX(),p.getZ()-e.getZ());status(e,StatusEffects.SLOWNESS,s.duration(),0);}
        }
        if(s.school().equals("tide"))p.extinguish();
        for(int i=0;i<9;i++)fx(p.getServerWorld(),p.getPos().add(direction.rotateY((i-4)*.13F).multiply(s.range()*.65)).add(0,1,0),s,1,0);
    }
    private static void chain(ServerPlayerEntity p,Arsenal.Spec s,LivingEntity first,int max) {
        if(first==null)return;var seen=new HashSet<UUID>();LivingEntity current=first;Vec3d from=p.getEyePos();
        for(int i=0;i<max&&current!=null;i++){
            if(!visible(p.getServerWorld(),from,current.getEyePos(),p))break;
            damage(p,current,s,ArsenalRules.chainMultiplier(i));seen.add(current.getUuid());
            Vec3d to=current.getEyePos();line(p.getServerWorld(),from,to,s);from=to;
            current=nearby(p,from,4).stream().filter(e->!seen.contains(e.getUuid())).findFirst().orElse(null);
        }
    }
    private static void execute(ServerPlayerEntity p,Cast c) {
        var s=c.spec();var world=p.getServerWorld();var origin=p.getEyePos();var direction=c.direction();
        LivingEntity target=target(p,origin,direction,s.range());
        switch(s.action()) {
            case "sword_fire","sword_tide" -> cone(p,s,direction);
            case "sword_frost" -> {if(target!=null&&damage(p,target,s,1)>0)status(target,StatusEffects.SLOWNESS,s.duration(),1);}
            case "sword_nature" -> {if(target!=null)ZONES.add(new Zone(p.getUuid(),s,target.getPos(),now(p),0,world.getRegistryKey()));}
            case "sword_light" -> {if(target!=null&&damage(p,target,s,1)>0)status(p,StatusEffects.ABSORPTION,s.duration(),0);}
            case "sword_shadow","staff_shadow" -> {if(target!=null){float dealt=damage(p,target,s,1);if(dealt>0){p.heal(ArsenalRules.drain(dealt,s.kind().equals("sword")?2:3));line(world,origin,target.getEyePos(),s);}}}
            case "sword_storm","staff_storm" -> chain(p,s,target,s.kind().equals("sword")?3:4);
            case "staff_fire","staff_frost" -> SHOTS.add(new Shot(p.getUuid(),s,origin.add(direction.multiply(.3)),direction.multiply(1.05),0,world.getRegistryKey()));
            case "staff_nature","staff_tide" -> ZONES.add(new Zone(p.getUuid(),s,p.getPos(),now(p),0,world.getRegistryKey()));
            case "staff_light" -> {if(target!=null){damage(p,target,s,target.getType().isIn(net.minecraft.registry.tag.EntityTypeTags.UNDEAD)?1.4F:1);line(world,origin,target.getEyePos(),s);}}
            case "relic_heal" -> p.heal(s.power());
            case "relic_air" -> {p.setAir(p.getMaxAir());status(p,StatusEffects.WATER_BREATHING,s.duration(),0);}
            case "relic_reveal" -> nearby(p,p.getEyePos(),s.range()).forEach(e->status(e,StatusEffects.GLOWING,s.duration(),0));
            case "relic_bell" -> {for(var e:nearby(p,p.getEyePos(),s.range())){e.takeKnockback(1,p.getX()-e.getX(),p.getZ()-e.getZ());status(e,StatusEffects.WEAKNESS,s.duration(),0);}}
            case "relic_wind" -> {var forward=new Vec3d(direction.x,0,direction.z).normalize();p.addVelocity(forward.x*.6,.35,forward.z*.6);p.velocityModified=true;status(p,StatusEffects.SLOW_FALLING,s.duration(),0);}
            case "relic_ward" -> {status(p,StatusEffects.RESISTANCE,s.duration(),0);status(p,StatusEffects.FIRE_RESISTANCE,s.duration(),0);}
            default -> throw new IllegalStateException("Unimplemented arsenal power "+s.action());
        }
        sound(p,s,.55F,.9F);
    }
    public static void consume(ServerPlayerEntity p,Arsenal.Spec s) {
        switch(s.action()) {
            case "drink_heal" -> p.heal(s.power());
            case "drink_mana","drink_vigor" -> {var r=ResourcesAttachment.get(p);ResourcesAttachment.set(p,s.action().equals("drink_mana")?r.withMana(r.mana()+s.power(),ResourceService.maxMana(p)):r.withVigor(r.vigor()+s.power(),ResourceService.maxVigor(p)));ResourceService.syncToClient(p);}
            case "drink_antidote" -> {p.removeStatusEffect(StatusEffects.POISON);p.removeStatusEffect(StatusEffects.WEAKNESS);p.removeStatusEffect(StatusEffects.NAUSEA);}
            case "drink_salve" -> {p.extinguish();status(p,StatusEffects.REGENERATION,s.duration(),0);}
            case "drink_fire" -> status(p,StatusEffects.FIRE_RESISTANCE,s.duration(),0);
            case "drink_water" -> status(p,StatusEffects.WATER_BREATHING,s.duration(),0);
            case "drink_night" -> status(p,StatusEffects.NIGHT_VISION,s.duration(),0);
            case "eat_ration" -> p.getHungerManager().add(6,.6F);
            case "drink_smoke" -> {status(p,StatusEffects.INVISIBILITY,s.duration(),0);status(p,StatusEffects.SPEED,s.duration(),0);}
            default -> throw new IllegalStateException(s.action());
        }
    }
    public static int color(String school){return switch(school){case "fire"->0xCB8054;case "frost"->0x93BDC4;case "nature"->0x89AD7B;case "light"->0xD4BD81;case "shadow"->0x9D8DAF;case "storm"->0xB8ACCA;default->0x6DA6A0;};}
    private static final java.util.Map<String,DustParticleEffect> DUST=new java.util.concurrent.ConcurrentHashMap<>();
    private static void fx(ServerWorld world,Vec3d pos,Arsenal.Spec s,int count,double spread){var dust=DUST.computeIfAbsent(s.school(),school->{int c=color(school);return new DustParticleEffect(new org.joml.Vector3f(((c>>16)&255)/255F,((c>>8)&255)/255F,(c&255)/255F),.7F);});world.spawnParticles(dust,pos.x,pos.y,pos.z,count,spread,spread,spread,0);}
    private static void line(ServerWorld w,Vec3d a,Vec3d b,Arsenal.Spec s){int n=Math.min(32,(int)Math.ceil(a.distanceTo(b)*2));for(int i=0;i<=n;i++)fx(w,a.lerp(b,i/(double)Math.max(1,n)),s,1,0);}
    private static void sound(ServerPlayerEntity p,Arsenal.Spec s,float volume,float pitch){String sound=switch(s.school()){case "fire","frost","nature","light","shadow","storm"->"weapon_"+s.school();default->"weapon_tide";};com.aetheria.registry.ModSounds.play(p.getServerWorld(),p.getPos(),sound,SoundCategory.PLAYERS,volume,pitch);}
    private static ServerPlayerEntity player(MinecraftServer server,UUID uuid,RegistryKey<World> world){var p=server.getPlayerManager().getPlayer(uuid);return p!=null&&p.isAlive()&&!p.isSpectator()&&p.getWorld().getRegistryKey().equals(world)?p:null;}
    private static void tick(MinecraftServer server) {
        var ready=new ArrayList<Cast>();
        for(var it=CASTS.iterator();it.hasNext();) {
            var c=it.next();var p=player(server,c.player(),c.world());
            if(p==null||Arsenal.spec(p.getStackInHand(c.hand()).getItem())!=c.spec()){it.remove();continue;}
            if(now(p)>=c.due()){ready.add(c);it.remove();}
        }
        for(var c:ready){var p=player(server,c.player(),c.world());if(p!=null)execute(p,c);}
        for(var it=SHOTS.iterator();it.hasNext();) {
            var shot=it.next();var p=player(server,shot.player(),shot.world());
            if(p==null||shot.age()*shot.velocity().length()>=shot.spec().range()){it.remove();continue;}
            var end=p.getServerWorld().raycast(new RaycastContext(shot.position(),shot.position().add(shot.velocity()),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
            LivingEntity target=target(p,shot.position(),shot.velocity().normalize(),shot.position().distanceTo(end.getPos()));
            if(target!=null) {
                if(damage(p,target,shot.spec(),1)>0){if(shot.spec().school().equals("frost"))status(target,StatusEffects.SLOWNESS,shot.spec().duration(),2);else target.setOnFireFor(shot.spec().duration()/20F);}
                if(shot.spec().school().equals("fire"))for(var other:nearby(p,target.getBoundingBox().getCenter(),2))if(other!=target)damage(p,other,shot.spec(),.45F);
            }
            line(p.getServerWorld(),shot.position(),end.getPos(),shot.spec());
            if(target!=null||end.getType()!=HitResult.Type.MISS){fx(p.getServerWorld(),end.getPos(),shot.spec(),7,.12);it.remove();}
            else {it.remove();pendingShots.add(new Shot(shot.player(),shot.spec(),end.getPos(),shot.velocity(),shot.age()+1,shot.world()));}
        }
        SHOTS.addAll(pendingShots);pendingShots.clear();
        for(var it=ZONES.iterator();it.hasNext();) {
            var z=it.next();var p=player(server,z.player(),z.world());
            if(p==null||now(p)-z.start()>z.spec().duration()){it.remove();continue;}
            long age=now(p)-z.start();double radius=z.spec().action().equals("sword_nature")?2.5:z.spec().range();
            if(age%10==0)for(int i=0;i<16;i++){double a=i*Math.PI/8;fx(p.getServerWorld(),z.center().add(Math.cos(a)*radius,.12,Math.sin(a)*radius),z.spec(),1,0);}
            if(age>0&&age%20==0){
                if(z.spec().action().equals("sword_nature")){for(var e:nearby(p,z.center().add(0,.2,0),radius))if(damage(p,e,z.spec(),1)>0)status(e,StatusEffects.SLOWNESS,30,1);}
                else for(var friend:p.getServerWorld().getPlayers(v->com.aetheria.social.Clans.allied(p,v)&&v.getPos().squaredDistanceTo(z.center())<=radius*radius&&visible(p.getServerWorld(),z.center().add(0,1,0),v.getEyePos(),p))){friend.heal(z.spec().power());if(z.spec().school().equals("tide")){friend.setAir(Math.min(friend.getMaxAir(),friend.getAir()+80));friend.extinguish();}}
                if(z.pulses()+1>=z.spec().duration()/20){it.remove();}else{it.remove();pendingZones.add(new Zone(z.player(),z.spec(),z.center(),z.start(),z.pulses()+1,z.world()));}
            }
        }
        ZONES.addAll(pendingZones);pendingZones.clear();
        if(server.getTicks()%20==0)for(var p:server.getPlayerManager().getPlayerList()) {
            if(Arsenal.pieces(p,"wayfarer")==4)status(p,StatusEffects.SPEED,40,0);
            if(Arsenal.pieces(p,"sentinel")==4)status(p,StatusEffects.RESISTANCE,40,0);
            if(Arsenal.pieces(p,"weaver")==4&&p.fallDistance>3)status(p,StatusEffects.SLOW_FALLING,40,0);
        }
    }
    private static final List<Shot> pendingShots=new ArrayList<>();
    private static final List<Zone> pendingZones=new ArrayList<>();
    private static void cancel(UUID id){CASTS.removeIf(v->v.player().equals(id));SHOTS.removeIf(v->v.player().equals(id));ZONES.removeIf(v->v.player().equals(id));}
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(ArsenalCombat::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->cancel(h.player.getUuid()));
        ServerPlayConnectionEvents.JOIN.register((h,sender,server)->{var p=h.player;for(var s:Arsenal.SPECS){int remaining=SkillDataAttachment.get(p).remainingCooldown(s.cooldownGroup(),now(p));if(remaining>0)p.getItemCooldownManager().set(Arsenal.ITEMS.get(s.id()),remaining);}});
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{CASTS.clear();SHOTS.clear();ZONES.clear();pendingShots.clear();pendingZones.clear();});
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,taken,blocked)->{
            if(taken<=0||!(source.getSource() instanceof PersistentProjectileEntity arrow)||!(arrow.getOwner() instanceof ServerPlayerEntity p)||!enemy(p,victim))return;
            for(var s:Arsenal.SPECS)if(s.kind().equals("bow")&&arrow.getCommandTags().contains("aetheria_power_"+s.action())) {
                var origin=arrow.getAttached(BowPowerOrigin.ORIGIN);
                var impact=victim.getBoundingBox().raycast(arrow.getPos(),arrow.getPos().add(arrow.getVelocity())).orElse(victim.getBoundingBox().getCenter());
                if(origin==null||!BowPowerRules.allowed(origin.dimension(),victim.getWorld().getRegistryKey().getValue().toString(),p.getWorld().getRegistryKey().getValue().toString(),origin.position().squaredDistanceTo(impact),s.range()))break;
                switch(s.action()) {
                    case "bow_fire"->victim.setOnFireFor(s.duration()/20F);
                    case "bow_frost"->status(victim,StatusEffects.SLOWNESS,s.duration(),1);
                    case "bow_nature"->status(victim,StatusEffects.POISON,s.duration(),0);
                    case "bow_light"->{status(victim,StatusEffects.GLOWING,s.duration(),0);p.heal(1);}
                    case "bow_shadow"->status(victim,StatusEffects.WEAKNESS,s.duration(),0);
                    case "bow_storm"->victim.takeKnockback(.8,p.getX()-victim.getX(),p.getZ()-victim.getZ());
                    default->throw new IllegalStateException(s.action());
                }fx(p.getServerWorld(),victim.getBoundingBox().getCenter(),s,5,.2);break;
            }
        });
    }
    private ArsenalCombat() { }
}
