package com.aetheria.character;

import com.aetheria.entity.EarthBoulderEntity;
import com.aetheria.entity.ModEntities;
import com.aetheria.registry.ModSounds;
import com.aetheria.resources.ResourceService;
import com.aetheria.resources.ResourcesAttachment;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.skills.SkillEffects;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.AimMath;
import com.aetheria.util.ComboRules;
import com.aetheria.util.ComboRules.State;
import com.aetheria.util.HazardZones;
import com.aetheria.worldcontent.ElementalTerrainService;
import com.aetheria.worldcontent.ElementalTerrainService.Kind;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The engine of six of the seven classes with an element (AbilityMath.CLASS_ELEMENT): Geomante (earth), Piromante
 * (fire), Hidromante (water), Aeromante (air), Criomante (ice) and the Cavaleiro do Vazio (void, a martial class in the
 * creation screen). The Tempestário (storm) is the seventh; its abilities run in {@link ClassAbilities}. Each of the
 * 42 abilities here ({@link AbilityMath#ELEMENTAL_ENGINE}) is a real mechanic executed on the server; the
 * estrutura compartilhada (custos, cooldowns, dano, estados de combo, clãs) fica em {@link ClassCombat}, e todo bloco que uma
 * habilidade toca passa por {@link ElementalTerrainService}, que o coloca de volta.
 *
 * <p>Três pequenos motores carregam as linhas do tempo: {@code later} para um passo atrasado, {@code field} para tudo que pulsa
 * ou se move (uma torrente que segue a mira, uma onda que rola para frente, um tornado, uma nevasca) e buffs temporizados. Tudo
 * isso é por jogador, limitado e descartado quando o jogador sai ou troca de classe.</p>
 */
final class ElementalAbilities {
    private record Task(UUID player,long due,RegistryKey<World> world,Consumer<ServerPlayerEntity> run){}
    @FunctionalInterface private interface Pulse{void run(ServerPlayerEntity p,Field f,long age);}
    private static final class Field {
        final UUID player;final CharacterCatalog.Ability skill;final RegistryKey<World> world;final long start;final int interval;final boolean follow;final double radius;
        final Pulse pulse;final BiConsumer<ServerPlayerEntity,Field> finish;int duration;Vec3d center;boolean dead;
        Field(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d center,boolean follow,int duration,int interval,double radius,Pulse pulse,BiConsumer<ServerPlayerEntity,Field> finish){
            player=p.getUuid();skill=a;world=p.getWorld().getRegistryKey();start=p.getServerWorld().getTime();this.center=center;this.follow=follow;this.duration=duration;this.interval=Math.max(1,interval);this.radius=radius;this.pulse=pulse;this.finish=finish;
        }
    }
    /** Um inimigo lançado que leva um segundo golpe quando volta a cair (a queda do gêiser). */
    private record Fall(UUID owner,LivingEntity target,CharacterCatalog.Ability skill,long from,long until,RegistryKey<World> world){}
    /** Uma mudança temporária de atributo em qualquer ser vivo (nunca salva; removida no seu tick, na morte e no desligamento). */
    private record Mod(LivingEntity entity,RegistryEntry<EntityAttribute> attribute,Identifier id,long until){}
    private static final List<Task> TASKS=new ArrayList<>();
    private static final List<Field> FIELDS=new ArrayList<>();
    private static final List<Fall> FALLS=new ArrayList<>();
    private static final List<Mod> MODS=new ArrayList<>();
    private static final Map<UUID,Long> BASALT=new HashMap<>(),ASH=new HashMap<>(),STORM=new HashMap<>(),DRAIN=new HashMap<>(),CRYSTAL=new HashMap<>(),GLIDE=new HashMap<>(),SOFT_LANDING=new HashMap<>(),REFLECT=new HashMap<>();
    /** When a soft landing was granted: it lasts at least its ticks, and past them until the first touch of ground after it (F2). */
    private static final Map<UUID,Long> SOFT_SINCE=new HashMap<>();
    private static final int SOFT_CAP=200;
    private static final Map<UUID,Long> RECALL_ASKED=new HashMap<>();
    private static final List<Map<UUID,Long>> TIMERS=List.of(BASALT,ASH,STORM,DRAIN,CRYSTAL,GLIDE,SOFT_LANDING,REFLECT,SOFT_SINCE,RECALL_ASKED);
    private static void softLand(UUID id,long now,int ticks){SOFT_LANDING.put(id,now+ticks);SOFT_SINCE.put(id,now);}
    /** Gliders seen off the ground since the leap: their touching down is the end of the glide. */
    private static final Set<UUID> ALOFT=new HashSet<>();
    private static final Map<UUID,Integer> HELD=new HashMap<>(),WALLS=new HashMap<>(),BARRAGE=new HashMap<>();
    /** Efeitos cujo golpe vem de um ponto ou objeto, não dos olhos de quem conjura: não precisam de linha de visão até quem conjura. */
    // (The rift slash's opening cut still needs sight, through ClassCombat.targets; only the open rift's second bite, judged from the rift itself, does not.)
    static final Set<String> UNSEEN=Set.of("riftslash","rockthrow","pillar","firedash","voidstep","shadowecho","frozentomb","voidrend","chaincombust","glacialprison","tidesurf");
    private static final String BLOWN="aetheria_blown";
    /** Estilos de clarão de reação além dos tipos de combo (o ElementFx do cliente lê os mesmos números). */
    static final int FX_ROCK=20,FX_ICE=21,FX_VOID=22,FX_WATER=23,FX_FIRE=24;

    // ---------------------------------------------------------------- pequenos auxiliares
    /** Balance 14/12: how long the Deflecting Gust keeps turning shots, in ticks. */
    static final int GUST_WINDOW=20;
    /** Balance 14/12: the share of the Vacuum's pull its implosion reaches. */
    static final double VACUUM_BLAST=.7;
    /** Balance 14/12: the share of its force the Ash Mantle burns back with, and the last time each attacker was struck back. */
    static final float ASH_SHARE=.5F;
    private static final java.util.Map<java.util.UUID,Long> ASH_STRUCK=new java.util.HashMap<>();
    /** Turns the hostile shots in a cone in front of the eye back on their shooters; returns how many it turned. */
    private static int deflectShots(ServerPlayerEntity p,Vec3d eye,Vec3d dir,double reach){
        int turned=0;
        for(var s:p.getServerWorld().getEntitiesByClass(ProjectileEntity.class,new Box(eye,eye).expand(reach+1),s->s.isAlive()&&hostileShot(p,s))){
            Vec3d to=s.getPos().subtract(eye);double l=to.length();if(l>reach+.5||l>.5&&dir.dotProduct(to.multiply(1/l))<.3)continue;
            reflect(p,s);turned++;
        }
        return turned;
    }
    private static void later(ServerPlayerEntity p,int ticks,Consumer<ServerPlayerEntity> run){TASKS.add(new Task(p.getUuid(),p.getServerWorld().getTime()+ticks,p.getWorld().getRegistryKey(),run));}
    private static Field field(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d center,boolean follow,int duration,int interval,double radius,Pulse pulse,BiConsumer<ServerPlayerEntity,Field> finish){
        if(AbilityMath.augment(a.effect())==AbilityMath.Augment.ZONE&&!follow&&interval>=10&&ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE))duration+=interval;
        var f=new Field(p,a,center,follow,duration,interval,radius,pulse,finish);FIELDS.add(f);return f;
    }
    private static int col(CharacterCatalog.Ability a){return ClassCombat.color(a);}
    private static Vec3d flat(Vec3d dir){var h=new Vec3d(dir.x,0,dir.z);return h.lengthSquared()<1e-6?new Vec3d(0,0,1):h.normalize();}
    private static Vec3d snap(ServerPlayerEntity p,Vec3d point){var w=p.getServerWorld();var floor=w.raycast(new RaycastContext(point.add(0,2,0),point.add(0,-8,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));return floor.getType()==net.minecraft.util.hit.HitResult.Type.MISS?point:floor.getPos().add(0,.1,0);}
    private static double toSegment(Vec3d point,Vec3d a,Vec3d b){Vec3d ab=b.subtract(a);double t=ab.lengthSquared()<1e-6?0:Math.clamp(point.subtract(a).dotProduct(ab)/ab.lengthSquared(),0,1);return point.distanceTo(a.add(ab.multiply(t)));}
    private static void push(LivingEntity e,Vec3d from,double strength,double up){if(ClassCombat.boss(e))return;Vec3d d=e.getPos().subtract(from);d=new Vec3d(d.x,0,d.z);d=d.lengthSquared()<1e-4?Vec3d.ZERO:d.normalize();e.setVelocity(e.getVelocity().add(d.multiply(strength)).add(0,up,0));e.velocityModified=true;}
    private static void pull(LivingEntity e,Vec3d to,double strength,double up){if(ClassCombat.boss(e))return;Vec3d d=to.subtract(e.getPos());d=new Vec3d(d.x,0,d.z);double l=d.length();if(l<.5)return;d=d.multiply(1/l);e.setVelocity(d.x*strength,Math.max(e.getVelocity().y,up),d.z*strength);e.velocityModified=true;}
    private static void lift(LivingEntity e,double up){if(ClassCombat.boss(e))return;e.setVelocity(e.getVelocity().x*.3,up,e.getVelocity().z*.3);e.velocityModified=true;}
    /** Toca o primeiro destes efeitos que existir: sons novos recorrem a um mais antigo da mesma família. */
    private static void sound(ServerWorld w,Vec3d at,float volume,float pitch,String... names){ModSounds.play(w,at,ModSounds.first(names),SoundCategory.PLAYERS,volume,pitch);}
    /** The sound of a blow landing, played where it lands: on the one struck, not on the caster (F2). */
    /**
     * F2: an eruption called on a foe bursts under that foe where it stands when it comes, if it has not gone more than 3 blocks
     * from the mark (and is still an enemy in this world); one called on the ground, or on a foe gone far, bursts on the mark.
     */
    /** How far the surfer coasts on after the crest has gone (measured dry, f2-surfreach-20261213-a1: 12.38 for 14 ticks at 0.74). */
    static final double SURF_COAST=2;
    /** The glide's cruising speed (blocks a tick) and how much of the way toward the look it turns every other tick. */
    static final double GLIDE_SPEED=.3,GLIDE_TURN=.3;
    /** Whether a creature's body comes within `half` blocks of a point sideways (measured to the body, not its middle, F2) and
     *  stands between it and `tall` blocks above it. */
    static boolean column(LivingEntity e,Vec3d at,double half,double tall){var b=e.getBoundingBox();
        double dx=Math.max(0,Math.max(b.minX-at.x,at.x-b.maxX)),dz=Math.max(0,Math.max(b.minZ-at.z,at.z-b.maxZ));
        return dx*dx+dz*dz<half*half&&b.getCenter().y>=at.y-.2&&e.getY()<=at.y+tall;}
    /** Every tick until `until`: while the caster stands inside the veil, no ordinary creature within it keeps them as its target. */
    private static void hush(ServerPlayerEntity p,Vec3d at,double radius,long until){
        later(p,1,q->{if(q.getServerWorld().getTime()>=until)return;
            if(q.getPos().squaredDistanceTo(at)<radius*radius)for(var mob:q.getServerWorld().getEntitiesByClass(MobEntity.class,new Box(at,at).expand(radius),m->m.getTarget()==q&&!ClassCombat.boss(m)&&m.getPos().squaredDistanceTo(at)<radius*radius)){mob.setTarget(null);com.aetheria.util.QaCounters.bump("veil_hush");}
            hush(q,at,radius,until);});
    }
    /** How far a segment passes from a creature's body: from the point of the segment nearest its middle to the nearest point of its box. */
    static double toBody(LivingEntity e,Vec3d a,Vec3d b){Vec3d c=e.getBoundingBox().getCenter(),ab=b.subtract(a);double t=ab.lengthSquared()<1e-6?0:Math.clamp(c.subtract(a).dotProduct(ab)/ab.lengthSquared(),0,1);return ClassCombat.reachTo(a.add(ab.multiply(t)),e);}
    /** The Rock Prison's ring: drawn as its warning and the reach within which the cage follows its foe. */
    static final double PRISON_RING=2.6;
    static Vec3d follow(ServerPlayerEntity q,LivingEntity target,Vec3d mark){
        return target!=null&&target.isAlive()&&target.getWorld()==q.getWorld()&&ClassCombat.enemy(q,target)&&target.squaredDistanceTo(mark)<9?snap(q,target.getPos()):mark;
    }
    private static void struck(ServerWorld w,LivingEntity e,float volume,float pitch,String... names){sound(w,e.getBoundingBox().getCenter(),volume,pitch,names);}
    private static boolean active(Map<UUID,Long> timer,UUID id,long now){return timer.getOrDefault(id,0L)>now;}
    static boolean draining(ServerPlayerEntity p,long now){return active(DRAIN,p.getUuid(),now);}
    private static CharacterCatalog.Ability owned(ServerPlayerEntity p,String effect){var v=CharacterService.vocation(p);if(v==null)return null;for(var s:v.skills())if(s.effect().equals(effect))return s;return null;}
    static void refundHalf(ServerPlayerEntity p,CharacterCatalog.Ability a,String message){
        ClassAbilities.forgetFailed(p,a);var res=ResourcesAttachment.get(p);
        ResourcesAttachment.set(p,a.mana()?res.withMana(res.mana()+a.cost()*.5,ResourceService.maxMana(p)):res.withVigor(res.vigor()+a.cost()*.5,ResourceService.maxVigor(p)));
        // F2: a cast that strikes nothing does not leave the whole cooldown running either: 2 s, the same for every ability.
        long now=p.getServerWorld().getTime();var d=SkillDataAttachment.get(p);if(d.cooldownEnd(a.id())>now+AbilityMath.FAILED_COOLDOWN)SkillDataAttachment.set(p,d.withCooldown(a.id(),now+AbilityMath.FAILED_COOLDOWN));
        p.sendMessage(Text.translatable(message),true);
    }
    private static void tempMod(LivingEntity e,RegistryEntry<EntityAttribute> attribute,String name,double value,EntityAttributeModifier.Operation op,long until){
        var inst=e.getAttributeInstance(attribute);if(inst==null)return;var id=Identifier.of("aetheria","elemental/"+name);
        inst.removeModifier(id);inst.addTemporaryModifier(new EntityAttributeModifier(id,value,op));
        MODS.removeIf(m->m.entity()==e&&m.id().equals(id));MODS.add(new Mod(e,attribute,id,until));
    }
    /** O tiro de outra pessoa que não é de um aliado: o que uma torrente derrete e uma rajada devolve. */
    private static boolean hostileShot(ServerPlayerEntity p,ProjectileEntity s){
        if(s instanceof EarthBoulderEntity||s instanceof TridentEntity||s.getOwner()==p)return false;
        return !(s.getOwner() instanceof ServerPlayerEntity other&&ClassCombat.ally(p,other));
    }
    private static void interrupt(LivingEntity e){
        if(e instanceof com.aetheria.wildlife.AetherCreatureEntity creature)creature.interrupt();
        else if(e instanceof MobEntity mob&&!ClassCombat.boss(e)){
            mob.getNavigation().stop();
            // F2: the game's own monsters lose what they were winding up too: a drawn bow or crossbow, a potion being
            // drunk (anything held in use), and a creeper's lit fuse, which starts to cool.
            if(mob.isUsingItem()){mob.stopUsingItem();com.aetheria.util.QaCounters.bump("interrupt_use");}
            if(mob instanceof net.minecraft.entity.mob.CreeperEntity creeper&&creeper.getFuseSpeed()>0&&!creeper.isIgnited()){creeper.setFuseSpeed(-1);com.aetheria.util.QaCounters.bump("interrupt_fuse");}
        }
    }
    /** O bloco sólido em que uma coluna se apoia perto da altura y, com espaço acima para um bloco conjurado. */
    private static BlockPos floor(ServerWorld w,int x,int y,int z,int up,int down){
        var m=new BlockPos.Mutable();
        for(int dy=up;dy>=-down;dy--){m.set(x,y+dy,z);if(!w.getBlockState(m).getCollisionShape(w,m).isEmpty()&&ElementalTerrainService.canRaise(w,m.up()))return m.toImmutable();}
        return null;
    }
    private static BlockPos floor(ServerWorld w,Vec3d at,int up,int down){return floor(w,(int)Math.floor(at.x),(int)Math.floor(at.y+.2),(int)Math.floor(at.z),up,down);}
    /** Água no fogo: aliados em chamas são apagados e blocos de fogo ao longo do golpe são extintos. */
    private static void douse(ServerPlayerEntity p,Vec3d from,Vec3d dir,double reach,double half){
        var w=p.getServerWorld();Vec3d f=flat(dir),side=new Vec3d(-f.z,0,f.x);var m=new BlockPos.Mutable();
        for(var friend:ClassCombat.allies(p,from,reach))friend.extinguish();
        for(double d=1;d<=reach;d+=1)for(double s=-half;s<=half;s+=1)for(int dy=-1;dy<=1;dy++){
            m.set(from.x+f.x*d+side.x*s,from.y+dy,from.z+f.z*d+side.z*s);
            if(w.getBlockState(m).isIn(BlockTags.FIRE))w.removeBlock(m,false);
        }
    }
    private static void dust(ServerWorld w,Vec3d at,int count,double spread,double speed){
        var state=w.getBlockState(BlockPos.ofFloored(at.x,at.y-.5,at.z));if(state.isAir())state=Blocks.STONE.getDefaultState();
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,state),at.x,at.y+.15,at.z,count,spread,.1,spread,speed);
    }

    // ---------------------------------------------------------------- a rocha do Geomante
    /** Chamado quando um lançamento começa (antes da preparação): a rocha do Geomante é arrancada agora e sobe até a mão. */
    static void begin(ServerPlayerEntity p,CharacterCatalog.Ability a,int delay){
        // F2: the Earth Wall's recall is chosen when the key is pressed: crouching then is enough, not only at the end of the windup.
        if(a.effect().equals("earthwall")||a.effect().equals("pillar")){if(p.isSneaking())RECALL_ASKED.put(p.getUuid(),p.getServerWorld().getTime()+delay+2);else RECALL_ASKED.remove(p.getUuid());}
        if(!a.effect().equals("rockthrow"))return;
        dropHeld(p);
        var rock=tear(p,a,1F,1F,delay+3);
        if(rock!=null)HELD.put(p.getUuid(),rock.getId());
    }
    private static void dropHeld(ServerPlayerEntity p){Integer id=HELD.remove(p.getUuid());if(id!=null&&p.getServerWorld().getEntityById(id) instanceof EarthBoulderEntity old)old.shatter(null);}
    private static EarthBoulderEntity rock(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d at,BlockState state,float size,float power,boolean shard){
        var e=ModEntities.EARTH_BOULDER.create(p.getServerWorld());if(e==null)return null;
        e.setOwner(p);e.configure(state,size,a.id(),power,shard);e.setPosition(at.x,at.y,at.z);
        return p.getServerWorld().spawnEntity(e)?e:null;
    }
    /**
     * Where the Geomancer looks for ground to tear (blocks, radians; a negative turn is to the right): ahead and to the
     * right first, under the hand that will hold the rock, so that it comes straight up into the hand and does not cross
     * the middle of the view; then straight ahead, the left, and farther out.
     */
    private static final double[][] SOURCES={{1.45,-.6},{1.4,0},{1.45,.6},{2.2,-.35},{1.4,-1.3},{2.2,.35},{1.4,1.3},{1.5,-2.2},{1.5,2.2}};
    /**
     * The floor block the rock comes out of: the first one near the Geomancer that may really be taken, else the first
     * one there is (its copy will rise out of it); never the block the Geomancer stands on. Null with no ground in reach.
     */
    private static BlockPos source(ServerPlayerEntity p){
        var w=p.getServerWorld();Vec3d f=flat(p.getRotationVector());BlockPos feet=floor(w,p.getBlockX(),p.getBlockY(),p.getBlockZ(),0,3),copy=null;
        for(double[] c:SOURCES){
            Vec3d d=f.rotateY((float)c[1]).multiply(c[0]);
            BlockPos at=floor(w,(int)Math.floor(p.getX()+d.x),p.getBlockY(),(int)Math.floor(p.getZ()+d.z),1,2);
            if(at==null||at.equals(feet))continue;
            if(ElementalTerrainService.pluckable(p,at))return at;
            if(copy==null)copy=at;
        }
        return copy!=null?copy:feet;
    }
    /**
     * Tears a block out of the ground near the Geomancer and makes it the rock, which starts <b>inside</b> the hole and
     * is held for {@code hold} ticks while it comes up to the hand. The ground cracks around the hole, earth and dust
     * fly, and whoever stands near feels the jolt. Where the world may not be opened (a floor somebody built, protected
     * ground) no block is taken: a copy of the floor rises out of it through a pit that is only drawn. With no ground
     * within reach (in the air, over deep water) the rock takes shape at the hand, out of fragments drawn in to it.
     */
    private static EarthBoulderEntity tear(ServerPlayerEntity p,CharacterCatalog.Ability a,float size,float power,int hold){
        var w=p.getServerWorld();BlockPos src=source(p);int c=col(a);
        if(src==null){
            var rock=rock(p,a,EarthBoulderEntity.handPoint(p),ElementalTerrainService.material(w,p.getBlockPos().down()),size,power,false);
            if(rock==null)return null;
            rock.hold(hold,null,true);AbilityFx.gather(w,rock,rock.getPos(),1.5,c,AimMath.ROCK_LIFT+2);
            sound(w,p.getPos(),.7F,1.25F,"rock_rip","earth_quake");com.aetheria.util.QaCounters.bump("rock_gathered");
            return rock;
        }
        var plucked=ElementalTerrainService.pluck(p,src);Vec3d top=Vec3d.ofCenter(src).add(0,.5,0);
        var rock=rock(p,a,Vec3d.ofBottomCenter(src).add(0,plucked.removed()?.1:.2,0),plucked.state(),size,power,false);
        if(rock==null)return null;
        rock.hold(hold,rock.getPos(),false);
        AbilityFx.cracks(w,top,1.7,c,plucked.removed()?0:1,plucked.removed()?50:ElementalTerrainService.PLUCK_TICKS);
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,plucked.state()),top.x,top.y+.1,top.z,26,.32,.25,.32,.12);
        // (A low puff: thrown any higher it would fly across the view of the one who is aiming.)
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.DUST_PILLAR,plucked.state()),top.x,top.y+.1,top.z,7,.28,.05,.28,.03);
        AbilityFx.shake(w,top,7,5,.3F);sound(w,top,.9F,1,"rock_rip","earth_quake");
        com.aetheria.util.QaCounters.bump(plucked.removed()?"rock_torn":"rock_copied");
        return rock;
    }
    /** O que uma rocha faz quando cai; registrado com a entidade na inicialização. */
    private static final class RockImpact implements EarthBoulderEntity.Impact {
        @Override public boolean strikes(ServerPlayerEntity owner,LivingEntity target){return ClassCombat.enemy(owner,target);}
        @Override public void entity(ServerPlayerEntity owner,EarthBoulderEntity rock,LivingEntity target){
            var a=CharacterCatalog.ability(rock.ability());if(a==null||!CharacterService.get(owner).vocation().equals(a.owner()))return;
            ClassCombat.hit(owner,target,a,rock.power());
            Vec3d v=rock.getVelocity();if(!ClassCombat.boss(target))target.takeKnockback(.6*rock.size(),-v.x,-v.z);
            if(!rock.shard())com.aetheria.network.HitStopPayload.send(owner,2);
            burst(owner,a,rock,target.getBoundingBox().getCenter(),target);
        }
        @Override public void block(ServerPlayerEntity owner,EarthBoulderEntity rock,BlockHitResult hit){
            var a=CharacterCatalog.ability(rock.ability());if(a==null||!CharacterService.get(owner).vocation().equals(a.owner()))return;
            var w=owner.getServerWorld();var temp=ElementalTerrainService.get(w,hit.getBlockPos());
            if(!rock.shard()&&temp!=null&&temp.kind==Kind.WALL&&temp.owner.equals(owner.getUuid())&&temp.group!=0){barrage(owner,a,rock,temp.group);return;}
            if(temp!=null&&temp.raised())ElementalTerrainService.damage(w,hit.getBlockPos(),10*rock.size());
            burst(owner,a,rock,hit.getPos(),null);
        }
    }
    /** A rocha se quebra: o que estiver perto do ponto é pego pelos fragmentos. */
    private static void burst(ServerPlayerEntity p,CharacterCatalog.Ability a,EarthBoulderEntity rock,Vec3d at,LivingEntity struck){
        var w=p.getServerWorld();double radius=rock.shard()?1.4:ClassCombat.zoneRadius(p,a,1.9);
        for(var e:ClassCombat.around(p,at,radius))if(e!=struck)ClassCombat.hit(p,e,a,rock.power()*.4F);
        AbilityFx.reaction(w,at,radius,col(a),FX_ROCK);
        // The crash is heard where the rock lands, not at the thrower: nothing sounds at the Geomancer when it hits.
        sound(w,at,rock.shard()?.6F:1F,rock.shard()?1.2F:.9F,"rock_impact","stun_crash");
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,rock.blockState()),at.x,at.y,at.z,rock.shard()?8:22,.25,.25,.25,.18);
        if(!rock.shard()){
            AbilityFx.shake(w,at,10,5,.45F);com.aetheria.util.QaCounters.bump(struck!=null?"rock_hit_foe":"rock_hit_ground");
            if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.elementalQa"))com.aetheria.Aetheria.LOGGER.info("[ElementalQA] rockImpact sound=({},{},{}) fromThrower={}",
                String.format(java.util.Locale.ROOT,"%.1f",at.x),String.format(java.util.Locale.ROOT,"%.1f",at.y),String.format(java.util.Locale.ROOT,"%.1f",at.z),String.format(java.util.Locale.ROOT,"%.1f",at.distanceTo(p.getPos())));
        }
    }
    /** Uma rocha contra a própria parede do Geomante a quebra para frente: seus blocos seguem voando como um cone de pedregulhos. */
    private static void barrage(ServerPlayerEntity p,CharacterCatalog.Ability a,EarthBoulderEntity rock,int group){
        var w=p.getServerWorld();Vec3d v=rock.getVelocity().multiply(1,0,1);v=v.lengthSquared()<1e-6?flat(p.getRotationVector()):v.normalize();
        var blocks=new ArrayList<>(ElementalTerrainService.group(w,group));Collections.shuffle(blocks,new Random(group));
        ElementalTerrainService.collapse(w,group);WALLS.remove(p.getUuid(),group);
        int thrown=0;
        for(var t:blocks){
            if(thrown>=9)break;
            var shard=rock(p,a,Vec3d.ofCenter(t.pos),t.placed,.55F,rock.power()*.55F,true);if(shard==null)continue;
            shard.release(v.rotateY((float)((w.random.nextDouble()-.5)*.8)).multiply(.85+w.random.nextDouble()*.3).add(0,.12+w.random.nextDouble()*.14,0));thrown++;
        }
        Vec3d at=rock.getPos();com.aetheria.util.QaCounters.bump("wall_barrage");
        AbilityFx.reaction(w,at,3,col(a),FX_ROCK);AbilityFx.ring(w,at.add(0,-.4,0),3.4,col(a),14);AbilityFx.shake(w,at,14,8,.75F);
        sound(w,at,1.2F,.8F,"react_collapse","earth_quake");sound(w,at,.9F,1,"rock_impact","stun_crash");
    }
    /** Colunas de uma jaula ao redor de um bloco: os quatro vizinhos para um corpo de um bloco de largura, o anel inteiro para um maior. */
    private static int cage(ServerPlayerEntity p,BlockPos centre,int radius,int height,BlockState state,int life,float hp,Kind kind){
        var w=p.getServerWorld();int group=ElementalTerrainService.group();
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(radius==1?Math.abs(dx)+Math.abs(dz)!=1:Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
            BlockPos ground=floor(w,centre.getX()+dx,centre.getY(),centre.getZ()+dz,1,2);if(ground==null)continue;
            for(int h=1;h<=height;h++)ElementalTerrainService.raise(p,ground.up(h),state,h,life,hp,group,kind);
        }
        return group;
    }
    /** Um pilar irrompendo sob um ponto: tudo que estiver ali é atingido e jogado para cima, e a coluna fica. */
    private static void pillar(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d at,float scale){
        var w=p.getServerWorld();int c=col(a);
        for(var e:ClassCombat.around(p,at.add(0,.5,0),1.6)){ClassCombat.hit(p,e,a,scale);lift(e,.95);}
        BlockPos ground=floor(w,at,1,3);
        if(ground!=null){var body=ElementalTerrainService.material(w,ground);int group=ElementalTerrainService.group();for(int h=1;h<=3;h++)ElementalTerrainService.raise(p,ground.up(h),body,1+h*2,120,24,group,Kind.PILLAR);}
        AbilityFx.pillar(w,at,.6,c,0,14);AbilityFx.ring(w,at.add(0,.05,0),1.8,c,12);dust(w,at,24,.5,.2);
        AbilityFx.shake(w,at,9,5,.4F);sound(w,at,1,1,"earth_wall","earth_quake");
    }
    /** Uma linha de erupções correndo pelo chão a partir de quem conjura: {@code each} é chamado uma vez por inimigo que ela alcança. */
    /**
     * Where a crack running along the ground comes to next, from {@code last} to the column at (x, z): up a step of one
     * or two blocks, down a drop of up to three, under a low ceiling as well as in the open. Null where a wall or a
     * deeper drop stops it.
     */
    private static Vec3d creep(ServerWorld w,Vec3d last,double x,double z){
        var m=new BlockPos.Mutable();int y=(int)Math.floor(last.y+.2);
        m.set(x,y,z);
        if(!w.getBlockState(m).getCollisionShape(w,m).isEmpty()){
            for(int up=1;up<=2;up++){m.set(x,y+up,z);if(w.getBlockState(m).getCollisionShape(w,m).isEmpty())return new Vec3d(x,y+up+.1,z);}
            return null;
        }
        for(int down=1;down<=4;down++){
            m.set(x,y-down,z);var shape=w.getBlockState(m).getCollisionShape(w,m);
            if(!shape.isEmpty())return new Vec3d(x,m.getY()+Math.min(1,shape.getMax(net.minecraft.util.math.Direction.Axis.Y))+.1,z);
        }
        return null;
    }
    private static boolean line(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d dir,double reach,int style,boolean spikes,BiConsumer<ServerPlayerEntity,LivingEntity> each){
        var w=p.getServerWorld();Vec3d f=flat(dir),start=p.getPos();int steps=(int)Math.min(14,Math.round(reach));
        var points=new ArrayList<Vec3d>();Vec3d last=snap(p,start);
        for(int i=1;i<=steps;i++){Vec3d at=creep(w,last,start.x+f.x*i,start.z+f.z*i);if(at==null)break;points.add(at);last=at;}
        if(points.isEmpty())return false;
        AbilityFx.fissure(w,points.getFirst(),points.getLast(),1.1,col(a),style,points.size(),16);
        var struck=new HashSet<UUID>();
        for(int i=0;i<points.size();i++){
            Vec3d at=points.get(i);int step=i;
            later(p,i+1,q->{
                var qw=q.getServerWorld();
                // F2: a column as tall as the spikes rise, not a ball at the ground: one jumping over the line is still caught,
                // up to 2.6 m off the ground (1.3 m to either side, as before).
                for(var e:ClassCombat.around(q,at.add(0,1.3,0),3))if(column(e,at,1.3,2.6)&&struck.add(e.getUuid())){each.accept(q,e);struck(qw,e,.7F,1.1F,style==0?"rock_impact":"frost_shatter");}
                if(style==0)dust(qw,at,8,.3,.18);else qw.spawnParticles(ParticleTypes.SNOWFLAKE,at.x,at.y+.4,at.z,6,.3,.4,.3,.03);
                // Estalagmites que ficam de pé por menos de um segundo: blocos reais, colocados só no ar e retirados depois.
                if(spikes&&step%2==1){var ground=floor(qw,at,0,1);if(ground!=null)ElementalTerrainService.raise(q,ground.up(),Blocks.POINTED_DRIPSTONE.getDefaultState(),0,14,3,0,Kind.PILLAR);}
            });
        }
        return true;
    }
    /** Prende um alvo em gelo: um golpe, uma jaula de gelo translúcido ao redor e uma tampa quando há espaço. Retorna o grupo da jaula. */
    private static int encase(ServerPlayerEntity p,CharacterCatalog.Ability a,LivingEntity t,float scale,int life){
        var w=p.getServerWorld();ClassCombat.hit(p,t,a,scale);
        AbilityFx.reaction(w,t.getBoundingBox().getCenter(),Math.max(1.4,t.getWidth()+.6),col(a),FX_ICE);sound(w,t.getPos(),1,1,"ice_tomb","frost_shatter");
        if(ClassCombat.boss(t))return 0;
        ClassCombat.status(p,a,t,StatusEffects.SLOWNESS,life,5);t.setVelocity(Vec3d.ZERO);t.velocityModified=true;
        BlockPos base=BlockPos.ofFloored(t.getX(),t.getY()+.2,t.getZ());int height=Math.max(2,(int)Math.ceil(t.getHeight()));int radius=t.getWidth()>1.3?2:1;
        int group=cage(p,base,radius,height,Blocks.ICE.getDefaultState(),life,12,Kind.ICE);
        if(radius==1)ElementalTerrainService.raise(p,base.up(height),Blocks.ICE.getDefaultState(),height+1,life,12,group,Kind.ICE);
        return group;
    }
    private static void detonate(ServerPlayerEntity p,CharacterCatalog.Ability a,List<LivingEntity> burning,float scale,int depth){
        var w=p.getServerWorld();long now=w.getTime();var next=new ArrayList<LivingEntity>();var seen=new HashSet<UUID>();for(var b:burning)seen.add(b.getUuid());
        for(var e:burning){
            if(!e.isAlive())continue;Vec3d at=e.getBoundingBox().getCenter();ClassCombat.hit(p,e,a,scale);
            AbilityFx.reaction(w,at,2.4,col(a),FX_FIRE);w.spawnParticles(ParticleTypes.FLAME,at.x,at.y,at.z,14,.5,.5,.5,.08);
            for(var o:ClassCombat.around(p,at,3))if(seen.add(o.getUuid())){ClassCombat.state(o,State.BURN,now);o.setOnFireFor(3);next.add(o);}
        }
        sound(w,p.getPos(),1,depth==0?1:1.15F,"fire_burst");
        if(depth==0)AbilityFx.shake(w,p.getPos(),12,6,.5F);
        if(depth<2&&!next.isEmpty())later(p,8,q->detonate(q,a,next,scale*.5F,depth+1));
    }
    /** Todo inimigo de pé no chão (ou logo acima dele) dentro de um círculo; não se exige linha de visão, só apoio no chão. */
    private static List<LivingEntity> shaken(ServerPlayerEntity p,Vec3d centre,double reach){
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(centre,centre).expand(reach,3,reach),e->{
            double dy=e.getY()-centre.y;
            return ClassCombat.enemy(p,e)&&dy>-3&&dy<2.5&&(e.isOnGround()||dy<1.2)&&e.squaredDistanceTo(centre.x,e.getY(),centre.z)<=reach*reach;
        });
    }
    private static void reflect(ServerPlayerEntity p,ProjectileEntity s){
        Entity from=s.getOwner();Vec3d v=s.getVelocity();double speed=Math.max(.9,v.length());
        Vec3d back=from!=null&&from.isAlive()&&from.getWorld()==s.getWorld()?from.getBoundingBox().getCenter().subtract(s.getPos()):v.multiply(-1);
        if(back.lengthSquared()<1e-6)back=p.getRotationVector();
        Vec3d out=back.normalize().multiply(speed);
        // O Aeromante vira o dono do tiro, então o que ele atingir agora é creditado a ele.
        s.deflect((shot,hit,random)->{shot.setVelocity(out);shot.velocityDirty=true;},p,p,true);
        s.velocityModified=true;com.aetheria.util.QaCounters.bump("deflected");if(s.getOwner()==p)com.aetheria.util.QaCounters.bump("deflected_owned");
    }

    // ---------------------------------------------------------------- execução
    static boolean execute(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d o,Vec3d dir,double r){
        var a=cast.skill();String effect=a.effect();
        if(!AbilityMath.ELEMENTAL_ENGINE.contains(effect)||AbilityMath.isProjectile(effect))return false;
        var w=p.getServerWorld();long now=w.getTime();int c=col(a);UUID id=p.getUuid();
        switch(effect){
            // ============================================================ GEOMANTE
            case "rockthrow"->{
                float ratio=a.power()/Math.max(.01F,CharacterCatalog.ability(a.id()).power());
                Integer heldId=HELD.remove(id);
                EarthBoulderEntity rock=heldId!=null&&w.getEntityById(heldId) instanceof EarthBoulderEntity held&&held.isAlive()?held:null;
                if(rock!=null){Vec3d hand=EarthBoulderEntity.handPoint(p);rock.setPosition(hand.x,hand.y,hand.z);}
                else{
                    // No rock in the hand (an echo, or the held one was lost): a second one is flung straight out of the ground it is torn from.
                    rock=tear(p,a,cast.echo()?.7F:1F,ratio,1);if(rock==null)break;
                    if(rock.fromGround())rock.setPosition(rock.getX(),rock.getY()+.95,rock.getZ());
                }
                // Thrown at what the player is looking at now: the arc is worked out to pass through that very point.
                Vec3d from=rock.centre();var shot=AimService.shot(p,cast,from,r,AimMath.ROCK_SPEED);
                // F2: a locked foe beyond the ability's reach does not pull the rock past it: the throw falls short at the reach, as an unlocked one does.
                Vec3d point=shot.point();int ticks=shot.ticks();double far=point.distanceTo(from);
                if(far>r+1){point=from.add(point.subtract(from).multiply((r+1)/far));ticks=Math.max(1,(int)Math.round(ticks*(r+1)/far));com.aetheria.util.QaCounters.bump("rock_cut");}
                rock.throwAt(point,ticks);
                if(!cast.echo()&&ClassCombat.augmented(p,a,AbilityMath.Augment.PROJECTILE))for(int side:new int[]{-1,1}){
                    var extra=rock(p,a,rock.getPos(),rock.blockState(),.6F,ratio*AbilityMath.SPLIT_POWER,true);
                    if(extra!=null)extra.throwAt(from.add(point.subtract(from).rotateY(side*.22F)),ticks);
                }
                sound(w,p.getPos(),.8F,.9F,"wind_gust");
            }
            case "earthwall"->{
                if(p.isSneaking()||RECALL_ASKED.getOrDefault(id,Long.MIN_VALUE)>=now){RECALL_ASKED.remove(id);
                    // Recolher: a parede de pé afunda de volta e metade do cooldown volta junto.
                    Integer old=WALLS.remove(id);
                    if(old!=null&&!ElementalTerrainService.collapse(w,old).isEmpty()){
                        var d=SkillDataAttachment.get(p);long end=d.cooldownEnd(a.id());if(end>now)SkillDataAttachment.set(p,d.withCooldown(a.id(),now+(end-now)/2));
                        // F2: sinking the wall is half the work of raising it: half the cost comes back.
                        var res=ResourcesAttachment.get(p);ResourcesAttachment.set(p,a.mana()?res.withMana(res.mana()+a.cost()*.5,ResourceService.maxMana(p)):res.withVigor(res.vigor()+a.cost()*.5,ResourceService.maxVigor(p)));
                        CharacterService.sync(p);com.aetheria.util.QaCounters.bump("wall_recalled");
                        sound(w,p.getPos(),.8F,1.2F,"react_collapse","earth_quake");
                    }else refundHalf(p,a,"message.aetheria.elemental.no_wall");
                    break;
                }
                // F2: the wall rises where the look meets the ground, within the shown reach (never nearer than 2.6 m, so it does not rise under you).
                Vec3d aimed=AimService.ground(p,cast,o,dir,r);double reach=Math.clamp(Math.hypot(aimed.x-p.getX(),aimed.z-p.getZ()),2.6,Math.max(2.6,r));
                Vec3d f=flat(dir),side=new Vec3d(-f.z,0,f.x),centre=p.getPos().add(f.multiply(reach));
                boolean wide=ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE);int half=wide?3:2,life=wide?200:160,group=ElementalTerrainService.group(),placed=0;
                Integer old=WALLS.put(id,group);if(old!=null)ElementalTerrainService.collapse(w,old);
                for(int i=-half;i<=half;i++){
                    BlockPos ground=floor(w,centre.add(side.multiply(i)),2,3);if(ground==null)continue;
                    BlockState body=ElementalTerrainService.material(w,ground),top=ElementalTerrainService.cap(w,ground);
                    for(int h=1;h<=3;h++)if(ElementalTerrainService.raise(p,ground.up(h),h==3?top:body,(h-1)*3+Math.abs(i),life,20,group,Kind.WALL))placed++;
                    // Quem estiver na linha é atingido pelo chão que sobe e jogado para fora dela.
                    for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(ground.up()).expand(.3,1.5,.3),e->ClassCombat.enemy(p,e))){ClassCombat.hit(p,e,a,.6F);lift(e,.45);push(e,p.getPos(),.5,0);}
                }
                if(placed==0){WALLS.remove(id,group);refundHalf(p,a,"message.aetheria.elemental.no_room");break;}
                Vec3d left=snap(p,centre.subtract(side.multiply(half+.5))),right=snap(p,centre.add(side.multiply(half+.5)));
                AbilityFx.fissure(w,left,right,1.2,c,0,5,14);dust(w,snap(p,centre),30,half*.6,.2);
                AbilityFx.shake(w,centre,10,8,.4F);sound(w,centre,1.1F,1,"earth_wall","earth_quake");
            }
            case "pillar"->{
                // F2: crouching for some other reason (at a ledge, sneaking up) no longer drops the pillar under you when
                // an enemy is in your aim: under the feet means looking down, or crouched at the key press with no one aimed at.
                boolean crouched=p.isSneaking()||RECALL_ASKED.getOrDefault(id,Long.MIN_VALUE)>=now;RECALL_ASKED.remove(id);
                LivingEntity aimedAt=AimService.single(p,cast,o,dir,r,.93);
                if(p.getPitch()>55||crouched&&!(aimedAt!=null&&ClassCombat.enemy(p,aimedAt))){
                    com.aetheria.util.QaCounters.bump("pillar_self");
                    // Sob os pés de quem conjura: uma plataforma para alcançar um lugar alto, ou para sair de uma situação ruim.
                    BlockPos ground=floor(w,p.getBlockX(),p.getBlockY(),p.getBlockZ(),1,3);
                    if(ground==null||p.getY()-ground.getY()>2.6){refundHalf(p,a,"message.aetheria.elemental.no_ground");break;}
                    var body=ElementalTerrainService.material(w,ground);int group=ElementalTerrainService.group();
                    p.setVelocity(p.getVelocity().x*.3,1.12,p.getVelocity().z*.3);p.velocityModified=true;p.fallDistance=0;softLand(id,now,60);
                    for(int h=1;h<=4;h++)ElementalTerrainService.raise(p,ground.up(h),body,2+h*2,200,30,group,Kind.PILLAR);
                    Vec3d at=Vec3d.ofBottomCenter(ground.up());AbilityFx.pillar(w,at,.6,c,0,16);dust(w,at,20,.4,.2);sound(w,at,1,1.1F,"earth_wall","earth_quake");
                    break;
                }
                LivingEntity target=aimedAt;boolean aimed=target!=null&&ClassCombat.enemy(p,target);
                if(aimed)com.aetheria.util.QaCounters.bump("pillar_aimed");
                Vec3d at=aimed?target.getPos():AimService.ground(p,cast,o,dir,r);
                pillar(p,a,at,1);
                if(aimed&&ClassCombat.augmented(p,a,AbilityMath.Augment.TARGETED)){
                    var extra=ClassCombat.around(p,at.add(0,.5,0),6).stream().filter(e->e!=target).min(Comparator.comparingDouble(e->e.squaredDistanceTo(at))).orElse(null);
                    if(extra!=null)pillar(p,a,extra.getPos(),AbilityMath.TARGET_EXTRA_POWER);
                }
            }
            case "fissure"->{if(line(p,a,dir,ClassCombat.zoneRadius(p,a,r),0,true,(q,e)->{ClassCombat.hit(q,e,a,1);lift(e,.55);})){AbilityFx.shake(w,p.getPos(),10,8,.5F);sound(w,p.getPos().add(flat(dir).multiply(2)),1.1F,1,"earth_fissure","earth_quake");}}
            case "basaltskin"->{
                int t=ClassCombat.buffTicks(p,a,160);BASALT.put(id,now+t);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,t,0));ClassCombat.absorb(p,6+(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF)?4:0));
                tempMod(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,"basaltskin",.8,EntityAttributeModifier.Operation.ADD_VALUE,now+t);
                AbilityFx.aura(w,p,p.getPos(),1.1,c,6,t);AbilityFx.dome(w,p,p.getPos(),1.2,c,0,30);dust(w,p.getPos(),16,.4,.12);sound(w,p.getPos(),1,1,"basalt_plate","stone_skin");
            }
            case "rockprison"->{
                LivingEntity target=AimService.single(p,cast,o,dir,r,.93);boolean aimed=target!=null&&ClassCombat.enemy(p,target);
                Vec3d at=aimed?target.getPos():AimService.ground(p,cast,o,dir,r);BlockPos centre=BlockPos.ofFloored(at.x,at.y+.2,at.z);
                BlockPos under=floor(w,at,1,3);var body=ElementalTerrainService.material(w,under==null?centre.down():under);
                // Primeiro os quatro pilares externos fecham o terreno, depois a própria jaula sobe e esmaga.
                int outer=cage(p,centre,ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE)?3:2,3,body,16,20,Kind.PRISON);
                for(var e:ClassCombat.around(p,at.add(0,.5,0),2.8)){ClassCombat.hit(p,e,a,.4F);ClassCombat.status(p,a,e,StatusEffects.SLOWNESS,40,3);}
                // F2: the warning ring is the ring the cage follows its foe within (2.6 m), so what is shown is what holds.
                AbilityFx.telegraph(w,at,PRISON_RING,c,12,3);dust(w,at,20,1.4,.15);sound(w,at,1,1.1F,"earth_wall","earth_quake");
                boolean wide=aimed&&target.getWidth()>1.3;
                later(p,12,q->{
                    var qw=q.getServerWorld();ElementalTerrainService.collapse(qw,outer);
                    // The cage comes up round the foe where it has got to, as long as that is still inside the ring that
                    // warned of it; a foe that got clear of the ring has escaped, and the cage closes on the marked ground.
                    boolean held=aimed&&target.isAlive()&&target.getWorld()==qw&&target.squaredDistanceTo(at)<=PRISON_RING*PRISON_RING;
                    Vec3d shut=held?target.getPos():at;BlockPos middle=held?BlockPos.ofFloored(shut.x,shut.y+.2,shut.z):centre;
                    for(var e:ClassCombat.around(q,shut.add(0,.5,0),wide?2.8:1.9))ClassCombat.hit(q,e,a,1);
                    cage(q,middle,wide?2:1,3,body,100,20,Kind.PRISON);
                    com.aetheria.util.QaCounters.bump(held?"prison_followed":"prison_on_mark");
                    AbilityFx.reaction(qw,shut.add(0,1,0),2.2,c,FX_ROCK);AbilityFx.ring(qw,shut.add(0,.05,0),2.4,c,12);AbilityFx.shake(qw,shut,10,7,.6F);sound(qw,shut,1.1F,.85F,"rock_impact","stun_crash");
                });
            }
            case "earthquake"->{
                Vec3d centre=p.getPos();double radius=ClassCombat.zoneRadius(p,a,com.aetheria.util.AbilityMath.cappedArea("earthquake",r,a.range()));
                float[] scale={.55F,.7F,1F};double[] reach={radius*.45,radius*.72,radius};
                AbilityFx.slash(w,p,dir,3,c,AbilityFx.OVERHEAD,8);
                for(int i=0;i<3;i++){
                    int wave=i;
                    later(p,i*10,q->{
                        var qw=q.getServerWorld();
                        // Um tremor percorre o chão: paredes, pilares e a própria prisão do Geomante não protegem ninguém dele.
                        for(var e:shaken(q,centre,reach[wave])){ClassCombat.hit(q,e,a,scale[wave]);lift(e,.38+.08*wave);push(e,centre,.35,0);}
                        // A tremor is in the ground: it passes under whoever is in the air, and the Geomancer is told so on the last wave.
                        if(wave==2&&ClassCombat.around(q,centre.add(0,2,0),reach[wave]).stream().anyMatch(e->!e.isOnGround()&&e.getY()-centre.y>=1.2))
                            q.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.earthquake.airborne").styled(t->t.withColor(c)),true);
                        AbilityFx.ring(qw,centre.add(0,.05,0),reach[wave],c,14);
                        for(int k=0;k<10;k++){double ang=k*Math.PI/5+wave;Vec3d at=snap(q,centre.add(Math.cos(ang)*reach[wave],0,Math.sin(ang)*reach[wave]));dust(qw,at,7,.3,.35);}
                        AbilityFx.shake(qw,centre,reach[wave]+10,10,.6F+.25F*wave);sound(qw,centre,1.1F,.9F-.08F*wave,"earth_quake");
                    });
                }
            }
            // ============================================================ PIROMANTE
            case "flametorrent"->{
                int ticks=40;LivingEntity held=AimService.mark(p,cast,r);
                field(p,a,p.getPos(),true,ticks,4,ClassCombat.zoneRadius(p,a,r),(q,f,age)->{
                    var qw=q.getServerWorld();Vec3d eye=q.getEyePos(),look=held!=null&&held.isAlive()&&held.squaredDistanceTo(eye)<=f.radius*f.radius?AimService.body(held).subtract(eye).normalize():q.getRotationVector();
                    for(var e:ClassCombat.targets(q,eye,f.radius)){Vec3d to=e.getBoundingBox().getCenter().subtract(eye);if(to.lengthSquared()<.01||look.dotProduct(to.normalize())>.8)ClassCombat.hit(q,e,a,.45F);}
                    // Tiros leves derretem no jorro.
                    for(var s:qw.getEntitiesByClass(ProjectileEntity.class,new Box(eye,eye.add(look.multiply(f.radius))).expand(1.2),s->s.isAlive()&&hostileShot(q,s))){
                        Vec3d to=s.getPos().subtract(eye);double l=to.length();if(l>f.radius||l>.3&&look.dotProduct(to.multiply(1/l))<.85)continue;
                        qw.spawnParticles(ParticleTypes.SMOKE,s.getX(),s.getY(),s.getZ(),6,.1,.1,.1,.02);s.discard();
                    }
                    if(age%8==4)sound(qw,q.getPos(),.7F,1,"flame_torrent","fire_burst");
                },null);
                AbilityFx.jet(w,p,r,c,0,ticks);sound(w,p.getPos(),.9F,1,"flame_torrent","fire_burst");
            }
            case "magmaeruption"->{
                LivingEntity target=AimService.single(p,cast,o,dir,r,.93);
                Vec3d mark=target!=null&&ClassCombat.enemy(p,target)?snap(p,target.getPos()):AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,2.8);
                AbilityFx.telegraph(w,mark,radius,c,16,4);AbilityFx.sigil(w,null,mark,radius,c,4,16);ClassAbilities.warn(p,mark,radius,16);
                later(p,16,q->{
                    var qw=q.getServerWorld();Vec3d at=follow(q,target,mark);
                    for(var e:ClassCombat.around(q,at.add(0,.5,0),radius)){ClassCombat.hit(q,e,a,1);lift(e,.8);}
                    AbilityFx.pillar(qw,at,radius*.5,c,3,18);AbilityFx.reaction(qw,at.add(0,.4,0),radius,c,ComboRules.Kind.MAGMA.ordinal());
                    qw.spawnParticles(ParticleTypes.LAVA,at.x,at.y+.3,at.z,14,radius*.3,.2,radius*.3,0);
                    AbilityFx.shake(qw,at,radius+10,8,.7F);sound(qw,at,1.1F,1,"magma_erupt","fire_burst");
                    // A boca da erupção continua queimando por três segundos.
                    field(q,a,at,false,60,20,radius,(qq,f,age)->{
                        var w2=qq.getServerWorld();for(var e:ClassCombat.around(qq,f.center.add(0,.5,0),f.radius))ClassCombat.hit(qq,e,a,.3F);
                        w2.spawnParticles(ParticleTypes.FLAME,f.center.x,f.center.y+.2,f.center.z,10,f.radius*.4,.05,f.radius*.4,.01);
                    },null);
                    HazardZones.add(qw,at,radius,60,q.getUuid(),false);AbilityFx.aura(qw,null,at,radius,c,4,64);
                });
            }
            case "firedash"->{
                Vec3d f=flat(dir);double up=Math.clamp(.42+dir.y*.7,.36,.9);
                p.setVelocity(f.multiply(1.25).add(0,up,0));p.velocityModified=true;p.fallDistance=0;softLand(id,now,50);
                var trail=new ArrayList<Vec3d>();
                field(p,a,p.getPos(),false,80,2,1.3,(q,fl,age)->{
                    var qw=q.getServerWorld();
                    if(age<=14){Vec3d at=snap(q,q.getPos());if(trail.isEmpty()||trail.getLast().squaredDistanceTo(at)>1){trail.add(at);HazardZones.add(qw,at,1.3,(int)(80-age),q.getUuid(),false);}}
                    // F2: the embers glow the whole time they burn, not only in a puff every half second: low flames every other tick, a spark now and then.
                    if(age%2==0)for(Vec3d at:trail){qw.spawnParticles(ParticleTypes.SMALL_FLAME,at.x,at.y+.08,at.z,2,.4,.02,.4,.004);if(age%8==0)qw.spawnParticles(ParticleTypes.LAVA,at.x,at.y+.1,at.z,1,.3,0,.3,0);}
                    if(age%10!=0)return;
                    var seen=new HashSet<UUID>();
                    // F2: what the embers burn is heard where it burns, softly (a crackle, not the dash's own roar).
                    for(Vec3d at:trail){for(var e:ClassCombat.around(q,at.add(0,.4,0),1.3))if(seen.add(e.getUuid())&&ClassCombat.hit(q,e,a,.4F)>0)struck(qw,e,.4F,1.3F,"amb_ember","fire_burst");qw.spawnParticles(ParticleTypes.FLAME,at.x,at.y+.15,at.z,3,.4,.05,.4,.01);}
                },null);
                AbilityFx.streak(w,p.getPos().add(0,.6,0),p.getPos().add(f.multiply(4)).add(0,1.2,0),.6,c,false,10);AbilityFx.burst(w,p.getPos().add(0,.3,0),1.2,c);
                w.spawnParticles(ParticleTypes.FLAME,p.getX(),p.getY()+.2,p.getZ(),18,.3,.1,.3,.08);sound(w,p.getPos(),1,1,"ember_dash","fire_burst");
                ClassAbilities.arrive(p,a,12);
            }
            case "ashmantle"->{
                int t=ClassCombat.buffTicks(p,a,200);ASH.put(id,now+t);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE,t,0));ClassCombat.absorb(p,5+(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF)?4:0),t);p.extinguish();// F2: the hearts last as long as the mantle (they used to outlast it by 2 s).
                AbilityFx.aura(w,p,p.getPos(),1.1,c,4,t);AbilityFx.burst(w,p.getEyePos(),1.2,c);sound(w,p.getPos(),1,1,"flame_torrent","power_up");
            }
            case "chaincombust"->{
                double radius=ClassCombat.zoneRadius(p,a,com.aetheria.util.AbilityMath.cappedArea("chaincombust",r,a.range()));var burning=new ArrayList<LivingEntity>();
                // F2: the flames are what is called on, so a burning foe answers through a wall as well: no sight needed, only the radius.
                for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(p.getEyePos(),p.getEyePos()).expand(radius),v->ClassCombat.enemy(p,v)&&v.getBoundingBox().getCenter().squaredDistanceTo(p.getEyePos())<radius*radius))if(e.isOnFire()||ClassCombat.has(e,State.BURN,now))burning.add(e);
                if(burning.isEmpty()){refundHalf(p,a,"message.aetheria.elemental.no_burning");AbilityFx.burst(w,p.getEyePos(),.8,c);break;}
                AbilityFx.ring(w,p.getPos().add(0,.05,0),radius,c,12);detonate(p,a,burning,1,0);
            }
            case "supernova"->{
                Vec3d at=AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,5);
                AbilityFx.telegraph(w,at,radius,c,30,6);
                // F2: the ring of pillars that follows reaches 2.3 m past the blast; its own warning fills until they rise, and creatures are warned out to its edge.
                AbilityFx.telegraph(w,at,radius+2.3,c,36,4);ClassAbilities.warn(p,at,radius+2.3,36);
                Vec3d sky=at.add(-2,16,-3);AbilityFx.orb(w,sky,at.subtract(sky).multiply(1/30.0),1.4,c,AbilityFx.ORB_GLOW,30);
                sound(w,at,1.2F,1,"solar_fall","cue_meteor");
                later(p,30,q->{
                    var qw=q.getServerWorld();
                    for(var e:ClassCombat.around(q,at.add(0,.6,0),radius)){ClassCombat.hit(q,e,a,1);e.setOnFireFor(4);push(e,at,.9,.4);}
                    AbilityFx.burst(qw,at.add(0,.8,0),radius,c);AbilityFx.ring(qw,at.add(0,.05,0),radius*1.4,c,20);AbilityFx.reaction(qw,at.add(0,.6,0),radius,c,FX_FIRE);
                    qw.spawnParticles(ParticleTypes.EXPLOSION,at.x,at.y+.6,at.z,6,radius*.3,.4,radius*.3,0);qw.spawnParticles(ParticleTypes.FLAME,at.x,at.y+.4,at.z,40,radius*.4,.3,radius*.4,.12);
                    AbilityFx.shake(qw,at,radius+18,14,1.1F);sound(qw,at,1.3F,.8F,"fire_burst");sound(qw,at,1,.7F,"stun_crash");
                    later(q,6,q2->{
                        var w2=q2.getServerWorld();
                        for(int i=0;i<6;i++){double ang=i*Math.PI/3;Vec3d pt=snap(q2,at.add(Math.cos(ang)*(radius+.6),0,Math.sin(ang)*(radius+.6)));AbilityFx.pillar(w2,pt,.7,c,3,14);for(var e:ClassCombat.around(q2,pt.add(0,.5,0),1.7))ClassCombat.hit(q2,e,a,.5F);}
                        sound(w2,at,1,1.1F,"magma_erupt","fire_burst");
                    });
                });
            }
            // ============================================================ HIDROMANTE
            case "waterwhip"->{
                Vec3d eye=p.getEyePos();
                for(var e:ClassCombat.targets(p,eye,r)){
                    Vec3d to=e.getBoundingBox().getCenter().subtract(eye);if(to.lengthSquared()>=.01&&dir.dotProduct(to.normalize())<=.6)continue;
                    boolean wet=ClassCombat.has(e,State.SOAKED,now);
                    // F2: the lash wets the foe but leaves its burning alone, so it does not undo an allied pyromancer's fire.
                    if(ClassCombat.hit(p,e,a,1)>0){if(wet)pull(e,p.getPos(),.7,.15);else push(e,p.getPos(),.4,.1);struck(w,e,.8F,1,"wave_crash","water_splash");}
                }
                douse(p,p.getPos().add(0,.5,0),dir,Math.min(r,8),2);
                AbilityFx.arc(w,p,dir,r,c,AbilityFx.ARC_WATER,0,9);w.spawnParticles(ParticleTypes.SPLASH,eye.x+dir.x*2,eye.y-.4,eye.z+dir.z*2,14,.8,.2,.8,.1);sound(w,eye.add(dir.multiply(Math.min(r,4))),.7F,1,"water_whip","water_splash");
            }
            case "tidalwave"->{
                Vec3d f=flat(dir),side=new Vec3d(-f.z,0,f.x),start=snap(p,p.getPos().add(f.multiply(1.2)));
                double half=ClassCombat.zoneRadius(p,a,2.5),speed=.6;int life=(int)Math.ceil(Math.min(14,r)/speed);var struck=new HashSet<UUID>();
                int fx=AbilityFx.wave(w,null,start,f.multiply(speed),half,c,0,life);
                field(p,a,start,false,life,1,half,(q,fl,age)->{
                    var qw=q.getServerWorld();long t=qw.getTime();Vec3d next=snap(q,fl.center.add(f.multiply(speed)));
                    // Uma onda quebra numa parede ou num degrau mais alto que ela.
                    if(Math.abs(next.y-fl.center.y)>1.6){AbilityFx.end(qw,fx,fl.center,half,c);fl.duration=(int)age;return;}
                    fl.center=next;
                    for(var e:qw.getEntitiesByClass(LivingEntity.class,new Box(next,next).expand(half+1.5,3,half+1.5),e->ClassCombat.enemy(q,e))){
                        Vec3d rel=e.getPos().subtract(next);double fw=rel.dotProduct(f),lat=rel.dotProduct(side);
                        if(Math.abs(lat)>half||fw<-1.2||fw>1.4||Math.abs(rel.y)>2.6)continue;
                        if(struck.add(e.getUuid())){ClassCombat.hit(q,e,a,1);struck(qw,e,.9F,1,"wave_crash","water_splash");}else ClassCombat.state(e,State.SOAKED,t);
                        e.extinguish();
                        if(!ClassCombat.boss(e)){e.setVelocity(f.x*speed*1.05,Math.max(e.getVelocity().y,.12),f.z*speed*1.05);e.velocityModified=true;}
                    }
                    if(age%2==0)douse(q,next.add(0,.5,0),f,1,half);
                    if(age%3==0)qw.spawnParticles(ParticleTypes.SPLASH,next.x,next.y+.6,next.z,16,half*.5,.4,half*.5,.12);
                },null);
                sound(w,start,1.1F,1,"wave_crash","water_splash");
            }
            case "geyser"->{
                LivingEntity target=AimService.single(p,cast,o,dir,r,.93);
                Vec3d mark=target!=null&&ClassCombat.enemy(p,target)?snap(p,target.getPos()):AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,2.2);
                AbilityFx.telegraph(w,mark,radius,c,14,3);ClassAbilities.warn(p,mark,radius,14);
                later(p,14,q->{
                    var qw=q.getServerWorld();long t=qw.getTime();Vec3d at=follow(q,target,mark);
                    for(var e:ClassCombat.around(q,at.add(0,.5,0),radius)){
                        e.extinguish();if(ClassCombat.hit(q,e,a,1)<=0||ClassCombat.boss(e))continue;
                        e.setVelocity(e.getVelocity().x*.2,1.15,e.getVelocity().z*.2);e.velocityModified=true;
                        FALLS.add(new Fall(q.getUuid(),e,a,t+10,t+100,qw.getRegistryKey()));
                    }
                    AbilityFx.pillar(qw,at,radius*.55,c,4,22);AbilityFx.ring(qw,at.add(0,.05,0),radius*1.2,c,12);
                    qw.spawnParticles(ParticleTypes.SPLASH,at.x,at.y+1,at.z,40,radius*.3,1.6,radius*.3,.3);
                    AbilityFx.shake(qw,at,9,5,.35F);sound(qw,at,1.1F,1,"geyser_burst","water_splash");
                });
            }
            case "tidesurf"->{
                // F2: dry, the surf covers the shown reach; in water or rain, half as far again (and faster), as the description says.
                boolean wet=p.isTouchingWaterOrRain();double speed=wet?1.0:.74;int ticks=Math.max(4,(int)Math.round(((wet?r*1.55:r)-SURF_COAST)/speed));var struck=new HashSet<UUID>();
                softLand(id,now,ticks+20);
                field(p,a,p.getPos(),true,ticks,1,1.7,(q,fl,age)->{
                    // F2: the crest follows the look (you can turn while riding it), and crouching lets it carry you no further.
                    var qw=q.getServerWorld();Vec3d f=flat(q.getRotationVector());Vec3d side=new Vec3d(-f.z,0,f.x);
                    if(q.isSneaking()){q.setVelocity(q.getVelocity().multiply(.5,1,.5));q.velocityModified=true;return;}
                    q.setVelocity(f.x*speed,q.isOnGround()||q.horizontalCollision?.18:Math.max(-.05,q.getVelocity().y*.5),f.z*speed);q.velocityModified=true;q.fallDistance=0;
                    for(var e:ClassCombat.around(q,q.getPos().add(0,.6,0),1.7)){
                        if(!struck.add(e.getUuid()))continue;
                        // F2: the one the wave throws aside is heard being thrown, a splash where it is struck.
                        if(ClassCombat.hit(q,e,a,.8F)>0)struck(qw,e,.6F,1.1F,"water_splash","wave_crash");
                        if(!ClassCombat.boss(e)){double s=e.getPos().subtract(q.getPos()).dotProduct(side)>=0?1:-1;e.addVelocity(side.x*s*.6,.25,side.z*s*.6);e.velocityModified=true;}
                    }
                    qw.spawnParticles(ParticleTypes.SPLASH,q.getX(),q.getY()+.1,q.getZ(),8,.5,.05,.5,.1);
                },null);
                AbilityFx.wave(w,p,p.getPos(),flat(dir).multiply(speed),1.3,c,1,ticks);sound(w,p.getPos(),1,wet?1.15F:1,"tide_surf","water_splash");
                ClassAbilities.arrive(p,a,ticks);
            }
            case "glacialprison"->{
                LivingEntity target=AimService.single(p,cast,o,dir,r,.93);
                if(target!=null&&ClassCombat.enemy(p,target)&&(ClassCombat.has(target,State.SOAKED,now)||target.isTouchingWaterOrRain())){
                    encase(p,a,target,1,100);
                    if(ClassCombat.augmented(p,a,AbilityMath.Augment.TARGETED)){
                        var extra=ClassCombat.around(p,target.getPos().add(0,.5,0),6).stream().filter(e->e!=target).findFirst().orElse(null);
                        if(extra!=null)encase(p,a,extra,AbilityMath.TARGET_EXTRA_POWER,100);
                    }
                    break;
                }
                // Nenhum alvo encharcado sob a mira: em vez disso, um arco de gelo para se abrigar atrás.
                Vec3d f=flat(dir),side=new Vec3d(-f.z,0,f.x),centre=p.getPos().add(f.multiply(2.6));int group=ElementalTerrainService.group(),placed=0;
                for(int i=-2;i<=2;i++){
                    BlockPos ground=floor(w,centre.add(side.multiply(i)).subtract(f.multiply(Math.abs(i)*.5)),2,3);if(ground==null)continue;
                    for(int h=1;h<=3;h++)if(ElementalTerrainService.raise(p,ground.up(h),Blocks.ICE.getDefaultState(),(h-1)*2+Math.abs(i),120,12,group,Kind.ICE))placed++;
                }
                if(placed==0){refundHalf(p,a,"message.aetheria.elemental.no_room");break;}
                AbilityFx.reaction(w,snap(p,centre).add(0,1,0),2.4,c,FX_ICE);sound(w,centre,1,1.1F,"ice_tomb","frost_shatter");
            }
            case "restoringtide"->{
                boolean bless=ClassCombat.augmented(p,a,AbilityMath.Augment.HEAL);float amount=Math.min(AbilityMath.HEAL_CAP,ClassCombat.power(p,a))*(bless?AbilityMath.HEAL_BONUS:1);double radius=Math.max(4,r);
                for(var friend:ClassCombat.allies(p,p.getPos(),radius)){
                    friend.heal(amount);friend.extinguish();friend.removeStatusEffect(StatusEffects.POISON);friend.removeStatusEffect(StatusEffects.WITHER);if(bless)ClassCombat.cleanse(friend);
                }
                // F2: the clan's pets, mounts, dragons and companions are washed too.
                for(var beast:ClassCombat.allyCreatures(p,p.getPos(),radius)){
                    beast.heal(amount);beast.extinguish();beast.removeStatusEffect(StatusEffects.POISON);beast.removeStatusEffect(StatusEffects.WITHER);if(bless)ClassCombat.cleanse(beast);com.aetheria.util.QaCounters.bump("heal_creature");
                }
                field(p,a,p.getPos(),false,100,20,radius*.85,(q,fl,age)->{
                    for(var friend:ClassCombat.allies(q,fl.center,fl.radius))friend.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,45,0,false,true));
                    for(var beast:ClassCombat.allyCreatures(q,fl.center,fl.radius))beast.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,45,0,false,true));
                    AbilityFx.ring(q.getServerWorld(),fl.center.add(0,.05,0),fl.radius,c,14);
                    // F2: the healing mist breathes with its own soft veil each time it restores, not the heal's chime again.
                    sound(q.getServerWorld(),fl.center.add(0,1,0),.35F,1.1F,"mist_veil","water_splash");
                },null);
                AbilityFx.ring(w,p.getPos().add(0,.05,0),radius,c,18);AbilityFx.aura(w,p,p.getPos(),1.1,c,1,30);AbilityFx.reaction(w,p.getPos().add(0,1,0),radius*.6,c,FX_WATER);
                w.spawnParticles(ParticleTypes.SPLASH,p.getX(),p.getY()+.4,p.getZ(),30,radius*.4,.3,radius*.4,.1);sound(w,p.getPos(),1,1,"tide_heal","heal_sparkle");
            }
            case "maelstrom"->{
                Vec3d at=AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,6);
                field(p,a,at,false,60,5,radius,(q,fl,age)->{
                    var qw=q.getServerWorld();long t=qw.getTime();
                    for(var e:ClassCombat.around(q,fl.center.add(0,.6,0),fl.radius)){
                        ClassCombat.state(e,State.SOAKED,t);if(age%20==0)ClassCombat.hit(q,e,a,.25F);
                        if(ClassCombat.boss(e))continue;
                        Vec3d d=fl.center.subtract(e.getPos()).multiply(1,0,1);double l=d.length();if(l<.6)continue;
                        d=d.multiply(1/l);e.setVelocity(d.x*.3-d.z*.14,Math.min(e.getVelocity().y,.05),d.z*.3+d.x*.14);e.velocityModified=true;
                    }
                    if(age%20==0)sound(qw,fl.center,.8F,1,"maelstrom","water_splash");
                    qw.spawnParticles(ParticleTypes.SPLASH,fl.center.x,fl.center.y+.3,fl.center.z,12,fl.radius*.4,.1,fl.radius*.4,.1);
                },(q,fl)->{
                    var qw=q.getServerWorld();
                    // Balance 14/12: the collapse strikes the whole whirl, so whoever it pulled is struck (it reached 3.6 m of a 6 m pull).
                    for(var e:ClassCombat.around(q,fl.center.add(0,.6,0),fl.radius))ClassCombat.hit(q,e,a,1);
                    AbilityFx.reaction(qw,fl.center.add(0,.8,0),fl.radius,c,FX_WATER);AbilityFx.ring(qw,fl.center.add(0,.05,0),fl.radius,c,12);AbilityFx.shake(qw,fl.center,12,7,.6F);sound(qw,fl.center,1.2F,.8F,"geyser_burst","stun_crash");
                });
                // The water gathers with a splash; the roar of the maelstrom is kept for the pulses that hurt.
                AbilityFx.tornado(w,null,at,Vec3d.ZERO,radius,c,2,64);sound(w,at,1.1F,1,"water_splash","wave_crash");
                // F2: the implosion's circle fills over the three seconds, so the edge knows to get out (balance 14/12: it is the whole whirl now).
                AbilityFx.telegraph(w,at.add(0,.05,0),radius,c,60,4);
            }
            // ============================================================ AEROMANTE
            case "gustdeflect"->{
                Vec3d eye=p.getEyePos();double reach=ClassCombat.zoneRadius(p,a,r);
                for(var e:ClassCombat.targets(p,eye,reach)){Vec3d to=e.getBoundingBox().getCenter().subtract(eye);if(to.lengthSquared()<.01||dir.dotProduct(to.normalize())>.35){ClassCombat.hit(p,e,a,1);push(e,p.getPos(),1.4,.35);}}
                int turned=deflectShots(p,eye,dir,reach);
                AbilityFx.slash(w,p,dir,reach,c,AbilityFx.SOUND_CONE,12);AbilityFx.arc(w,p,dir,reach,c,AbilityFx.ARC_WIND,2,10);
                sound(w,p.getPos(),1,1,turned>0?"air_deflect":"wind_gust","wind_gust");
                if(turned>0)p.sendMessage(Text.translatable("message.aetheria.elemental.deflected",turned),true);
                // Balance 14/12: the gust keeps turning shots for a second in front of you (it only did in the instant of the cast).
                for(int t=2;t<=GUST_WINDOW;t+=2)later(p,t,q->{int n=deflectShots(q,q.getEyePos(),q.getRotationVector(),reach);if(n>0){sound(q.getServerWorld(),q.getPos(),.8F,1.1F,"air_deflect","wind_gust");q.sendMessage(Text.translatable("message.aetheria.elemental.deflected",n),true);com.aetheria.util.QaCounters.bump("gust_late_deflect");}});
            }
            case "zephyrstep"->{
                Vec3d f=flat(dir);double up=Math.clamp(.85+dir.y*.5,.7,1.05);
                p.setVelocity(f.multiply(.8).add(0,up,0));p.velocityModified=true;p.fallDistance=0;
                int t=ClassCombat.buffTicks(p,a,80);GLIDE.put(id,now+t);ALOFT.remove(id);softLand(id,now,t+40);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING,t,0,false,false));if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);
                AbilityFx.vortex(w,p.getPos(),2.2,c,1,16);AbilityFx.ring(w,p.getPos().add(0,.05,0),2.2,c,10);sound(w,p.getPos(),1,1.1F,"wind_gust");
                ClassAbilities.arriveOnLanding(p,a,4);
            }
            case "tornado"->{
                Vec3d f=flat(dir),start=snap(p,p.getPos().add(f.multiply(2)));double radius=ClassCombat.zoneRadius(p,a,2.6),speed=.28;
                int life=(int)Math.min(80,Math.ceil(r/speed)+10);int[] tint={c};
                int fx=AbilityFx.tornado(w,null,start,f.multiply(speed),radius,c,0,life);
                field(p,a,start,false,life,1,radius,(q,fl,age)->{
                    var qw=q.getServerWorld();long t=qw.getTime();Vec3d next=snap(q,fl.center.add(f.multiply(speed)));
                    if(Math.abs(next.y-fl.center.y)>1.6){AbilityFx.end(qw,fx,fl.center,radius,tint[0]);fl.duration=(int)age;return;}
                    fl.center=next;
                    if(age%5!=0)return;
                    for(var e:ClassCombat.around(q,next.add(0,1,0),fl.radius+.6)){
                        if(age%10==0){
                            // O que o funil engole o colore: fogo, raio, geada ou água recolhidos de uma vítima.
                            var before=ClassCombat.statesOf(e,t);
                            if(ClassCombat.hit(q,e,a,.35F)>0)for(State s:List.of(State.BURN,State.SHOCK,State.CHILL,State.SOAKED))if(before.contains(s)){if(tint[0]!=s.color){tint[0]=s.color;AbilityFx.recolor(qw,fx,next,s.color);}break;}
                        }
                        if(ClassCombat.boss(e))continue;
                        Vec3d d=next.subtract(e.getPos()).multiply(1,0,1);double l=d.length();Vec3d in=l<.3?Vec3d.ZERO:d.multiply(.3/l);
                        e.setVelocity(in.x,.24,in.z);e.velocityModified=true;
                    }
                    if(age%20==0)sound(qw,next,.8F,1,"tornado_howl","wind_gust");
                },null);
                sound(w,start,1,1,"tornado_howl","wind_gust");
            }
            case "vacuum"->{
                LivingEntity target=AimService.single(p,cast,o,dir,r,.93);
                Vec3d at=(target!=null&&ClassCombat.enemy(p,target)?target.getPos():AimService.ground(p,cast,o,dir,r)).add(0,1,0);double radius=ClassCombat.zoneRadius(p,a,5);
                for(var e:ClassCombat.around(p,at,radius)){
                    interrupt(e);ClassCombat.state(e,State.WINDSWEPT,now);
                    if(ClassCombat.boss(e))continue;
                    Vec3d d=at.subtract(e.getBoundingBox().getCenter());double l=d.length();if(l<.4)continue;
                    Vec3d v=d.multiply(Math.min(1.5,l*.36)/l);e.setVelocity(v.x,v.y*.6+.12,v.z);e.velocityModified=true;
                }
                AbilityFx.vortex(w,at.add(0,-1,0),radius,c,0,10);sound(w,at,1,1,"vacuum_pop","wind_gust");
                // F2: the blow that follows the pull is shown filling until it strikes. Balance 14/12: it reaches 70% of the pull
                // (3.5 m of 5), where the pull throws the foes it caught, instead of 2.4 m.
                double blast=radius*VACUUM_BLAST;
                AbilityFx.telegraph(w,at.add(0,-.95,0),blast,c,6,3);
                later(p,6,q->{
                    var qw=q.getServerWorld();for(var e:ClassCombat.around(q,at,blast))ClassCombat.hit(q,e,a,1);
                    AbilityFx.reaction(qw,at,blast,c,ComboRules.Kind.SWIRL.ordinal());AbilityFx.burst(qw,at,1.4,c);
                });
            }
            case "galebarrage"->{
                // Três cortes, cada um num leque mais largo que o anterior; os seguintes caem nos ticks em que a coreografia alterna as mãos.
                int stage=cast.echo()?Math.min(2,BARRAGE.merge(id,1,Integer::sum)):0;if(!cast.echo())BARRAGE.put(id,0);
                double[] dots={.6,.45,.3};float[] scale={.7F,.8F,1F};double reach=r*(.8+.1*stage);Vec3d eye=p.getEyePos(),look=dir.normalize();
                for(var e:ClassCombat.targets(p,eye,reach)){Vec3d to=e.getBoundingBox().getCenter().subtract(eye);if(to.lengthSquared()<.01||look.dotProduct(to.normalize())>dots[stage]){ClassCombat.hit(p,e,a,scale[stage]);struck(w,e,.7F,1.2F+stage*.1F,"wind_slice","wind_gust");}}
                AbilityFx.arc(w,p,look,reach,c,AbilityFx.ARC_WIND,stage,8);sound(w,eye.add(look.multiply(Math.min(reach,3))),.5F,1+stage*.1F,"wind_gust","wind_slice");
                if(!cast.echo())for(int after:AbilityMath.followUpTicks(effect))ClassCombat.CASTS.add(new ClassCombat.Cast(id,a,o,dir,now,after,w.getRegistryKey(),true,cast.lock(),cast.assist()));
            }
            case "stormeye"->{
                int t=ClassCombat.buffTicks(p,a,160);STORM.put(id,now+t);double radius=ClassCombat.zoneRadius(p,a,4);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,t,2));if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);
                tempMod(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,"stormeye",1,EntityAttributeModifier.Operation.ADD_VALUE,now+t);
                field(p,a,p.getPos(),true,t,10,radius,(q,fl,age)->{
                    var qw=q.getServerWorld();for(var e:ClassCombat.around(q,q.getPos().add(0,1,0),fl.radius))ClassCombat.hit(q,e,a,.5F);
                    AbilityFx.ring(qw,q.getPos().add(0,.05,0),fl.radius,c,8);if(age%40==0)sound(qw,q.getPos(),.7F,1,"tornado_howl","wind_gust");
                },null);
                AbilityFx.tornado(w,p,p.getPos(),Vec3d.ZERO,radius*.6,c,1,t);sound(w,p.getPos(),1,1,"tornado_howl","wind_gust");
            }
            // ============================================================ CAVALEIRO DO VAZIO
            case "riftslash"->{
                Vec3d from=p.getEyePos().add(0,-.3,0),to=from.add(dir.multiply(r));
                // F2: the band is measured to the foe's body, not its middle: one standing a little above or below the line is still cut.
                for(var e:ClassCombat.targets(p,from.add(dir.multiply(r/2)),r/2+2.5))if(toBody(e,from,to)<1.2)ClassCombat.hit(p,e,a,1);
                AbilityFx.arc(w,p,dir,r,c,AbilityFx.ARC_VOID,0,8);AbilityFx.rift(w,from.add(dir.multiply(1)),to,.9,c,14);sound(w,p.getPos(),.9F,1,"void_rift","shadow_step");
                // O corte fica aberto por meio segundo e morde de novo o que ainda estiver dentro dele.
                if(!cast.echo())later(p,10,q->{
                    for(var e:ClassCombat.around(q,from.add(dir.multiply(r/2)),r/2+2.5))if(toBody(e,from,to)<1.3)ClassCombat.hit(q,e,a,.5F);
                    AbilityFx.burst(q.getServerWorld(),from.add(dir.multiply(r*.6)),.9,c);
                });
            }
            case "voidstep"->{
                Vec3d from=p.getPos(),goal=ClassCombat.path(p,dir,r);if(!ClassCombat.teleport(p,goal)){ClassAbilities.denied(p,a,"message.aetheria.ability.teleport_denied");break;}
                AbilityFx.rift(w,from.add(0,.1,0),from.add(0,2.2,0),.8,c,22);AbilityFx.streak(w,from.add(0,1,0),goal.add(0,1,0),.35,c,false,8);AbilityFx.burst(w,goal.add(0,1,0),1,c);
                AbilityFx.sigil(w,null,from,1.2,c,0,20);ClassAbilities.warn(p,from,3,20);sound(w,from,.9F,1,"void_rift","blink");
                // O eco deixado para trás é real por um segundo, depois se desfaz.
                later(p,20,q->{
                    var qw=q.getServerWorld();for(var e:ClassCombat.around(q,from.add(0,.8,0),3))ClassCombat.hit(q,e,a,1);
                    AbilityFx.reaction(qw,from.add(0,1,0),3,c,FX_VOID);AbilityFx.ring(qw,from.add(0,.05,0),3,c,12);sound(qw,from,1,1,"void_echo","stun_crash");
                });
                ClassAbilities.arrive(p,a,1);
            }
            case "gravitywell"->{
                Vec3d at=AimService.ground(p,cast,o,dir,r).add(0,.2,0);double radius=ClassCombat.zoneRadius(p,a,4.5);
                field(p,a,at,false,60,5,radius,(q,fl,age)->{
                    for(var e:ClassCombat.around(q,fl.center.add(0,.8,0),fl.radius)){/* Balance 14/12: a stronger pull and Slowness III (it was .22 and II: ordinary monsters walked out of it). */ClassCombat.status(q,a,e,StatusEffects.SLOWNESS,15,2);pull(e,fl.center,.35,0);}
                },(q,fl)->{
                    var qw=q.getServerWorld();for(var e:ClassCombat.around(q,fl.center.add(0,.8,0),fl.radius))ClassCombat.hit(q,e,a,1);
                    AbilityFx.reaction(qw,fl.center.add(0,.8,0),fl.radius,c,FX_VOID);AbilityFx.ring(qw,fl.center.add(0,.05,0),fl.radius,c,12);AbilityFx.shake(qw,fl.center,12,7,.6F);sound(qw,fl.center,1.1F,.9F,"void_echo","stun_crash");
                });
                AbilityFx.vortex(w,at,radius,c,0,64);AbilityFx.dome(w,null,at,radius*.5,c,2,60);sound(w,at,1,1,"abyss_pulse");
            }
            case "shadowecho"->{
                Vec3d at=AimService.ground(p,cast,o,dir,r);boolean deep=ClassCombat.augmented(p,a,AbilityMath.Augment.SUMMON);int life=deep?150:100;float bonus=deep?1.25F:1F;
                field(p,a,at,false,life,20,4,(q,fl,age)->{
                    var qw=q.getServerWorld();
                    var e=ClassCombat.around(q,fl.center.add(0,1,0),fl.radius).stream().min(Comparator.comparingDouble(v->v.squaredDistanceTo(fl.center))).orElse(null);
                    if(e==null||ClassCombat.hit(q,e,a,.7F*bonus)<=0)return;
                    AbilityFx.rift(qw,fl.center.add(0,1,0),e.getBoundingBox().getCenter(),.5,c,8);sound(qw,fl.center,.6F,1.2F,"void_rift","shadow_step");
                },null);
                AbilityFx.pillar(w,at,.45,c,0,life);AbilityFx.sigil(w,null,at,1.1,c,0,life);AbilityFx.aura(w,null,at,.8,c,8,life);sound(w,at,1,1,"void_echo","summon_appear");
            }
            case "drainblade"->{
                int t=ClassCombat.buffTicks(p,a,160);DRAIN.put(id,now+t);if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);
                AbilityFx.aura(w,p,p.getPos(),1,c,8,t);AbilityFx.burst(w,p.getEyePos(),1.1,c);sound(w,p.getPos(),1,1,"shadow_drain","power_up");
            }
            case "silenceveil"->{
                Vec3d at=p.getPos();double radius=ClassCombat.zoneRadius(p,a,5);int life=100;
                field(p,a,at,false,life,10,radius,(q,fl,age)->{
                    var qw=q.getServerWorld();long t=qw.getTime();boolean inside=q.getPos().squaredDistanceTo(fl.center)<fl.radius*fl.radius;int heard=0;
                    for(var e:ClassCombat.around(q,fl.center.add(0,.8,0),fl.radius)){
                        ClassCombat.state(e,State.EXPOSE,t);interrupt(e);
                        // F2: every pulse marks the one it touches; the wounding one is heard there.
                        Vec3d mid=e.getBoundingBox().getCenter();qw.spawnParticles(ParticleTypes.SQUID_INK,mid.x,mid.y,mid.z,4,.25,.3,.25,.01);
                        if(age%20==0){ClassCombat.hit(q,e,a,.3F);if(heard++<6)struck(qw,e,.45F,.8F,"void_echo","shadow_drain");}else ClassCombat.status(q,a,e,StatusEffects.WEAKNESS,30,0);
                        // Dentro do véu quem conjura não faz nenhum som pelo qual possa ser caçado.
                        if(inside&&e instanceof MobEntity mob&&mob.getTarget()==q&&!ClassCombat.boss(e))mob.setTarget(null);
                    }
                    if(inside)q.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY,15,0,false,false));
                },null);
                AbilityFx.dome(w,null,at,radius,c,2,life);AbilityFx.sigil(w,null,at,radius,c,0,life);sound(w,at,1,.8F,"void_rift","mist_veil");
                // F2: between the pulses too, a creature that turns back to the hidden caster loses them again on the very next tick.
                hush(p,at,radius,w.getTime()+life+(ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE)?10:0));
            }
            case "voidrend"->{
                var chain=new ArrayList<LivingEntity>();var seen=new HashSet<UUID>();
                // F2: the rend opens on the foe you aim at or have locked; only with none in the look does it fall on the nearest.
                LivingEntity aimed=AimService.single(p,cast,o,dir,r,.9);
                LivingEntity current=aimed!=null&&ClassCombat.enemy(p,aimed)?aimed:ClassCombat.targets(p,p.getEyePos(),r).stream().min(Comparator.comparingDouble(e->e.squaredDistanceTo(p))).orElse(null);
                while(current!=null&&chain.size()<5){
                    chain.add(current);seen.add(current.getUuid());LivingEntity from=current;
                    current=ClassCombat.around(p,from.getBoundingBox().getCenter(),6).stream().filter(e->!seen.contains(e.getUuid())).min(Comparator.comparingDouble(e->e.squaredDistanceTo(from))).orElse(null);
                }
                if(chain.isEmpty()){refundHalf(p,a,"message.aetheria.elemental.no_target");break;}
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,chain.size()*3+10,1,false,false));
                for(int i=0;i<chain.size();i++){
                    LivingEntity t=chain.get(i);
                    later(p,i*3,q->{
                        if(!t.isAlive()||t.getWorld()!=q.getWorld())return;var qw=q.getServerWorld();
                        // Atrás da vítima quando há espaço para ficar ali; senão o corte é feito de onde o cavaleiro está.
                        Vec3d behind=t.getPos().subtract(flat(t.getRotationVector()).multiply(t.getWidth()/2+.9)),was=q.getPos();
                        if(qw.isSpaceEmpty(q,q.getBoundingBox().offset(behind.subtract(was)))&&ClassCombat.teleport(q,behind))AbilityFx.streak(qw,was.add(0,1,0),behind.add(0,1,0),.4,c,false,6);
                        ClassCombat.hit(q,t,a,.7F);
                        AbilityFx.rift(qw,t.getPos().add(0,.2,0),t.getPos().add(0,t.getHeight()+.4,0),.8,c,10);sound(qw,t.getPos(),.8F,1.1F,"void_rift","shadow_step");
                    });
                }
                LivingEntity last=chain.getLast();
                later(p,chain.size()*3+6,q->{
                    var qw=q.getServerWorld();Vec3d at=last.getBoundingBox().getCenter();
                    for(var e:ClassCombat.around(q,at,3))ClassCombat.hit(q,e,a,.8F);
                    AbilityFx.reaction(qw,at,3,c,FX_VOID);AbilityFx.ring(qw,at.add(0,-.6,0),3.2,c,12);AbilityFx.shake(qw,at,12,8,.7F);sound(qw,at,1.1F,1,"void_echo","stun_crash");
                });
                ClassAbilities.arrive(p,a,chain.size()*3+1);
            }
            // ============================================================ CRIOMANTE
            case "frostspikes"->{if(line(p,a,dir,ClassCombat.zoneRadius(p,a,r),1,false,(q,e)->{ClassCombat.hit(q,e,a,1);lift(e,.3);}))sound(w,p.getPos().add(flat(dir).multiply(2)),1,1,"ice_spike","frost_shatter");}
            case "blizzard"->{
                Vec3d at=AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,5.5);int life=120;var stacks=new HashMap<UUID,Integer>();
                var f=field(p,a,at,false,life,20,radius,(q,fl,age)->{
                    var qw=q.getServerWorld();
                    for(var e:ClassCombat.around(q,fl.center.add(0,.6,0),fl.radius)){
                        ClassCombat.hit(q,e,a,1);struck(qw,e,.5F,1.3F,"frost_shatter");
                        // A terceira rajada que pega a mesma vítima a congela onde está.
                        if(stacks.merge(e.getUuid(),1,Integer::sum)==3){ClassCombat.status(q,a,e,StatusEffects.SLOWNESS,40,6);AbilityFx.reaction(qw,e.getBoundingBox().getCenter(),1.4,c,FX_ICE);sound(qw,e.getPos(),.8F,1,"ice_tomb","frost_shatter");}
                    }
                    qw.spawnParticles(ParticleTypes.SNOWFLAKE,fl.center.x,fl.center.y+2.5,fl.center.z,36,fl.radius*.5,1.2,fl.radius*.5,.03);
                    sound(qw,fl.center,.7F,.9F,"wind_gust");
                },null);
                HazardZones.add(w,at,radius,f.duration,id,false);
                AbilityFx.vortex(w,at.add(0,5,0),radius,c,2,f.duration);AbilityFx.sigil(w,null,at,radius,c,0,f.duration);sound(w,at,1,1,"ice_spike","frost_shatter");
            }
            case "crystalarmor"->{
                int t=ClassCombat.buffTicks(p,a,200);CRYSTAL.put(id,now+t);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,t,0));ClassCombat.absorb(p,6+(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF)?4:0),t);// F2: as long as the armour, which is heard ending.
                AbilityFx.aura(w,p,p.getPos(),1.1,c,7,t);AbilityFx.dome(w,p,p.getPos(),1.25,c,2,40);sound(w,p.getPos(),1,1.1F,"ice_tomb","stone_skin");
            }
            case "frozentomb"->{
                LivingEntity target=AimService.single(p,cast,o,dir,r,.93);
                if(target==null||!ClassCombat.enemy(p,target)){refundHalf(p,a,"message.aetheria.elemental.no_target");break;}
                var victims=new ArrayList<LivingEntity>(List.of(target));
                if(ClassCombat.augmented(p,a,AbilityMath.Augment.TARGETED)){var extra=ClassCombat.around(p,target.getPos().add(0,.5,0),6).stream().filter(e->e!=target).findFirst().orElse(null);if(extra!=null)victims.add(extra);}
                for(int i=0;i<victims.size();i++){
                    LivingEntity t=victims.get(i);float scale=i==0?1:AbilityMath.TARGET_EXTRA_POWER;int group=encase(p,a,t,.5F*scale,60);
                    // Depois de três segundos a tumba explode, e tudo perto dela é pego pelo gelo.
                    later(p,60,q->{
                        var qw=q.getServerWorld();Vec3d at=t.getBoundingBox().getCenter();if(group!=0)ElementalTerrainService.collapse(qw,group);
                        for(var e:ClassCombat.around(q,at,3))ClassCombat.hit(q,e,a,scale);
                        if(t.isAlive()&&at.squaredDistanceTo(q.getPos())<48*48)ClassCombat.hit(q,t,a,scale*.5F);
                        AbilityFx.reaction(qw,at,3,c,FX_ICE);AbilityFx.ring(qw,at.add(0,-.6,0),3.2,c,12);AbilityFx.shake(qw,at,10,6,.5F);sound(qw,at,1.1F,.9F,"frost_shatter");
                    });
                }
            }
            case "absolutezero"->{
                Vec3d centre=p.getPos();double radius=ClassCombat.zoneRadius(p,a,com.aetheria.util.AbilityMath.cappedArea("absolutezero",r,a.range()));
                int heard=0;for(var e:ClassCombat.around(p,centre.add(0,.8,0),radius)){ClassCombat.hit(p,e,a,ClassCombat.has(e,State.CHILL,now)?1F:.6F);if(heard++<6)struck(w,e,.7F,1.1F,"frost_shatter");}
                AbilityFx.ring(w,centre.add(0,.05,0),radius,c,22);AbilityFx.reaction(w,centre.add(0,1,0),radius,c,FX_ICE);AbilityFx.burst(w,p.getEyePos(),radius*.4,c);
                w.spawnParticles(ParticleTypes.SNOWFLAKE,centre.x,centre.y+1,centre.z,80,radius*.5,.8,radius*.5,.12);
                // Felt over the area and six blocks past it, not twenty; never by the caster's allies (F2).
                AbilityFx.shakeFoes(w,p,centre,radius+6,12,.9F);sound(w,centre,1.2F,.85F,"ice_tomb","stun_crash");
            }
            default->{return false;}
        }
        return true;
    }

    // ---------------------------------------------------------------- reações
    /** O que cada uma das reações mais novas faz além do dano; chamado por ClassCombat quando um acerto dispara uma. */
    static void reaction(ServerPlayerEntity p,LivingEntity e,CharacterCatalog.Ability a,ComboRules.Reaction r,float damage,long now){
        var w=p.getServerWorld();Vec3d at=e.getBoundingBox().getCenter();
        AbilityFx.reaction(w,at,r.splash()?2.4:1.5,r.color(),r.kind().ordinal());
        switch(r.kind()){
            case VAPORIZE->{
                e.extinguish();
                for(var o:ClassCombat.around(p,at,2.6))o.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,ClassCombat.boss(o)?20:50,0,false,true));
                w.spawnParticles(ParticleTypes.CLOUD,at.x,at.y,at.z,16,.6,.5,.6,.03);sound(w,at,1,1,"react_steam","mist_veil");
            }
            case CONDUCT->{
                int jumps=0;
                for(var o:ClassCombat.around(p,at,6)){
                    if(jumps>=ComboRules.CONDUCT_JUMPS)break;
                    if(o==e||!(ClassCombat.has(o,State.SOAKED,now)||o.isTouchingWaterOrRain()))continue;
                    if(!ClassCombat.deal(p,o,a,Math.min(38,damage*.5F)))continue;
                    ClassCombat.state(o,State.SHOCK,now);AbilityFx.beam(w,at,o.getBoundingBox().getCenter(),.14,0xB9D4FF,true,7);jumps++;
                }
                sound(w,at,1,1.1F,"spark_zap");
            }
            case DEEP_FREEZE->{ClassCombat.status(p,a,e,StatusEffects.SLOWNESS,60,5);ClassCombat.state(e,State.CHILL,now);sound(w,at,1,1,"ice_tomb","frost_shatter");}
            case MAGMA->{
                e.setOnFireFor(4);for(var o:ClassCombat.around(p,at,2.5))if(o!=e){o.setOnFireFor(3);ClassCombat.state(o,State.BURN,now);}
                w.spawnParticles(ParticleTypes.LAVA,at.x,at.y,at.z,10,.5,.4,.5,0);sound(w,at,1,1,"magma_erupt","fire_burst");
            }
            case MUD->{
                ClassCombat.status(p,a,e,StatusEffects.SLOWNESS,80,3);
                // Preso no lugar: nada de pular para fora por quatro segundos (chefes se livram disso).
                if(!ClassCombat.boss(e))tempMod(e,EntityAttributes.GENERIC_JUMP_STRENGTH,"mud",-1,EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,now+80);
                w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,Blocks.MUD.getDefaultState()),at.x,e.getY()+.2,at.z,18,.5,.1,.5,.08);sound(w,at,1,1,"react_mud","water_splash");
            }
            case SWIRL->{
                State s=r.spread();
                for(var o:ClassCombat.around(p,at,ComboRules.SWIRL_RADIUS)){
                    if(o==e)continue;
                    ClassCombat.state(o,s,now);if(s==State.BURN)o.setOnFireFor(2);
                    ClassCombat.deal(p,o,a,Math.min(38,damage*.35F));
                }
                AbilityFx.vortex(w,e.getPos(),ComboRules.SWIRL_RADIUS,s.color,0,14);sound(w,at,1,1,"react_swirl","wind_gust");
            }
            case COLLAPSE->{
                ClassCombat.state(e,State.EXPOSE,now);AbilityFx.shake(w,at,10,6,.5F);
                w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,Blocks.STONE.getDefaultState()),at.x,at.y,at.z,22,.4,.5,.4,.12);sound(w,at,1,1,"react_collapse","earth_quake");
            }
            default->{}
        }
    }
    /** Se um tiro continua voando através deste alvo: uma lança de brasa através do que já queima, um estilhaço de gelo através do que já está congelado. */
    static boolean pierces(String effect,LivingEntity target,long now){
        return switch(effect){case "emberlance"->target.isOnFire()||ClassCombat.has(target,State.BURN,now);case "iceshard"->ClassCombat.has(target,State.CHILL,now);default->true;};
    }

    // ---------------------------------------------------------------- ganchos vindos de ClassCombat
    /** Armaduras de basalto, cinza e cristal respondem a quem golpeia quem as veste. */
    static void damaged(LivingEntity victim,DamageSource source,float taken){
        if(!(victim instanceof ServerPlayerEntity p)||!(source.getAttacker() instanceof LivingEntity attacker)||attacker==p)return;
        UUID id=p.getUuid();long now=p.getServerWorld().getTime();
        if(active(REFLECT,id,now)||ClassCombat.RECURSION.contains(attacker.getUuid())||!ClassCombat.enemy(p,attacker))return;
        boolean melee=source.getSource()==attacker&&p.squaredDistanceTo(attacker)<25;var w=p.getServerWorld();CharacterCatalog.Ability a;
        // F2: what a skin gives back is heard on the one it strikes, not on its wearer.
        if(melee&&active(BASALT,id,now)&&(a=owned(p,"basaltskin"))!=null){
            REFLECT.put(id,now+10);ClassCombat.hit(p,attacker,a,1);AbilityFx.reaction(w,attacker.getBoundingBox().getCenter(),1.2,col(a),FX_ROCK);struck(w,attacker,.8F,1.1F,"rock_impact","stun_crash");
        }else if(active(ASH,id,now)&&p.squaredDistanceTo(attacker)<36&&(a=owned(p,"ashmantle"))!=null){
            // F2: the mantle burns back only what its blow reaches: an attacker it cannot see takes neither the blow nor the fire.
            REFLECT.put(id,now+10);com.aetheria.util.QaCounters.bump("ash_try");/* Balance 14/12: the mantle burns back at half the skill's force, and once a second for each attacker (it was full force, up to 20 times in 10 s). */if(ASH_STRUCK.getOrDefault(attacker.getUuid(),0L)>now)return;if(ASH_STRUCK.size()>256)ASH_STRUCK.values().removeIf(v->v<=now);ASH_STRUCK.put(attacker.getUuid(),now+20);com.aetheria.util.QaCounters.bump("ash_burnback");if(ClassCombat.hit(p,attacker,a,ASH_SHARE)>0){attacker.setOnFireFor(3);AbilityFx.burst(w,attacker.getBoundingBox().getCenter(),1,col(a));struck(w,attacker,.7F,1.2F,"fire_burst");}
        }else if(melee&&active(CRYSTAL,id,now)&&(a=owned(p,"crystalarmor"))!=null){
            REFLECT.put(id,now+10);ClassCombat.hit(p,attacker,a,1);ClassCombat.status(p,a,attacker,StatusEffects.SLOWNESS,40,2);AbilityFx.reaction(w,attacker.getBoundingBox().getCenter(),1.2,col(a),FX_ICE);struck(w,attacker,.8F,1.2F,"frost_shatter");
        }
    }
    /** Um salto, uma investida ou um pilar sob os pés não termina em dano de queda. */
    static boolean softLanding(ServerPlayerEntity p){long now=p.getServerWorld().getTime();Long since=SOFT_SINCE.get(p.getUuid());return active(SOFT_LANDING,p.getUuid(),now)||since!=null&&now<since+SOFT_CAP;}

    static void tick(MinecraftServer server){
        // F2: a long fall after a leap stays soft until the ground is reached (at most 10 s), and two ticks past it.
        for(var it=SOFT_SINCE.entrySet().iterator();it.hasNext();){var en=it.next();var sp=ClassCombat.player(server,en.getKey());
            if(sp==null){it.remove();continue;}long now=sp.getServerWorld().getTime();
            if(now>=en.getValue()+SOFT_CAP||now>en.getValue()+5&&(sp.isOnGround()||sp.isTouchingWater())){it.remove();SOFT_LANDING.merge(en.getKey(),now+2,Math::max);}}
        if(!TASKS.isEmpty()){
            var due=new ArrayList<Task>();
            for(var it=TASKS.iterator();it.hasNext();){var t=it.next();var p=ClassCombat.player(server,t.player());if(p==null||p.getWorld().getRegistryKey()!=t.world()){it.remove();continue;}if(p.getServerWorld().getTime()>=t.due()){due.add(t);it.remove();}}
            for(var t:due){var p=ClassCombat.player(server,t.player());if(p!=null&&p.getWorld().getRegistryKey()==t.world())t.run().accept(p);}
        }
        // Por índice: um pulso pode abrir outro campo, que então espera o próximo tick.
        for(int i=0,n=FIELDS.size();i<n;i++){
            var f=FIELDS.get(i);var p=ClassCombat.player(server,f.player);
            if(p==null||p.getWorld().getRegistryKey()!=f.world||!CharacterService.get(p).vocation().equals(f.skill.owner())){f.dead=true;continue;}
            long age=p.getServerWorld().getTime()-f.start;if(f.follow)f.center=p.getPos();
            if(age>0&&age<=f.duration&&age%f.interval==0){Impact.pulsing=true;try{f.pulse.run(p,f,age);}finally{Impact.pulsing=false;}}
            if(age>=f.duration){if(f.finish!=null)f.finish.accept(p,f);f.dead=true;}
        }
        FIELDS.removeIf(f->f.dead);
        if(!FALLS.isEmpty())for(var it=FALLS.iterator();it.hasNext();){
            var fall=it.next();var p=ClassCombat.player(server,fall.owner());var e=fall.target();
            if(p==null||p.getWorld().getRegistryKey()!=fall.world()||!e.isAlive()||e.getWorld()!=p.getWorld()){it.remove();continue;}
            long now=p.getServerWorld().getTime();
            // F2: the water comes down on it wherever it is: on landing, on falling into water, a second into the climb for a
            // flyer that will never land, and at the latest when the 5 s run out.
            boolean flyer=e.hasNoGravity()||e instanceof net.minecraft.entity.mob.FlyingEntity||e instanceof net.minecraft.entity.passive.BatEntity;
            boolean down=now>=fall.until()||now>=fall.from()&&(e.isOnGround()||e.isTouchingWater()||flyer&&now>=fall.from()+10);
            if(!down)continue;
            com.aetheria.util.QaCounters.bump(e.isOnGround()?"geyser_ground":e.isTouchingWater()?"geyser_water":now>=fall.until()?"geyser_late":"geyser_flyer");
            it.remove();ClassCombat.hit(p,e,fall.skill(),.5F);
            var w=p.getServerWorld();AbilityFx.ring(w,e.getPos().add(0,.05,0),1.6,col(fall.skill()),10);w.spawnParticles(ParticleTypes.SPLASH,e.getX(),e.getY()+.2,e.getZ(),14,.5,.1,.5,.1);sound(w,e.getPos(),.8F,.9F,"water_splash");
        }
        if(!MODS.isEmpty())for(var it=MODS.iterator();it.hasNext();){
            var m=it.next();var e=m.entity();
            if(e.isAlive()&&!e.isRemoved()&&e.getWorld().getTime()<m.until())continue;
            var inst=e.getAttributeInstance(m.attribute());if(inst!=null)inst.removeModifier(m.id());it.remove();
        }
        for(var p:server.getPlayerManager().getPlayerList()){
            UUID id=p.getUuid();long now=p.getServerWorld().getTime();
            // F2: the end of a glide or of the crystal armour is heard, and seen: the player knows the four seconds (the ten) are over.
            if(GLIDE.containsKey(id)){
                var w=p.getServerWorld();boolean landed=ALOFT.contains(id)&&(p.isOnGround()||p.isTouchingWater());
                if(!p.isOnGround())ALOFT.add(id);
                if(landed||!active(GLIDE,id,now)){
                    GLIDE.remove(id);ALOFT.remove(id);
                    w.spawnParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.1,p.getZ(),landed?10:5,.4,.05,.4,.02);
                    sound(w,p.getPos(),landed?.7F:.5F,landed?1:.7F,landed?"dodge_whoosh":"wind_gust");
                }
            }
            if(CRYSTAL.containsKey(id)&&!active(CRYSTAL,id,now)){
                CRYSTAL.remove(id);var w=p.getServerWorld();
                w.spawnParticles(ParticleTypes.SNOWFLAKE,p.getX(),p.getY()+1,p.getZ(),16,.4,.6,.4,.04);sound(w,p.getPos(),.5F,1.4F,"frost_shatter");
            }
            // The Aeromancer's glide, steered by the look: the flight turns toward where you look (all the way round, too), at
            // about the speed the old forward push settled on; crouching brakes it to a hover (F2).
            if(active(GLIDE,id,now)&&!p.isOnGround()&&now%2==0){
                Vec3d f=flat(p.getRotationVector()),v=p.getVelocity();
                if(p.isSneaking()){p.setVelocity(v.x*.45,v.y,v.z*.45);com.aetheria.util.QaCounters.bump("glide_brake");}
                else{double speed=Math.max(GLIDE_SPEED,Math.min(.62,Math.hypot(v.x,v.z)));
                    p.setVelocity(v.x+(f.x*speed-v.x)*GLIDE_TURN,v.y,v.z+(f.z*speed-v.z)*GLIDE_TURN);}
                p.velocityModified=true;p.fallDistance=0;
            }
            // O olho da tempestade desvia tiros leves na sua borda.
            if(active(STORM,id,now)){
                var w=p.getServerWorld();
                for(var s:w.getEntitiesByClass(ProjectileEntity.class,p.getBoundingBox().expand(4.5),s->s.isAlive()&&hostileShot(p,s)&&!s.getCommandTags().contains(BLOWN))){
                    s.addCommandTag(BLOWN);Vec3d v=s.getVelocity();s.setVelocity(v.rotateY(p.getRandom().nextBoolean()?1.2F:-1.2F).multiply(.6));s.velocityModified=true;
                    w.spawnParticles(ParticleTypes.CLOUD,s.getX(),s.getY(),s.getZ(),4,.1,.1,.1,.02);
                }
            }
        }
    }
    static void cancel(UUID id){
        TASKS.removeIf(t->t.player().equals(id));FIELDS.removeIf(f->f.player.equals(id));FALLS.removeIf(f->f.owner().equals(id));
        for(var t:TIMERS)t.remove(id);ALOFT.remove(id);HELD.remove(id);WALLS.remove(id);BARRAGE.remove(id);
    }
    /** Ao deixar a classe ou resetá-la: tudo que foi conjurado cai junto com as linhas do tempo. */
    static void cancel(ServerPlayerEntity p){
        dropHeld(p);cancel(p.getUuid());
        for(var it=MODS.iterator();it.hasNext();){var m=it.next();if(m.entity()!=p)continue;var inst=p.getAttributeInstance(m.attribute());if(inst!=null)inst.removeModifier(m.id());it.remove();}
        ElementalTerrainService.collapseOwner(p.getServer(),p.getUuid());
    }
    static void clear(){
        for(var m:MODS){var inst=m.entity().getAttributeInstance(m.attribute());if(inst!=null)inst.removeModifier(m.id());}
        MODS.clear();TASKS.clear();FIELDS.clear();FALLS.clear();for(var t:TIMERS)t.clear();ALOFT.clear();HELD.clear();WALLS.clear();BARRAGE.clear();
    }
    static void init(){EarthBoulderEntity.impact=new RockImpact();}
    private ElementalAbilities(){}
}
