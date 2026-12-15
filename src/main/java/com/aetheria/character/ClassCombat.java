package com.aetheria.character;

import com.aetheria.resources.*;
import com.aetheria.skills.*;
import com.aetheria.stats.*;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.CastMotion;
import com.aetheria.util.ComboRules;
import net.fabricmc.fabric.api.entity.event.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.text.Text;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import java.util.*;

/** Linhas do tempo limitadas no servidor. Cada lançamento tem preparação, execução com colisão e recuperação. */
public final class ClassCombat {
    /**
     * A cast waiting for its windup. {@code direction} is the view at the key press and is only what an echo repeats:
     * the cast itself is aimed where the player looks when it is let go (see {@link AimService}). {@code lock} is the foe
     * under the client's lock-on (-1 for none) and {@code assist} whether the light aim assist is wanted.
     */
    record Cast(UUID player,CharacterCatalog.Ability skill,Vec3d origin,Vec3d direction,long start,int delay,RegistryKey<World> world,boolean echo,int lock,boolean assist){}
    record Shot(UUID player,CharacterCatalog.Ability skill,Vec3d pos,Vec3d velocity,int age,Set<UUID> hit,RegistryKey<World> world,int fx,float scale,int life){}
    record Zone(UUID player,CharacterCatalog.Ability skill,Vec3d center,long start,int pulses,RegistryKey<World> world,double radius,int maxPulses,int fx){}
    private record Mark(UUID owner,long expires){}
    private record Bleed(UUID owner,long until,long next){}
    private static final Set<String> EXECUTED=new HashSet<>();
    public record DebugExecution(UUID player,String ability,String effect,long tick) { }
    private record DebugStart(String ability,long tick) { }
    private static final List<DebugExecution> DEBUG_EXECUTIONS=new ArrayList<>();
    private static final Map<UUID,DebugStart> DEBUG_STARTS=new HashMap<>();
    public static boolean debugTimelineMatches(ServerPlayerEntity p,String ability){
        var start=DEBUG_STARTS.get(p.getUuid());var skill=CharacterCatalog.ability(ability);
        if(start==null||skill==null||!start.ability().equals(ability))return false;
        var actual=DEBUG_EXECUTIONS.stream().filter(v->v.player().equals(p.getUuid())&&v.ability().equals(ability)&&v.tick()>=start.tick()).map(v->(int)(v.tick()-start.tick())).toList();
        var expected=new ArrayList<Integer>();expected.add(AbilityMath.windupTicks(skill.effect()));
        for(int tick:AbilityMath.followUpTicks(skill.effect()))expected.add(AbilityMath.windupTicks(skill.effect())+tick);
        return expected.equals(actual);
    }
    public static Set<String> debugExecuted(){return Set.copyOf(EXECUTED);}
    private static final Map<String,Integer> DEBUG_REACTIONS=new LinkedHashMap<>();
    public static Map<String,Integer> debugReactions(){return Map.copyOf(DEBUG_REACTIONS);}
    static void clearStatesForTest(LivingEntity e){if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()||Boolean.getBoolean("aetheria.elementalQa")){STATES.remove(e.getUuid());syncStates(e,e.getWorld().getTime());}}
    /** F2: a combo holds the recovery until its last blow has landed, so no other ability can start in the middle of it. */
    static int recoveryFor(String effect){return AbilityMath.recoveryTicks(effect);}
    public static void clearRecoveryForTest(ServerPlayerEntity p){if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())RECOVERY.remove(p.getUuid());}
    static final List<Cast> CASTS=new ArrayList<>();
    static final List<Shot> SHOTS=new ArrayList<>();
    /** Half the drawn width of the wind crescent (about 2.4 m across). */
    static final double WINDBLADE_HALF=1.15;
    static final List<Zone> ZONES=new ArrayList<>();
    /** Balance 14/12: until when each monk's Opening Palm beat lasts. */
    static final Map<UUID,Long> CADENCE=new HashMap<>();
    private static final Map<UUID,Long> COMBAT=new HashMap<>(),RECOVERY=new HashMap<>(),COUNTER=new HashMap<>(),FURY=new HashMap<>(),SUSTAIN=new HashMap<>(),AMBUSH=new HashMap<>(),BASTION=new HashMap<>(),PREY=new HashMap<>();
    private static final Map<UUID,Mark> MARKS=new HashMap<>();
    private static final Map<UUID,EnumMap<ComboRules.State,Long>> STATES=new HashMap<>();
    private static final Map<UUID,Bleed> BLEEDS=new HashMap<>();
    /** The Artificer's runes: charges left, until when they last (the enchantment's own time), and the tick of the last blow that spent one. */
    private record Runes(int charges,long until,long spentAt){}
    private static final Map<UUID,Runes> RUNES=new HashMap<>();
    /** F2: hurt since the meditation began, not still shaking from a blow taken before it (that blow's hurt time is shorter than the meditation's age allows). */
    static boolean freshlyHurt(ServerPlayerEntity p,long age){return p.hurtTime>0&&p.hurtTime>=p.maxHurtTime-age;}
    private static final Map<UUID,Float> COUNTER_POWER=new HashMap<>();
    /** Guards already told that a shot is not answered, so the notice comes once per guard. */
    private static final Set<UUID> COUNTER_TOLD=new HashSet<>();
    static final Set<UUID> RECURSION=new HashSet<>();
    public static boolean inCombat(ServerPlayerEntity p){return p.getServerWorld().getTime()-COMBAT.getOrDefault(p.getUuid(),-10000L)<200;}
    public static SkillService.CastResult cast(ServerPlayerEntity p,CharacterCatalog.Ability a,long now){return cast(p,a,now,-1,true);}
    public static SkillService.CastResult cast(ServerPlayerEntity p,CharacterCatalog.Ability a,long now,int lock,boolean assist){
        var profile=CharacterService.get(p);var d=SkillDataAttachment.get(p);
        if(!profile.chosen()||!profile.vocation().equals(a.owner())||!d.isLearned(a.id())||!p.isAlive()||p.isSpectator())return SkillService.CastResult.NOT_LEARNED;
        if(d.remainingCooldown(a.id(),now)>0||now<RECOVERY.getOrDefault(p.getUuid(),0L))return SkillService.CastResult.ON_COOLDOWN;
        var sum=CharacterService.summary(p);boolean flow=a.branch()>=0&&sum.count("flow",a.branch())>0;boolean catalyst=ClassAbilities.catalystReady(p,a,now);
        double cost=AbilityMath.cost(a.cost(),flow)*sum.costFactor(a.branch())*(catalyst?.5:1);var type=a.mana()?CostType.MANA:CostType.VIGOR;
        if(!ResourceService.spend(p,type,cost,now))return SkillService.CastResult.NOT_ENOUGH_RESOURCE;
        if(catalyst)ClassAbilities.consumeCatalyst(p,a,now);
        int cooldown=Math.max(20,(int)(AbilityMath.cooldown(a.cooldown(),flow)*sum.cooldownFactor(a.branch())*(catalyst?.6:1)));d=d.withCooldown(a.id(),now+cooldown);
        // Ápice: lançar uma habilidade do ramo apressa a sua irmã.
        if(sum.capstone(a.branch()))for(var other:CharacterService.vocation(p).skills())if(other.branch()==a.branch()&&!other.id().equals(a.id())&&d.cooldownEnd(other.id())>now)d=d.withCooldown(other.id(),Math.max(now,d.cooldownEnd(other.id())-40));
        SkillDataAttachment.set(p,d);RECOVERY.put(p.getUuid(),now+recoveryFor(a.effect()));COMBAT.put(p.getUuid(),now);
        int delay=AbilityMath.windupTicks(a.effect());ClassAbilities.remember(p,a,now);ElementalAbilities.begin(p,a,delay);
        CASTS.add(new Cast(p.getUuid(),a,p.getEyePos().add(0,-.18,0),p.getRotationVector().normalize(),now,delay,p.getWorld().getRegistryKey(),false,lock,assist));
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())DEBUG_STARTS.put(p.getUuid(),new DebugStart(a.id(),now));
        // O aviso do próprio lançamento: um círculo de runas sob quem conjura durante toda a preparação, maior para magias mais pesadas.
        var w=p.getServerWorld();var style=CastMotion.style(a.effect());
        // F2: a weapon blow (Bonebreaker's smash is a heavy one) draws no rune circle: only spells and cries do.
        if(style!=CastMotion.Style.SLASH&&style!=CastMotion.Style.MARTIAL&&style!=CastMotion.Style.BOW&&!WEAPON_BLOWS.contains(a.effect())){AbilityFx.sigil(w,p,p.getPos(),delay>=10?1.6:delay>=6?1.2:.9,color(a),motif(a),delay+8);com.aetheria.util.QaCounters.bump("cast_sigil");}
        // F2: during the wind-up only; the guard's own dome rises when it takes hold and lasts as long as it does (the elemental skins draw their own).
        if(a.effect().equals("guard")||a.effect().equals("counter"))AbilityFx.dome(w,p,p.getPos(),1.25,color(a),0,delay+2);
        if(catalyst)AbilityFx.burst(w,p.getPos().add(0,1,0),.8,0x7BD389);
        p.swingHand(Hand.MAIN_HAND,true);var packet=new com.aetheria.network.SkillCastVisualPayload(p.getUuid(),a.id(),now,AbilityMath.visualTicks(a.effect()),cooldown);ServerPlayNetworking.send(p,packet);for(var observer:PlayerLookup.tracking(p))ServerPlayNetworking.send(observer,packet);
        // A gesture with no real wind-up whose own sound plays at the caster when it happens (a dash, a fury, a skin of
        // basalt) is heard once, in that sound: the family's wind-up sound a fifth of a second before made two (F2).
        // F2: a heal with its own chime at the caster (the Restoring Tide) does not wind up on the common restoring chime too: that was the heal heard twice.
        boolean ownHeal=AbilityMath.ownSoundAtCaster(a.effect())&&com.aetheria.registry.ModSounds.cast(a.effect()).equals("cast_restore");
        if(!(AbilityMath.soundsAtCaster(a.effect())&&delay<=4)&&!ownHeal)com.aetheria.registry.ModSounds.play(w,p.getPos(),com.aetheria.registry.ModSounds.cast(a.effect()),SoundCategory.PLAYERS,.8F,1);
        CombatFeed.cast(p,a);
        return SkillService.CastResult.OK;
    }
    /** A cast's motion and wind-up sound without its cost or cooldown (a Recast's replica): a negative cooldown tells clients to leave the bar alone (F2). */
    static void replay(ServerPlayerEntity p,CharacterCatalog.Ability a,long now){
        var w=p.getServerWorld();p.swingHand(Hand.MAIN_HAND,true);
        var packet=new com.aetheria.network.SkillCastVisualPayload(p.getUuid(),a.id(),now,AbilityMath.visualTicks(a.effect()),-1);
        ServerPlayNetworking.send(p,packet);for(var observer:PlayerLookup.tracking(p))ServerPlayNetworking.send(observer,packet);
        com.aetheria.registry.ModSounds.play(w,p.getPos(),com.aetheria.registry.ModSounds.cast(a.effect()),SoundCategory.PLAYERS,.7F,1.1F);
    }
    // ---------- auxiliares compartilhados (ClassAbilities também os usa) ----------
    static ServerPlayerEntity player(net.minecraft.server.MinecraftServer s,UUID id){var p=s.getPlayerManager().getPlayer(id);return p!=null&&p.isAlive()&&!p.isSpectator()?p:null;}
    /** Compartilhado com o arsenal: monstros, animais e (com PvP) jogadores; nunca pets, companheiros ou moradores. */
    static boolean enemy(ServerPlayerEntity p,LivingEntity e){return com.aetheria.util.AbilityTargets.valid(p,e);}
    /** A foe, not only a valid target: what taunts, shouts, chain jumps and traps answer to (peaceful animals are left be). */
    static boolean foe(ServerPlayerEntity p,LivingEntity e){return com.aetheria.util.AbilityTargets.hostile(p,e);}
    static List<LivingEntity> targets(ServerPlayerEntity p,Vec3d center,double range){return p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(center,center).expand(range),e->enemy(p,e)&&e.getBoundingBox().getCenter().squaredDistanceTo(center)<range*range&&p.canSee(e));}
    /** Acertos em área medidos de um ponto que não precisa estar à vista de quem conjura (campos, bombas), só à vista do ponto. */
    static List<LivingEntity> around(ServerPlayerEntity p,Vec3d center,double range){var w=p.getServerWorld();return w.getEntitiesByClass(LivingEntity.class,new Box(center,center).expand(range),e->enemy(p,e)&&e.getBoundingBox().getCenter().squaredDistanceTo(center)<range*range&&w.raycast(new RaycastContext(center.add(0,.4,0),e.getEyePos(),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()==net.minecraft.util.hit.HitResult.Type.MISS);}
    /** F2: allies within {@code r} of {@code c} that {@code from} has a clear line to (the caster always counts), the rule every other heal follows. */
    static List<ServerPlayerEntity> alliesInView(ServerPlayerEntity p,Vec3d from,Vec3d c,double r){
        return allies(p,c,r).stream().filter(v->v==p||clearLine(p,from,v)).toList();}
    static boolean clearLine(ServerPlayerEntity p,Vec3d from,LivingEntity v){return p.getServerWorld().raycast(new RaycastContext(from,v.getEyePos(),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()==net.minecraft.util.hit.HitResult.Type.MISS;}
    private static final Map<String,Set<UUID>> WAVE_STRUCK=new HashMap<>();
    static boolean DEBUG_WAVE=false;
    static final Set<String> WEAPON_BLOWS=Set.of("strike","sweep","palm","execute","smash");
    static boolean ally(ServerPlayerEntity p,ServerPlayerEntity other){return other==p||com.aetheria.social.Clans.allied(p,other);}
    /** F2: the creatures a heal reaches beside players: pets, tamed mounts, dragons and class companions of the caster or of a clan ally. */
    static List<LivingEntity> allyCreatures(ServerPlayerEntity p,Vec3d c,double r){
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(c,c).expand(r),e->!(e instanceof ServerPlayerEntity)&&e.isAlive()&&e.getPos().squaredDistanceTo(c)<=r*r&&alliedOwner(p,ownerOf(e)));
    }
    private static UUID ownerOf(LivingEntity e){
        if(e instanceof net.minecraft.entity.passive.TameableEntity pet)return pet.getOwnerUuid();
        if(e instanceof net.minecraft.entity.passive.AbstractHorseEntity horse&&horse.isTame())return horse.getOwnerUuid();
        if(e instanceof com.aetheria.dragon.ElementalDragonEntity dragon)return dragon.owner();
        return null;
    }
    private static boolean alliedOwner(ServerPlayerEntity p,UUID owner){
        if(owner==null)return false;if(owner.equals(p.getUuid()))return true;
        var other=p.getServer().getPlayerManager().getPlayer(owner);return other!=null&&com.aetheria.social.Clans.allied(p,other);
    }
    static List<ServerPlayerEntity> allies(ServerPlayerEntity p,Vec3d c,double r){return p.getServerWorld().getPlayers(v->ally(p,v)&&v.isAlive()&&v.getPos().squaredDistanceTo(c)<=r*r);}
    static double range(ServerPlayerEntity p,CharacterCatalog.Ability a){return Lineages.range(CharacterService.get(p).lineage(),a.effect(),AbilityMath.range(a.range(),a.branch()>=0&&CharacterService.summary(p).count("technique",a.branch())>0));}
    static boolean augmented(ServerPlayerEntity p,CharacterCatalog.Ability a,AbilityMath.Augment kind){return AbilityMath.augment(a.effect())==kind&&CharacterService.summary(p).augmented(a.id());}
    static double zoneRadius(ServerPlayerEntity p,CharacterCatalog.Ability a,double base){return augmented(p,a,AbilityMath.Augment.ZONE)?base*AbilityMath.ZONE_RADIUS:base;}
    static int buffTicks(ServerPlayerEntity p,CharacterCatalog.Ability a,int ticks){return augmented(p,a,AbilityMath.Augment.BUFF)?Math.round(ticks*AbilityMath.BUFF_DURATION):ticks;}
    static float power(ServerPlayerEntity p,CharacterCatalog.Ability a){return AbilityMath.power(a.power(),affinity(p))*(float)CharacterService.summary(p).powerFactor(a.branch());}
    /** The attribute the class draws its power from. */
    static int affinity(ServerPlayerEntity p){var s=StatsAttachment.get(p);var c=CharacterService.vocation(p);return c==null?5:switch(c.affinity()){case "strength"->s.strength();case "dexterity"->s.dexterity();case "vitality"->s.vitality();default->s.arcane();};}
    /**
     * F2: a share of a whole blow (a combo's follow-up, an echo, a replay). The attribute bonus is added to the base power,
     * so scaling only the base (what {@link #derived} does) left the follow-ups with the whole bonus: the 2nd and 3rd cuts of
     * a 65% combo came out stronger than the 1st. This scales the whole, bonus included.
     */
    static CharacterCatalog.Ability share(ServerPlayerEntity p,CharacterCatalog.Ability a,String effect,double range,float factor){
        int stat=affinity(p);float bonus=AbilityMath.power(a.power(),stat)-a.power();float base=Math.max(0,AbilityMath.power(a.power(),stat)*factor-bonus);
        return new CharacterCatalog.Ability(a.id(),a.owner(),a.name(),effect,base,a.weight(),a.cost(),a.cooldown(),range,a.branch(),a.icon(),a.description(),a.mana());
    }
    static void mark(ServerPlayerEntity p,LivingEntity e){MARKS.put(e.getUuid(),new Mark(p.getUuid(),p.getServerWorld().getTime()+120));}
    private static boolean marked(ServerPlayerEntity p,LivingEntity e){var m=MARKS.get(e.getUuid());return m!=null&&m.owner().equals(p.getUuid())&&m.expires()>p.getServerWorld().getTime();}
    static void status(ServerPlayerEntity p,CharacterCatalog.Ability a,LivingEntity e,net.minecraft.registry.entry.RegistryEntry<StatusEffect> type,int ticks,int amplifier){boolean technique=a.branch()>=0&&CharacterService.summary(p).count("technique",a.branch())>0;boolean boss=boss(e);ticks=AbilityMath.statusTicks(ticks,technique,boss);amplifier=AbilityMath.statusAmplifier(amplifier,boss);e.addStatusEffect(new StatusEffectInstance(type,ticks,amplifier,false,true));}
    static boolean boss(LivingEntity e){return e.getMaxHealth()>=AbilityMath.BOSS_HEALTH_THRESHOLD;}
    static void state(LivingEntity e,ComboRules.State s,long now){var m=STATES.computeIfAbsent(e.getUuid(),k->new EnumMap<>(ComboRules.State.class));Long before=m.put(s,now+ComboRules.STATE_TICKS);
        // Zonas se reaplicam a cada tick: só avisa quem observa quando o estado é novo ou seu timer mudou um segundo ou mais.
        if(before==null||before<=now||now+ComboRules.STATE_TICKS-before>=20)syncStates(e,now);}
    /** Envia o conjunto inteiro de estados da entidade (sem os expirados) a todos que a acompanham; os clientes os expiram sozinhos. */
    private static void syncStates(LivingEntity e,long now){if(!(e.getWorld() instanceof ServerWorld))return;var m=STATES.get(e.getUuid());var enc=com.aetheria.util.ComboStateMask.encode(m==null?Map.of():m,now);var packet=new com.aetheria.network.ComboStatePayload(e.getId(),enc.mask(),enc.ticks());
        for(var observer:PlayerLookup.tracking(e))if(ServerPlayNetworking.canSend(observer,com.aetheria.network.ComboStatePayload.ID))ServerPlayNetworking.send(observer,packet);
        if(e instanceof ServerPlayerEntity self&&ServerPlayNetworking.canSend(self,com.aetheria.network.ComboStatePayload.ID))ServerPlayNetworking.send(self,packet);}
    private static Set<ComboRules.State> states(LivingEntity e,long now){var m=STATES.get(e.getUuid());if(m==null)return Set.of();m.values().removeIf(t->t<=now);return m.isEmpty()?Set.of():EnumSet.copyOf(m.keySet());}
    static Set<ComboRules.State> statesOf(LivingEntity e,long now){return states(e,now);}
    static boolean has(LivingEntity e,ComboRules.State s,long now){var m=STATES.get(e.getUuid());return m!=null&&m.getOrDefault(s,0L)>now;}
    /** Os estados elementais ativos de qualquer coisa, para o HUD de trava de mira e para os testes (relógio do servidor). */
    public static Set<ComboRules.State> statesFor(LivingEntity e){return e.getWorld() instanceof ServerWorld w?states(e,w.getTime()):Set.of();}
    /**
     * Aplica um toque elemental vindo de uma arma elemental, inscrição elemental ou Frasco de Convergência:
     * dispara uma reação real de {@link ComboRules} se um estado compatível já estiver presente (creditando
     * {@link CombatFeed#reaction} e as missões), ou senão prepara o estado do elemento no alvo.
     */
    public static ComboRules.Reaction applyElementalTouch(ServerPlayerEntity p, LivingEntity target, String element, float bonusDamage) {
        if (p == null || target == null || !target.isAlive() || !enemy(p, target)) return null;
        String effect = switch (element == null ? "" : element) {
            case "earth" -> "fissure";
            case "fire" -> "emberlance";
            case "water" -> "waterwhip";
            case "air" -> "windblade";
            default -> "";
        };
        if (effect.isEmpty()) return null;
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        var reaction = ComboRules.react(effect, false, states(target, now));
        if (reaction != null) {
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
                DEBUG_REACTIONS.merge(reaction.name(), 1, Integer::sum);
            }
            var m = STATES.get(target.getUuid());
            if (m != null && !reaction.consumed().isEmpty()) {
                reaction.consumed().forEach(m::remove);
                syncStates(target, now);
            }
            AbilityFx.burst(w, target.getBoundingBox().getCenter(), reaction.splash() ? 2.0 : 1.2, reaction.color());
            com.aetheria.registry.ModSounds.play(w, target.getPos(),
                    ComboRules.sound(reaction.kind()), SoundCategory.PLAYERS, 0.75F, ComboRules.pitch(reaction.kind()));
            Lineages.reacted(p, now);
            CombatFeed.reaction(p, reaction);
            p.sendMessage(Text.literal("✦ ").append(Text.translatable("combo.aetheria.reaction." + reaction.kind().name().toLowerCase(Locale.ROOT)))
                    .styled(t -> t.withColor(reaction.color())), true);
            float reactDmg = Math.min(12.0F, Math.max(2.0F, bonusDamage) * Math.max(0.25F, reaction.multiplier() - 1.0F) * 2.5F);
            if (reactDmg > 0.1F && !RECURSION.contains(target.getUuid())) {
                RECURSION.add(target.getUuid());
                try {
                    target.timeUntilRegen = 0;
                    target.damage(p.getDamageSources().indirectMagic(p, p), reactDmg);
                } finally {
                    RECURSION.remove(target.getUuid());
                }
            }
            if (reaction.splash()) {
                for (var other : around(p, target.getBoundingBox().getCenter(), 2.5)) {
                    if (other != target && !RECURSION.contains(other.getUuid())) {
                        RECURSION.add(other.getUuid());
                        try { other.damage(p.getDamageSources().indirectMagic(p, p), reactDmg * 0.5F); } finally { RECURSION.remove(other.getUuid()); }
                    }
                }
            }
            return reaction;
        }
        var own = ComboRules.applies(effect);
        if (own != null) state(target, own, now);
        return null;
    }
    /** Dano bruto de habilidade com a fonte de dano da classe; retorna se acertou. */
    /** The last tick each reaction went off on each target, for {@link ComboRules#rests}. */
    private static final Map<UUID,EnumMap<ComboRules.Kind,Long>> REACTED=new HashMap<>();
    /** F2: one reaction per ability, per target, per tick (per volley, for several shots). Three lances landing together used
     *  to take turns: one consumed the chill, the next laid it again, the third consumed it, so the total hung on their
     *  order. Now the first of them reacts and the rest land plain. */
    private static final Map<String,Long> REACTED_TICK=new HashMap<>();
    private static boolean firstReaction(LivingEntity e,CharacterCatalog.Ability a,ComboRules.Reaction r,long now){
        if(r==null)return true;String key=e.getUuid()+"|"+a.id();
        if(REACTED_TICK.size()>1024)REACTED_TICK.values().removeIf(t->t<now);
        // The shots of one volley can land a tick or two apart: for those, a few ticks count as the same instant (no
        // cooldown is shorter than 20 ticks, so it never reaches the next cast).
        int window=AbilityMath.isProjectile(a.effect())&&AbilityMath.shotCount(a.effect())>1?4:1;
        Long last=REACTED_TICK.get(key);if(last!=null&&now-last<window){com.aetheria.util.QaCounters.bump("reaction_held");return false;}
        REACTED_TICK.put(key,now);return true;
    }
    private static boolean resting(LivingEntity e,ComboRules.Reaction r,long now){
        if(r==null||!r.consumed().isEmpty())return false;
        var seen=REACTED.computeIfAbsent(e.getUuid(),u->new EnumMap<>(ComboRules.Kind.class));Long last=seen.get(r.kind());
        if(last!=null&&ComboRules.rests(r,last,now))return true;
        seen.put(r.kind(),now);return false;
    }
    static boolean deal(ServerPlayerEntity p,LivingEntity e,CharacterCatalog.Ability a,float damage){
        // Every blow of an ability lands whole: the half second of grace a body takes after a hit (the game's own) would
        // swallow the second arrow of a volley, the pulses of a torrent, every pillar after the first.
        e.timeUntilRegen=0;
        RECURSION.add(e.getUuid());try{return e.damage(a.mana()?p.getDamageSources().indirectMagic(p,p):p.getDamageSources().playerAttack(p),damage);}finally{RECURSION.remove(e.getUuid());}
    }
    static float hit(ServerPlayerEntity p,LivingEntity e,CharacterCatalog.Ability a,float multiplier){
        if(!enemy(p,e)||!p.canSee(e)&&!ClassAbilities.unseenAllowed(a))return 0;var w=p.getServerWorld();long now=w.getTime();
        float damage=power(p,a)*multiplier;String kind=a.effect();var sum=CharacterService.summary(p);
        if(kind.equals("execute")&&e.getHealth()/e.getMaxHealth()<.35){damage*=1.5F;
            // F2: the killing blow is told apart from a plain one: a low crash and a spray of crit sparks on the foe.
            com.aetheria.registry.ModSounds.play(w,e.getPos().add(0,1,0),"stun_crash",SoundCategory.PLAYERS,.8F,.6F);
            w.spawnParticles(ParticleTypes.CRIT,e.getX(),e.getBodyY(.6),e.getZ(),16,.35,.4,.35,.25);w.spawnParticles(ParticleTypes.DAMAGE_INDICATOR,e.getX(),e.getBodyY(.6),e.getZ(),4,.25,.2,.25,.1);
            // Seen side by side (f2-looks-20261215-a2), the grey sparks alone were too quiet: a red flash bursts from the wound.
            AbilityFx.burst(w,new Vec3d(e.getX(),e.getBodyY(.6),e.getZ()),1.3,0xFF2A1E);AbilityFx.ring(w,e.getPos().add(0,.05,0),1.6,0xFF2A1E,10);
            com.aetheria.util.QaCounters.bump("execute_cue");}
        if(marked(p,e)&&(a.owner().equals("artificer")||Set.of("curseburst","harvest","drain").contains(kind)))damage*=1.25F;
        boolean mastery=a.branch()>=0&&sum.count("mastery",a.branch())>0;
        if(mastery){
            // Balance 14/12: the low-health fury does not stack on an execution (with both, a blow passed 26).
            if(a.owner().equals("berserker")&&p.getHealth()<p.getMaxHealth()*.5F&&!(kind.equals("execute")&&e.getHealth()/e.getMaxHealth()<.35))damage*=1.2F;
            if(a.owner().equals("assassin")&&(e.hasStatusEffect(StatusEffects.POISON)||e.getRotationVector().dotProduct(p.getPos().subtract(e.getPos()).normalize())<-.3))damage*=1.25F;
            if(a.owner().equals("warrior"))status(p,a,e,StatusEffects.WEAKNESS,50,0);
            if(a.owner().equals("ranger")||a.owner().equals("artificer"))mark(p,e);
            if(a.owner().equals("lancer")&&!p.isOnGround())damage*=1.2F;
            if(a.owner().equals("pyromancer")&&(e.isOnFire()||has(e,ComboRules.State.BURN,now)))damage*=1.15F;
            if(a.owner().equals("voidblade")&&has(e,ComboRules.State.EXPOSE,now))damage*=1.2F;
        }
        String lineage=CharacterService.get(p).lineage();
        if(lineage.equals("draconic")&&e.isOnFire())damage*=1.1F;
        if(lineage.equals("umbral")&&w.getLightLevel(p.getBlockPos())<=7)damage*=1.12F;
        damage*=Lineages.power(p,lineage,kind);
        // Anéis elementais, a máscara, armas e inscrições, multiplicados por uma tempestade elemental soprando onde o golpe cai.
        damage*=(float)com.aetheria.gear.ElementalGear.abilityPower(p,e.getPos(),kind);
        if(AMBUSH.getOrDefault(p.getUuid(),0L)>now){damage*=1.3F;AMBUSH.remove(p.getUuid());}
        // Balance 14/12: the monk's cadence. An Opening Palm that lands leaves a beat for 3 s; the Cadence Fists' opening blow spends it for +25%.
        if(kind.equals("flurry")&&CADENCE.getOrDefault(p.getUuid(),0L)>now){damage*=AbilityMath.CADENCE_BONUS;com.aetheria.util.QaCounters.bump("monk_cadence_spent");}
        var style=CastMotion.style(kind);boolean melee=style==CastMotion.Style.SLASH||style==CastMotion.Style.HEAVY||style==CastMotion.Style.MARTIAL;
        var found=ComboRules.react(kind,melee,states(e,now));var reaction=resting(e,found,now)||!firstReaction(e,a,found,now)?null:found;
        if(reaction!=null){if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())DEBUG_REACTIONS.merge(reaction.name(),1,Integer::sum);damage*=reaction.multiplier();var m=STATES.get(e.getUuid());if(m!=null&&!reaction.consumed().isEmpty()){reaction.consumed().forEach(m::remove);syncStates(e,now);}
            AbilityFx.burst(w,e.getBoundingBox().getCenter(),reaction.splash()?2.2:1.3,reaction.color());
            // Each reaction its own sound (ComboRules.sound); the seven elemental ones play it with their mechanics.
            if(reaction.kind().ordinal()<=ComboRules.Kind.ARC.ordinal())com.aetheria.registry.ModSounds.play(w,e.getPos(),ComboRules.sound(reaction.kind()),SoundCategory.PLAYERS,.85F,ComboRules.pitch(reaction.kind()));
            ElementalAbilities.reaction(p,e,a,reaction,damage,now);Lineages.reacted(p,now);CombatFeed.reaction(p,reaction);
            p.sendMessage(Text.literal("✦ ").append(Text.translatable("combo.aetheria.reaction."+reaction.kind().name().toLowerCase(Locale.ROOT))).styled(t->t.withColor(reaction.color())),true);
            if(reaction.splash())for(var other:around(p,e.getBoundingBox().getCenter(),2.5))if(other!=e)deal(p,other,a,Math.min(38,damage*.5F));
        }
        boolean crit=sum.general("g_crit")>0&&w.random.nextFloat()<sum.general("g_crit");if(crit){damage*=1.5F+(float)sum.general("g_critdmg");AbilityFx.burst(w,e.getEyePos(),.7,0xFFF2C8);}
        if(marked(p,e))damage+=2;
        damage=Math.min(e instanceof PlayerEntity?e.getMaxHealth()*.2F:38,damage);
        float before=e.getHealth()+e.getAbsorptionAmount();
        if(!deal(p,e,a,damage))return 0;
        if(kind.equals("palm")&&a.id().equals("monk_initiate")){CADENCE.put(p.getUuid(),now+60);com.aetheria.util.QaCounters.bump("monk_cadence_set");}
        float shown=Math.max(0,before-(e.getHealth()+e.getAbsorptionAmount()));
        ClassCompanions.focus(p,e);
        if(kind.equals("firebolt")||kind.equals("flask")||AbilityMath.element(kind).equals("fire"))e.setOnFireFor(3);
        Lineages.struck(p,lineage,kind,e,now);
        // F2: the drain is seen and heard when it takes: a thread of shadow from the one struck back to the blade's bearer.
        if(ElementalAbilities.draining(p,now)&&sustain(p,Math.min(3,damage*.15F),4)){
            AbilityFx.streak(w,e.getBoundingBox().getCenter(),p.getPos().add(0,1,0),.12,0x8A4FD8,false,8);
            com.aetheria.registry.ModSounds.play(w,e.getBoundingBox().getCenter(),"shadow_drain",SoundCategory.PLAYERS,.5F,1.3F);
        }
        CombatFeed.damage(p,e,shown,kind,crit,reaction);ClassBench.struck(e,a.id(),shown);
        var impact=AbilityMath.impactStatus(kind);
        if(impact!=null)status(p,a,e,switch(impact.kind()){
            case "slowness"->StatusEffects.SLOWNESS;case "poison"->StatusEffects.POISON;case "weakness"->StatusEffects.WEAKNESS;
            default->throw new IllegalStateException("Unknown impact status "+impact.kind());
        },impact.ticks(),impact.amplifier());
        var own=ComboRules.applies(kind);if(own!=null&&reaction==null)state(e,own,now);
        if(Set.of("sparkbolt","mark","curse").contains(kind))mark(p,e);
        // F2: a drain that heals is seen: a pale green thread runs from the foe back to the caster, with a soft chime.
        if((Set.of("drainbolt","drain","harvest").contains(kind)||mastery&&a.owner().equals("necromancer"))&&sustain(p,Math.min(2,damage*.16F),0)){
            AbilityFx.streak(w,e.getBoundingBox().getCenter(),p.getPos().add(0,1.1,0),.18,0x9BE0A8,false,10);w.spawnParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1.2,p.getZ(),3,.25,.3,.25,0);
            com.aetheria.registry.ModSounds.play(w,p.getPos().add(0,1,0),"shadow_drain",SoundCategory.PLAYERS,.35F,1.3F);com.aetheria.util.QaCounters.bump("drain_shown");}
        if(mastery){
            if(a.owner().equals("paladin"))sustain(p,1,0);
            if(a.owner().equals("druid"))p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,40,0));
            if(a.owner().equals("monk"))sustain(p,0,3);
            if(a.owner().equals("stormcaller")){state(e,ComboRules.State.SHOCK,now);var next=around(p,e.getBoundingBox().getCenter(),4).stream().filter(o->o!=e).findFirst().orElse(null);if(next!=null&&deal(p,next,a,Math.min(38,damage*.3F)))AbilityFx.beam(w,e.getBoundingBox().getCenter(),next.getBoundingBox().getCenter(),.15,0xB9D4FF,true,6);}
            if(a.owner().equals("bard"))for(var friend:allies(p,p.getPos(),6))friend.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,40,0,false,true));
            if(a.owner().equals("chronomancer"))status(p,a,e,StatusEffects.SLOWNESS,30,1);
            if(a.owner().equals("alchemist"))status(p,a,e,StatusEffects.POISON,40,0);
            // As maestrias elementais. Um estado que uma reação acabou de consumir não é recolocado na hora pelo mesmo golpe.
            switch(a.owner()){
                case "geomancer" -> {if(reaction==null)state(e,ComboRules.State.FRACTURED,now);absorb(p,Math.min(6,p.getAbsorptionAmount()+1),200);}
                case "pyromancer" -> e.setOnFireFor(5);
                case "hydromancer" -> {if(reaction==null)state(e,ComboRules.State.SOAKED,now);sustain(p,1,0);}
                case "aeromancer" -> {if(reaction==null)state(e,ComboRules.State.WINDSWEPT,now);sustain(p,0,3);}
                case "voidblade" -> sustain(p,1,0);
                case "cryomancer" -> {if(reaction==null)state(e,ComboRules.State.CHILL,now);status(p,a,e,StatusEffects.SLOWNESS,30,1);}
                default -> {}
            }
        }
        if(sum.keystone(a.branch()).equals("vamp"))p.heal(Math.min(3,damage*.12F));
        if(FURY.getOrDefault(p.getUuid(),0L)>now)p.heal(.5F);
        // F2: a rune is spent per blow, not per one struck (a pulse through three marks all three for one rune), and they fade with the enchantment.
        var runes=RUNES.get(p.getUuid());
        if(runes!=null&&now>=runes.until())RUNES.remove(p.getUuid());
        else if(runes!=null){mark(p,e);if(runes.spentAt()!=now){int left=runes.charges()-1;
            if(left<=0)RUNES.remove(p.getUuid());else RUNES.put(p.getUuid(),new Runes(left,runes.until(),now));
            p.sendMessage(Text.translatable("message.aetheria.ability.runes_left",left),true);com.aetheria.util.QaCounters.bump("rune_spent");}}
        if(augmented(p,a,AbilityMath.Augment.MELEE))BLEEDS.put(e.getUuid(),new Bleed(p.getUuid(),now+AbilityMath.BLEED_TICKS,now+20));
        particles(w,e.getBoundingBox().getCenter(),a,4,.22);Impact.landed(p,e,a,damage);return damage;
    }
    static boolean sustain(ServerPlayerEntity p,float heal,double vigor){long now=p.getServerWorld().getTime();if(now<SUSTAIN.getOrDefault(p.getUuid(),0L))return false;SUSTAIN.put(p.getUuid(),now+25);p.heal(heal);var r=ResourcesAttachment.get(p);ResourcesAttachment.set(p,r.withVigor(r.vigor()+vigor,ResourceService.maxVigor(p)));return true;}
    static void cleanse(LivingEntity e){for(var effect:List.copyOf(e.getStatusEffects()))if(effect.getEffectType().value().getCategory()==StatusEffectCategory.HARMFUL)e.removeStatusEffect(effect.getEffectType());}
    static void absorb(LivingEntity e,float amount){absorb(e,amount,240);}
    /**
     * Corações de absorção que existem de verdade. Desde a 1.20.2 {@code setAbsorptionAmount} é limitado pelo atributo de
     * absorção máxima, que é 0 a menos que o efeito Absorção o aumente, então definir só a quantidade (o que este auxiliar
     * fazia) não concedia nada. O efeito é aplicado no nível que comporta a quantidade, oculto, e a quantidade é
     * então ajustada para exatamente o que a habilidade promete.
     */
    static void absorb(LivingEntity e,float amount,int ticks){
        if(amount<=0||e.getAbsorptionAmount()>=amount)return;
        e.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION,ticks,Math.max(0,(int)Math.ceil(amount/4F)-1),false,false,true));
        e.setAbsorptionAmount(amount);
    }
    public static float adjustDamage(LivingEntity victim,DamageSource source,float amount){
        if(victim instanceof ServerPlayerEntity p){
            if(FURY.getOrDefault(p.getUuid(),0L)>p.getServerWorld().getTime())amount*=1.15F;
            var profile=CharacterService.get(p);
            if(profile.chosen()){String lineage=profile.lineage();var sum=CharacterService.summary(p);
                if(lineage.equals("draconic")&&source.isIn(DamageTypeTags.IS_FIRE))amount*=.6F;
                if(source.isIn(DamageTypeTags.IS_FALL)){if(ElementalAbilities.softLanding(p))return 0;amount*=(lineage.equals("fey")?.5F:1)*(float)(1-Math.min(.6,sum.general("g_fall")));}
                amount=Lineages.taken(p,lineage,source,amount);
                if(sum.general("g_dodge")>0&&source.getAttacker() instanceof LivingEntity&&source.getSource()==source.getAttacker()&&!source.isIn(DamageTypeTags.IS_PROJECTILE)&&p.getRandom().nextFloat()<sum.general("g_dodge")){AbilityFx.streak(p.getServerWorld(),p.getPos(),p.getPos().add(0,1.8,0),.5,0xDDEEFF,false,6);return 0;}
            }
        }
        if(source.getAttacker() instanceof ServerPlayerEntity p){
            if(!RECURSION.contains(victim.getUuid())&&marked(p,victim)&&enemy(p,victim))amount+=2;
            var m=STATES.get(victim.getUuid());if(m!=null&&m.getOrDefault(ComboRules.State.EXPOSE,0L)>victim.getWorld().getTime())amount*=ComboRules.EXPOSE_BONUS;
        }
        return amount;
    }
    // ---------- visuais ----------
    /** Um efeito de poeira por habilidade, criado uma vez: anéis e rastros o pedem uma vez por ponto de partícula. */
    private static final Map<String,ParticleEffect> DUST=new java.util.concurrent.ConcurrentHashMap<>();
    private static ParticleEffect dust(CharacterCatalog.Ability a){return DUST.computeIfAbsent(a.id(),id->buildDust(a));}
    private static ParticleEffect buildDust(CharacterCatalog.Ability a){int c=color(a);return new DustParticleEffect(new org.joml.Vector3f(((c>>16)&255)/255F,((c>>8)&255)/255F,(c&255)/255F),CastMotion.style(a.effect())==CastMotion.Style.BOW?.3F:.7F);}
    static void particles(ServerWorld w,Vec3d p,CharacterCatalog.Ability a,int count,double spread){w.spawnParticles(dust(a),p.x,p.y,p.z,count,spread,spread,spread,.01);}
    /** Cor do elemento da luz de uma habilidade, recorrendo à cor da classe. */
    static int color(CharacterCatalog.Ability a){
        return switch(a.effect()){
            case "firebolt","meteor","flask","firepool","bigbomb","fury" -> 0xFF7A2E;
            case "frostbolt","frostflask","stasis" -> 0x8FE3FF;
            case "poisonbolt","poisoncloud","acidflask" -> 0x8BE05A;
            case "holybolt","holywave","smite","ward","aura","heal" -> a.owner().equals("druid")?0x9BE07A:0xFFE08A;
            case "drainbolt","drain","curse","curseburst","harvest","familiar","procession" -> 0x9BE0A8;
            case "chain","sparkbolt","stormbolt","thunder","tempest","stormdash","cyclone","balllightning","staticfield","turret" -> 0xB9D4FF;
            default -> {
                if(!AbilityMath.element(a.effect()).isEmpty())yield switch(AbilityMath.element(a.effect())){case "earth"->0xD9A45B;case "storm"->0xB9D4FF;case "fire"->0xFF7A2E;case "water"->0x3F9BFF;case "air"->0xBFF5E0;case "ice"->0x9FE8FF;default->0xA05CFF;};
                var v=CharacterCatalog.vocation(a.owner());yield v==null?0xFFFFFF:v.color();
            }
        };
    }
    /** Sigil motif drawn by the client: 0 runes, 1 clock, 2 notes, 3 storm, 4 flame, 5 leaves, 6 the twelve-sided rune of earth. */
    static int motif(CharacterCatalog.Ability a){return switch(a.owner()){case "chronomancer"->1;case "bard"->2;case "stormcaller","aeromancer"->3;case "alchemist","berserker","pyromancer"->4;case "druid","ranger"->5;case "geomancer"->6;default->0;};}
    private static void execute(ServerPlayerEntity p,Cast cast){
        var a=cast.skill();if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()){
            EXECUTED.add(a.id());DEBUG_EXECUTIONS.add(new DebugExecution(p.getUuid(),a.id(),a.effect(),p.getServerWorld().getTime()));if(DEBUG_EXECUTIONS.size()>256)DEBUG_EXECUTIONS.removeFirst();
        }var w=p.getServerWorld();var o=p.getEyePos().add(0,-.18,0);double r=range(p,a);String effect=a.effect();int col=color(a);if(qaRangeListener!=null)qaRangeListener.accept(effect,r);
        // Aimed where the player looks now, at the end of the windup, and at the locked foe when there is one; an echo repeats its original.
        var dir=cast.echo()?cast.direction():AimService.direction(p,cast,o);
        if(!cast.echo()&&AbilityMath.echoable(effect)&&CharacterService.summary(p).keystone(a.branch()).equals("echo"))CASTS.add(new Cast(p.getUuid(),share(p,a,effect,a.range(),AbilityMath.ECHO_POWER),o,dir,w.getTime(),AbilityMath.ECHO_DELAY,w.getRegistryKey(),true,cast.lock(),cast.assist()));
        var family=CastMotion.style(effect);
        // At the caster only what happens at the caster (a ward rising, a heal, a summon, a step): the sound of a blow is
        // played where and when it lands (Impact.landed, the zones' pulses, the engines' own strikes), never before.
        if(AbilityMath.soundsAtCaster(effect)&&!AbilityMath.ownSoundAtCaster(effect))com.aetheria.registry.ModSounds.play(w,p.getPos(),impactSound(effect),SoundCategory.PLAYERS,.85F,1);
        // F2: a heal that reaches everyone in range draws its ring at that range, so no ally is healed outside the circle shown.
        if(family==CastMotion.Style.RESTORE)AbilityFx.ring(w,p.getPos().add(0,.05,0),a.effect().equals("heal")||a.effect().equals("secondwind")?Math.max(1,r):Math.max(1.5,Math.min(3,r)),col,16);
        if(AbilityMath.isProjectile(effect)){
            int count=AbilityMath.shotCount(effect);double spread=effect.equals("volley")?.09:effect.equals("icelance")?.05:.14;// Balance 14/12: the crystal lances fly closer together (.05 rad, was .1), so the side ones still meet a foe at 12 m (they missed past 6).
boolean split=augmented(p,a,AbilityMath.Augment.PROJECTILE);
            double speed=Set.of("arrow","pierce","volley","harpoon","icelance","chronobolt","poisonbolt").contains(effect)?1.5:effect.equals("windblade")?1.6:Set.of("stormbolt","emberlance","iceshard").contains(effect)?1.35:1;
            // Through the point under the crosshair (or the led mark) from the hand, not along the eyes' line a hand's width above it.
            Vec3d from=o.add(dir.multiply(.45)),aim=AimService.projectile(p,cast,from,r,speed);
            for(int i=0;i<count;i++)launch(p,a,from,aim.rotateY((float)((i-(count-1)/2.0)*spread)).multiply(speed),1,0);
            if(split)for(int side:new int[]{-1,1})launch(p,a,from,aim.rotateY(side*.22F).multiply(speed),AbilityMath.SPLIT_POWER,0);
            return;
        }
        if(ClassAbilities.execute(p,cast,o,dir,r)||ElementalAbilities.execute(p,cast,o,dir,r))return;
        if(Set.of("strike","sweep","palm","smite","execute","smash").contains(effect)){
            cone(p,a,dir,r,1);
            // F2: an open palm is no blade: it lands as a burst of force in front of the hand (a flash and a puff of air), with no sword arc.
            if(effect.equals("palm")){Vec3d at=p.getEyePos().add(0,-.35,0).add(dir.multiply(Math.min(1.8,r*.6)));AbilityFx.burst(w,at,.7,col);w.spawnParticles(ParticleTypes.CLOUD,at.x,at.y,at.z,6,.12,.12,.12,.06);w.spawnParticles(ParticleTypes.FLASH,at.x,at.y,at.z,1,0,0,0,0);com.aetheria.util.QaCounters.bump("palm_burst");return;}
            AbilityFx.slash(w,p,dir,Math.max(2.2,Math.min(4.5,r)),col,effect.equals("smash")||effect.equals("smite")?AbilityFx.OVERHEAD:effect.equals("sweep")?AbilityFx.SWEEP_LEFT:AbilityFx.SWEEP_RIGHT,effect.equals("sweep")?9:7);
            if(effect.equals("smash")){AbilityFx.ring(w,p.getPos().add(dir.multiply(1.6)).add(0,.05,0),2.4,col,12);AbilityFx.burst(w,p.getPos().add(dir.multiply(1.8)).add(0,.3,0),1.2,col);}
            return;
        }
        switch(effect){
            case "dash","lunge","leap"->{Vec3d from=p.getPos();SkillEffects.dash(p,dir,effect.equals("lunge")?1:1.15,effect.equals("leap")?.55:.1);Vec3d across=new Vec3d(dir.x,0,dir.z);if(across.lengthSquared()<1e-2)across=Vec3d.fromPolar(0,p.getYaw());AbilityFx.streak(w,from.add(0,1,0),from.add(across.normalize().multiply(4)).add(0,1,0),.5,col,false,10);
                for(int after:AbilityMath.followUpTicks(effect))CASTS.add(new Cast(p.getUuid(),share(p,a,"strike",/* F2: its execution grows the reach by the Technique again, so it gets the reach before that growth (it was counted twice: 4.6 for 4). */r>0?Math.min(4*a.range()/r,a.range()):a.range(),AbilityMath.LUNGE_FOLLOW),o,dir,w.getTime(),after,w.getRegistryKey(),true,cast.lock(),cast.assist()));
                if(effect.equals("leap"))ClassAbilities.arriveOnLanding(p,a,4);else ClassAbilities.arrive(p,a,10);}
            case "blink"->{Vec3d from=p.getPos(),goal=path(p,dir,r);
                if(teleport(p,goal)){AbilityFx.burst(w,from.add(0,1,0),1,col);AbilityFx.streak(w,from.add(0,1,0),goal.add(0,1,0),.35,col,false,8);AbilityFx.burst(w,goal.add(0,1,0),1,col);p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY,20,0,false,false));AMBUSH.put(p.getUuid(),w.getTime()+60);ClassAbilities.arrive(p,a,1);}}
            case "guard"->{int t=buffTicks(p,a,60);p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,t,1));AbilityFx.dome(w,p,p.getPos(),1.25,col,0,t);/* Balance 14/12: the absorption lasts as long as the Resistance and the dome (it lasted 12 s). */absorb(p,4+(augmented(p,a,AbilityMath.Augment.BUFF)?4:0),t);/* Balance 14/12: the paladin's Aegis also shields the allies beside it (Resistance I and 2 absorption, 4 m), so it is no copy of the warrior's guard. */if(a.owner().equals("paladin"))for(var friend:allies(p,p.getPos(),4)){if(friend==p)continue;friend.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,t,0));absorb(friend,2,t);com.aetheria.util.QaCounters.bump("aegis_ally");}
                for(var e:targets(p,p.getPos(),8))if(e instanceof MobEntity mob&&foe(p,e))mob.setTarget(p);AbilityFx.ring(w,p.getPos().add(0,.05,0),8,col,14);}
            case "counter"->{int t=buffTicks(p,a,60);COUNTER.put(p.getUuid(),w.getTime()+t);COUNTER_TOLD.remove(p.getUuid());AbilityFx.dome(w,p,p.getPos(),1.25,col,0,t);COUNTER_POWER.put(p.getUuid(),Math.max(6,power(p,a)));p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,t,0));if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);}
            case "heal","secondwind"->{float amount=Math.min(AbilityMath.HEAL_CAP,power(p,a))*(augmented(p,a,AbilityMath.Augment.HEAL)?AbilityMath.HEAL_BONUS:1);healAllies(p,p.getPos(),Math.max(1,r),amount,augmented(p,a,AbilityMath.Augment.HEAL));
                if(effect.equals("secondwind")){var resource=ResourcesAttachment.get(p);ResourcesAttachment.set(p,resource.withVigor(resource.vigor()+18,ResourceService.maxVigor(p)));p.removeStatusEffect(StatusEffects.SLOWNESS);p.removeStatusEffect(StatusEffects.WEAKNESS);if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);}
                AbilityFx.aura(w,p,p.getPos(),1.1,col,1,24);}
            case "meditate"->{if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);int aura=AbilityFx.auraId(w,p,p.getPos(),1.2,col,1,60);ZONES.add(new Zone(p.getUuid(),a,p.getPos(),w.getTime(),0,w.getRegistryKey(),1,1,aura));}
            case "rally"->{/* Balance 14/12: the shout's reach is held like the other areas around the caster (with the Technique it reached 8). */for(var e:targets(p,p.getPos(),AbilityMath.cappedArea(effect,r,a.range()))){if(!foe(p,e))continue;e.takeKnockback(.5,p.getX()-e.getX(),p.getZ()-e.getZ());status(p,a,e,StatusEffects.WEAKNESS,50,0);}
                for(var friend:allies(p,p.getPos(),r)){friend.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,buffTicks(p,a,100),0));cleanse(friend);}AbilityFx.ring(w,p.getPos().add(0,.05,0),r,col,16);AbilityFx.burst(w,p.getEyePos(),1.4,col);
                // F2: Persistence gives the shout its 4 absorption, as it does every other buff.
                if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);}
            case "aspect"->{int t=buffTicks(p,a,140);p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,t,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST,t,0));var resource=ResourcesAttachment.get(p);ResourcesAttachment.set(p,resource.withVigor(resource.vigor()+15,ResourceService.maxVigor(p)));if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);// F2: the wolf's aspect looks and sounds like a wolf: a soft howl and a pale wolf at the wearer's side for as long as it lasts (the silver motes alone did not read as a wolf).
AbilityFx.aura(w,p,p.getPos(),1,0xC8DCFF,AbilityFx.AURA_WOLF,t);w.playSound(null,p.getX(),p.getY(),p.getZ(),net.minecraft.sound.SoundEvents.ENTITY_WOLF_HOWL,SoundCategory.PLAYERS,.45F,1.15F);com.aetheria.util.QaCounters.bump("aspect_howl");}
            case "fury"->{int t=buffTicks(p,a,140);FURY.put(p.getUuid(),w.getTime()+t);p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH,t,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,t,0));if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);AbilityFx.aura(w,p,p.getPos(),1,col,4,t);AbilityFx.burst(w,p.getEyePos(),1.5,col);}
            case "enchant"->{int t=buffTicks(p,a,120);p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH,t,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,t,0));RUNES.put(p.getUuid(),new Runes(3,w.getTime()+t,-1));if(augmented(p,a,AbilityMath.Augment.BUFF))absorb(p,4);AbilityFx.aura(w,p,p.getPos(),1,col,0,t);}
            // No foe under the aim: half the cost back and a word on the action bar, as the delayed sentence does (F2: the
            // cost and the cooldown used to go without a sign).
            case "mark","curse","drain"->{var target=AimService.single(p,cast,o,dir,r,.94);if(target==null||!enemy(p,target)){ElementalAbilities.refundHalf(p,a,"message.aetheria.elemental.no_target");com.aetheria.util.QaCounters.bump("no_target_refund");}else{/* Balance 14/12: the Vital Bond marks before it strikes, so its own mark pays it (it was only paid on foes marked by another skill). */if(effect.equals("drain"))mark(p,target);hit(p,target,a,1);if(!effect.equals("drain"))mark(p,target);AbilityFx.beam(w,o,target.getEyePos(),.18,col,false,10);AbilityFx.burst(w,target.getEyePos(),.8,col);
                if(augmented(p,a,AbilityMath.Augment.TARGETED)){var extra=around(p,target.getPos(),6).stream().filter(e->e!=target).findFirst().orElse(null);if(extra!=null){hit(p,extra,a,AbilityMath.TARGET_EXTRA_POWER);mark(p,extra);AbilityFx.beam(w,target.getEyePos(),extra.getEyePos(),.14,col,false,10);}}}}
            case "chain"->{var first=AimService.single(p,cast,o,dir,r,.93);if(first==null||!enemy(p,first)){ElementalAbilities.refundHalf(p,a,"message.aetheria.elemental.no_target");com.aetheria.util.QaCounters.bump("no_target_refund");break;}var seen=new HashSet<UUID>();LivingEntity current=first;Vec3d from=o;int jumps=4+(augmented(p,a,AbilityMath.Augment.TARGETED)?2:0);
                for(int i=0;i<jumps&&current!=null;i++){hit(p,current,a,Math.max(.4F,1-i*.15F));seen.add(current.getUuid());Vec3d to=current.getBoundingBox().getCenter();AbilityFx.beam(w,from,to,.16,col,true,8);from=to;Vec3d near=to;current=around(p,from,5).stream().filter(e->!seen.contains(e.getUuid())&&foe(p,e)).min(java.util.Comparator.comparingDouble(e->e.getBoundingBox().getCenter().squaredDistanceTo(near))).orElse(null);}}
            case "flurry"->{cone(p,a,dir,r,.65F);if(CADENCE.remove(p.getUuid())!=null)AbilityFx.burst(w,p.getEyePos().add(dir.multiply(1.2)),.6,col);AbilityFx.slash(w,p,dir,Math.max(2,r),col,AbilityFx.SWEEP_RIGHT,6);// F2: the follow-ups carry the skill's own reach, which their execution grows by the technique once (passing r grew it twice, 3.5 to 4.6).
                for(int after:AbilityMath.followUpTicks(effect))CASTS.add(new Cast(p.getUuid(),share(p,a,"palm",a.range(),.65F),o,dir,w.getTime(),after,w.getRegistryKey(),true,cast.lock(),cast.assist()));}
            case "familiar","companion","procession"->{boolean deep=augmented(p,a,AbilityMath.Augment.SUMMON);var stood=ClassCompanions.summon(p,a,effect.equals("procession")?2:1,deep?600:400,deep?AbilityMath.SUMMON_BONUS_DAMAGE:0);
                // F2: the light rises where each one stood up; with no room anywhere round the caster, said, and half the cost back.
                if(stood!=null&&stood.isEmpty())ClassAbilities.denied(p,a,"message.aetheria.ability.no_room");else if(stood!=null)for(var at:stood)AbilityFx.pillar(w,at,1,col,1,24);}
            case "wave","holywave","nova","harvest","roots","curseburst","runeburst"->{double radius=zoneRadius(p,a,AbilityMath.cappedArea(effect,r,a.range()));ZONES.add(new Zone(p.getUuid(),a,p.getPos(),w.getTime(),0,w.getRegistryKey(),radius,1,0));
                // F2: creatures that heed danger are told of the burst for the second before it goes off (marked where it is raised).
                ClassAbilities.warn(p,p.getPos(),radius,22);
                if(AbilityMath.isRingWave(effect))AbilityFx.ring(w,p.getPos().add(0,.05,0),radius,col,AbilityMath.RING_TICKS);
                else if(effect.equals("roots"))AbilityFx.sigil(w,p,p.getPos(),radius,col,crystal(a)?0:5,28);// The mage's prison draws arcane runes, not leaves.
                else{AbilityFx.vortex(w,p.getPos(),radius,col,0,20);// The nova gathers before it bursts: each foe is drawn in by the distance it stands from the centre.
                if(effect.equals("nova"))for(var e:targets(p,p.getPos(),radius))if(!boss(e)){Vec3d to=p.getPos().subtract(e.getPos());double d=to.length();if(d>1.2){e.setVelocity(to.normalize().multiply(Math.min(1.1,d*.2)).add(0,.3,0));e.velocityModified=true;}}}}
            case "meteor","trap","runetrap","thorns","poisoncloud","turret"->{Vec3d center=AimService.ground(p,cast,o,dir,r);boolean trap=effect.equals("trap")||effect.equals("runetrap");
                double radius=zoneRadius(p,a,trap?2.2:effect.equals("meteor")?3.2:Math.min(4,r));boolean deep=augmented(p,a,AbilityMath.Augment.SUMMON);int pulses=effect.equals("meteor")?3:trap?1:effect.equals("turret")?(deep?6:4):4+(augmented(p,a,AbilityMath.Augment.ZONE)?1:0);
                int fx=0;
                if(effect.equals("meteor")){AbilityFx.telegraph(w,center,radius,col,20,4);var sky=center.add(-3,14,-2);AbilityFx.orb(w,sky,center.subtract(sky).multiply(1/20.0),.9,col,AbilityFx.ORB_GLOW,20);ClassAbilities.warn(p,center,radius,20);}
                else if(trap)fx=AbilityFx.sigil(w,null,center,radius,col,effect.equals("trap")?5:0,200);
                // F2: the sentry stands its whole life (twelve seconds) and is taken back when its last shot is spent.
                else if(effect.equals("turret"))fx=AbilityFx.pillarId(w,center,.6,col,1,240);
                else{AbilityFx.sigil(w,null,center,radius,col,motif(a),pulses*20+10);AbilityFx.aura(w,null,center,radius,col,effect.equals("thorns")?5:effect.equals("poisoncloud")?6:2,pulses*20+10);com.aetheria.util.HazardZones.add(w,center,radius,pulses*20+10,p.getUuid(),false);}
                ZONES.add(new Zone(p.getUuid(),a,center,w.getTime(),0,w.getRegistryKey(),radius,pulses,fx));}
            case "ward","aura"->{double radius=zoneRadius(p,a,AbilityMath.cappedArea(effect,r,a.range()));int pulses=4+(augmented(p,a,AbilityMath.Augment.HEAL)?1:0);ZONES.add(new Zone(p.getUuid(),a,p.getPos(),w.getTime(),0,w.getRegistryKey(),radius,pulses,0));AbilityFx.dome(w,effect.equals("aura")?p:null,p.getPos(),radius,col,1,pulses*30+10);}
            default->throw new IllegalStateException("Unimplemented class ability "+effect);
        }
    }
    /** O tranco de um golpe pesado caindo num ponto, sentido por todos perto dele na proporção do peso da habilidade. */
    static void shake(ServerWorld w,String effect,Vec3d at,double radius){float k=AbilityMath.shake(effect);if(k>0)AbilityFx.shake(w,at,radius+12,8,k);}
    static String impactSound(String effect){return com.aetheria.registry.ModSounds.blow(effect);}
    /** F2: the same effect can be two things: the mage's Crystal Prison shares the druid's roots, but it is ice and sounds like ice. */
    static String impactSound(CharacterCatalog.Ability a){return crystal(a)?"frost_shatter":impactSound(a.effect());}
    static boolean crystal(CharacterCatalog.Ability a){return a.effect().equals("roots")&&a.owner().equals("mage");}
    /** Isolated QA only: told the reach each execution measured with. */
    public static java.util.function.BiConsumer<String,Double> qaRangeListener;
    static CharacterCatalog.Ability derived(CharacterCatalog.Ability a,String effect,double range,float factor){return new CharacterCatalog.Ability(a.id(),a.owner(),a.name(),effect,a.power()*factor,a.weight(),a.cost(),a.cooldown(),range,a.branch(),a.icon(),a.description(),a.mana());}
    static void cone(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d dir,double r,float scale){
        // The swing whistles through the air; what it strikes sounds where it is struck (Impact.landed).
        com.aetheria.registry.ModSounds.play(p.getServerWorld(),p.getPos().add(dir.multiply(Math.min(2,r))).add(0,1,0),"strike_swing",SoundCategory.PLAYERS,.6F,1.1F);
        // F2: the reach is measured to the nearest point of the foe's body, as a sword meets a body: a broad creature is not
        // 'farther' for being wide. The angle is still taken to its middle.
        Vec3d eye=p.getEyePos();
        // Balance 14/12: a sweep cuts a half circle and a little more (about 190 degrees); the other blows keep their 140.
        double open=a.effect().equals("sweep")?AbilityMath.SWEEP_CONE:.35;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(eye,eye).expand(r+3),v->enemy(p,v)&&p.canSee(v)&&reachTo(eye,v)<r)){Vec3d to=e.getBoundingBox().getCenter().subtract(eye);if(to.lengthSquared()<.01||dir.dotProduct(to.normalize())>open)hit(p,e,a,scale);}
    }
    /** Distance from a point to the nearest point of a creature's body (0 inside it). */
    static double reachTo(Vec3d from,LivingEntity e){var b=e.getBoundingBox();
        return Math.sqrt(Math.pow(Math.max(0,Math.max(b.minX-from.x,from.x-b.maxX)),2)+Math.pow(Math.max(0,Math.max(b.minY-from.y,from.y-b.maxY)),2)+Math.pow(Math.max(0,Math.max(b.minZ-from.z,from.z-b.maxZ)),2));
    }
    /**
     * Heals the allies within {@code r} of {@code center}. F2: the line that counts runs from the heal itself, not from the caster:
     * a sanctuary left behind still heals an ally beside it whom the caster cannot see, and not one behind a wall from it.
     */
    static void healAllies(ServerPlayerEntity p,Vec3d center,double r,float health,boolean purify){Vec3d from=center.squaredDistanceTo(p.getPos())<.01?p.getEyePos():center.add(0,1,0);
        for(var friend:p.getServerWorld().getPlayers(v->ally(p,v)&&v.getPos().squaredDistanceTo(center)<=r*r&&(v==p||clearLine(p,from,v)))){friend.heal(health);if(purify)cleanse(friend);}
        for(var beast:allyCreatures(p,center,r))if(clearLine(p,from,beast)){beast.heal(health);if(purify)cleanse(beast);com.aetheria.util.QaCounters.bump("heal_creature");}}
    /** O ponto livre mais distante em que dá para ficar de pé ao longo do olhar, parando em paredes e na borda do mundo. */
    /**
     * Where a step through space ends: along the ground for a look within thirty degrees of level (a look a little down,
     * or the lock-on's tip, must not end the step on the floor under the feet), up a block where the ground rises, and
     * straight along the look when it points well up or down.
     */
    static Vec3d path(ServerPlayerEntity p,Vec3d dir,double r){
        var w=p.getServerWorld();Vec3d flat=new Vec3d(dir.x,0,dir.z);
        Vec3d d=Math.abs(dir.normalize().y)<.5&&flat.lengthSquared()>1e-4?flat.normalize():dir.normalize();
        Vec3d goal=p.getPos();
        for(double i=.5;i<=r;i+=.5){
            Vec3d next=goal.add(d.multiply(.5));
            if(!w.isSpaceEmpty(p,p.getBoundingBox().offset(next.subtract(p.getPos())))){
                Vec3d up=next.add(0,1.05,0);
                if(d.y>-.01&&w.isSpaceEmpty(p,p.getBoundingBox().offset(up.subtract(p.getPos()))))next=up;else break;
            }
            if(!w.getWorldBorder().contains(BlockPos.ofFloored(next)))break;
            goal=next;
        }
        // F2: a step taken looking up ends standing on whatever is below the point reached (a ledge, the floor), not hanging in the air.
        for(int k=0;k<16&&goal.y>w.getBottomY();k++){Vec3d down=goal.add(0,-.5,0);if(!w.isSpaceEmpty(p,p.getBoundingBox().offset(down.subtract(p.getPos()))))break;goal=down;}
        for(int k=0;k<5;k++){Vec3d down=goal.add(0,-.1,0);if(!w.isSpaceEmpty(p,p.getBoundingBox().offset(down.subtract(p.getPos()))))break;goal=down;}
        return goal;
    }
    static boolean teleport(ServerPlayerEntity p,Vec3d goal){var core=com.aetheria.dungeon.DungeonService.find(p.getServerWorld(),p.getBlockPos()).orElse(null);if(core!=null&&!core.permitsTeleport(p,goal))return false;p.requestTeleport(goal.x,goal.y,goal.z);return true;}
    /** Onde o olhar encontra o chão dentro do alcance, ajustado para baixo até o piso. */
    static Vec3d ground(ServerPlayerEntity p,Vec3d o,Vec3d dir,double r){var w=p.getServerWorld();
        var hit=w.raycast(new RaycastContext(o,o.add(dir.multiply(r)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));Vec3d center=hit.getPos().add(0,.15,0);if(center.distanceTo(o)>r)center=o.add(dir.multiply(r));
        var floor=w.raycast(new RaycastContext(center.add(0,1,0),center.add(0,-AimService.FLOOR_DEPTH,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));if(floor.getType()!=net.minecraft.util.hit.HitResult.Type.MISS)center=floor.getPos().add(0,.1,0);return center;}
    /** Inicia um projétil e seu modelo simulado no cliente. */
    static void launch(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d from,Vec3d velocity,float scale,int bounces){
        var w=p.getServerWorld();String e=a.effect();boolean flask=AbilityMath.isFlask(e);double speed=Math.max(.05,velocity.length());
        int life=flask?60:(int)Math.ceil(range(p,a)/speed)+1;
        int style=flask?AbilityFx.ORB_FLASK:switch(AbilityMath.orbLook(e)){case "storm"->AbilityFx.ORB_STORM;case "spear"->AbilityFx.ORB_SPEAR;case "needle"->AbilityFx.ORB_NEEDLE;
            case "windblade"->AbilityFx.ORB_WINDBLADE;case "shard"->AbilityFx.ORB_SHARD;case "ember"->AbilityFx.ORB_EMBER;default->AbilityFx.ORB_GLOW;};
        double size=e.equals("balllightning")?.55:e.equals("bigbomb")?.4:flask?.25:style==AbilityFx.ORB_NEEDLE?.18:style==AbilityFx.ORB_WINDBLADE?.7:e.equals("icelance")?.34:.26;
        int fx=AbilityFx.orb(w,from,velocity,size,color(a),style,life);
        SHOTS.add(new Shot(p.getUuid(),a,from,velocity,bounces,new HashSet<>(),w.getRegistryKey(),fx,scale,life));
    }
    private static void tick(net.minecraft.server.MinecraftServer server){
        // Copia/esvazia os lançamentos devidos antes de executar: as ações podem enfileirar acertos de combo posteriores.
        var due=new ArrayList<Cast>();for(var it=CASTS.iterator();it.hasNext();){var c=it.next();var p=player(server,c.player());if(p==null||p.getWorld().getRegistryKey()!=c.world()){it.remove();if(p!=null&&!c.echo())ClassAbilities.returnCatalyst(p,c.skill());continue;}long age=p.getServerWorld().getTime()-c.start();if(age>=c.delay()){due.add(c);it.remove();}else if(!c.echo())AimService.watch(p,c);}
        due.forEach(c->{var p=player(server,c.player());if(p!=null&&p.getWorld().getRegistryKey().equals(c.world())&&CharacterService.get(p).vocation().equals(c.skill().owner()))execute(p,c);});
        tickShots(server);tickZones(server);ClassAbilities.tick(server);ElementalAbilities.tick(server);Lineages.tick(server);
        long ticks=server.getTicks();
        // F2: a mark shows on its target: a few violet sparks over the head every half second while it lasts.
        if(ticks%10==0&&!MARKS.isEmpty())for(var e:MARKS.entrySet()){var owner=server.getPlayerManager().getPlayer(e.getValue().owner());if(owner==null)continue;
            var mw=owner.getServerWorld();if(mw.getTime()>e.getValue().expires())continue;
            if(mw.getEntity(e.getKey()) instanceof LivingEntity target&&target.isAlive()){var b=target.getBoundingBox();mw.spawnParticles(ParticleTypes.WITCH,target.getX(),b.maxY+.45,target.getZ(),5,.22,.06,.22,0);com.aetheria.util.QaCounters.bump("mark_shown");}}
        if(ticks%20==0){
            MARKS.entrySet().removeIf(e->{var owner=server.getPlayerManager().getPlayer(e.getValue().owner());return owner==null||owner.getServerWorld().getTime()>e.getValue().expires();});
            STATES.values().removeIf(m->m.isEmpty());if(STATES.size()>2048)STATES.clear();if(REACTED.size()>512)REACTED.clear();
            for(var it=BLEEDS.entrySet().iterator();it.hasNext();){var e=it.next();var p=player(server,e.getValue().owner());if(p==null){it.remove();continue;}var target=p.getServerWorld().getEntity(e.getKey());long now=p.getServerWorld().getTime();
                if(!(target instanceof LivingEntity living)||!living.isAlive()||now>e.getValue().until()){it.remove();continue;}
                if(now>=e.getValue().next()){RECURSION.add(living.getUuid());try{living.timeUntilRegen=0;living.damage(p.getDamageSources().playerAttack(p),1);}finally{RECURSION.remove(living.getUuid());}p.getServerWorld().spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.REDSTONE_BLOCK.getDefaultState()),living.getX(),living.getBodyY(.6),living.getZ(),5,.2,.3,.2,.05);e.setValue(new Bleed(e.getValue().owner(),e.getValue().until(),now+20));}}
        }
        if(ticks%40==0)for(var p:server.getPlayerManager().getPlayerList()){var profile=CharacterService.get(p);if(!profile.chosen())continue;String lineage=profile.lineage();
            if(lineage.equals("abyssal")&&p.isSubmergedInWater()&&p.getAir()<p.getMaxAir())p.setAir(Math.min(p.getMaxAir(),p.getAir()+16));
            ambient(p,lineage);}
        ClassCompanions.tick(server);
    }
    /** Um motivo discreto, na cor da linhagem, ao redor do jogador para que a ancestralidade seja lida num relance (nunca quando oculto). */
    private static void ambient(ServerPlayerEntity p,String lineage){
        if(p.isInvisible()||p.isSneaking()||p.isSpectator())return;var w=p.getServerWorld();var r=w.random;double x=p.getX()+(r.nextDouble()-.5)*.8,y=p.getY()+.4+r.nextDouble()*1.2,z=p.getZ()+(r.nextDouble()-.5)*.8;
        ParticleEffect particle=switch(lineage){case "draconic"->ParticleTypes.SMALL_FLAME;case "stoneborn"->ParticleTypes.WHITE_ASH;case "umbral"->ParticleTypes.SMOKE;case "fey"->ParticleTypes.GLOW;case "astral"->ParticleTypes.ENCHANT;case "sylvan"->ParticleTypes.SPORE_BLOSSOM_AIR;case "abyssal"->p.isTouchingWater()?ParticleTypes.BUBBLE:ParticleTypes.DRIPPING_WATER;default->null;};
        if(particle!=null)w.spawnParticles(particle,x,y,z,1,0,.02,0,0);
    }
    private static void tickShots(net.minecraft.server.MinecraftServer server){
        var nextShots=new ArrayList<Shot>();var current=new ArrayList<>(SHOTS);SHOTS.clear();
        for(var shot:current){var p=player(server,shot.player());if(p==null||p.getWorld().getRegistryKey()!=shot.world()||shot.age()>shot.life()+4)continue;var w=p.getServerWorld();var a=shot.skill();String e=a.effect();
            boolean flask=AbilityMath.isFlask(e),ball=e.equals("balllightning");Vec3d to=shot.pos().add(shot.velocity());
            var wall=w.raycast(new RaycastContext(shot.pos(),to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));Vec3d end=wall.getPos();boolean stop=false;Vec3d stopAt=end;
            if(ball){if(shot.age()%5==0)for(var t:around(p,shot.pos(),zoneRadius(p,a,3)))if(hit(p,t,a,shot.scale())>0)AbilityFx.beam(w,shot.pos(),t.getBoundingBox().getCenter(),.12,color(a),true,5);}
            // F2: the wind crescent is drawn about 2.4 m wide and lying flat, and cuts all of that width: its tips strike too.
            else{double side=e.equals("windblade")?WINDBLADE_HALF:.25,up=e.equals("windblade")?.45:.25;
                var candidates=w.getEntitiesByClass(LivingEntity.class,new Box(shot.pos(),end).expand(Math.max(.7,side+.5)),v->enemy(p,v)&&!shot.hit().contains(v.getUuid()));candidates.sort(Comparator.comparingDouble(v->v.squaredDistanceTo(shot.pos())));
                for(var t:candidates){var box=t.getBoundingBox().expand(side,up,side);var at=box.raycast(shot.pos(),end);if(at.isEmpty()&&!box.contains(shot.pos()))continue;
                    if(flask){stop=true;stopAt=at.orElse(shot.pos());break;}
                    boolean through=ElementalAbilities.pierces(e,t,w.getTime());
                    // F2: each bounce of the echoing note rings a step higher than the last.
                    if(e.equals("echonote"))Impact.tone(1+.1F*Math.min(6,shot.hit().size()),1);
                    try{hit(p,t,a,AbilityMath.shotScale(e)*shot.scale());}finally{Impact.plain();}shot.hit().add(t.getUuid());
                    if(e.equals("firebolt")||a.branch()>=0&&CharacterService.summary(p).count("mastery",a.branch())>0&&a.owner().equals("mage"))for(var other:targets(p,t.getPos(),1.8))if(other!=t)hit(p,other,a,.35F*shot.scale());
                    if(e.equals("harpoon")&&!boss(t)){t.setVelocity(p.getPos().subtract(t.getPos()).normalize().multiply(Math.min(1.6,.25+t.distanceTo(p)*.11)).add(0,.3,0));t.velocityModified=true;AbilityFx.beam(w,p.getEyePos().add(0,-.3,0),t.getBoundingBox().getCenter(),.06,0xC9C2B0,false,10);ClassAbilities.reel(p,t,30);}
                    if(e.equals("echonote")){int max=5+(augmented(p,a,AbilityMath.Augment.TARGETED)?2:0);var hitSoFar=shot.hit();var next=around(p,t.getBoundingBox().getCenter(),7).stream().filter(v->!hitSoFar.contains(v.getUuid())).min(Comparator.comparingDouble(v->v.squaredDistanceTo(t))).orElse(null);
                        if(next!=null&&hitSoFar.size()<max){Vec3d from=t.getBoundingBox().getCenter();Vec3d goal=next.getBoundingBox().getCenter();
                            // F2: the note leaps to where the next foe will be when it arrives (it flies a block a tick), not where it stood.
                            goal=goal.add(next.getVelocity().multiply(1,0,1).multiply(goal.distanceTo(from)));Vec3d v=goal.subtract(from).normalize();int fx=AbilityFx.orb(w,from,v,.24,color(a),AbilityFx.ORB_GLOW,12);nextShots.add(new Shot(shot.player(),a,from,v,0,hitSoFar,shot.world(),fx,shot.scale()*.9F,12));}}
                    if(!through||shot.hit().size()>=AbilityMath.pierceLimit(e)){stop=true;stopAt=t.getBoundingBox().getCenter();break;}}}
            double segment=shot.pos().distanceTo(end);
            if(!flask&&!ball)for(double dd=0;dd<segment;dd+=.9)particles(w,shot.pos().add(shot.velocity().normalize().multiply(dd)),a,1,.015);
            boolean alive=!stop&&wall.getType()==net.minecraft.util.hit.HitResult.Type.MISS&&(flask?shot.age()<shot.life():shot.age()*shot.velocity().length()<range(p,a));
            if(alive)nextShots.add(new Shot(shot.player(),a,to,flask?shot.velocity().add(0,-AbilityMath.FLASK_GRAVITY,0):shot.velocity(),shot.age()+1,shot.hit(),shot.world(),shot.fx(),shot.scale(),shot.life()));
            else{Vec3d at=stop?stopAt:end;AbilityFx.end(w,shot.fx(),at,flask?.5:ball?1:.6,color(a));
                // F2: the storm sphere's end is felt, as its shake was always meant to be, out to the caster who sent it its whole range away.
                if(ball)shake(w,e,at,Math.max(zoneRadius(p,a,3),range(p,a)));
                if(flask)ClassAbilities.shatter(p,a,at.add(shot.velocity().normalize().multiply(-.2)),shot.scale());
                else if(!e.equals("echonote")||shot.hit().isEmpty())particles(w,at,a,5,.1);
                if(!flask&&!ball&&shot.hit().isEmpty())endSound(w,at,e,wall);
                // F2: the fire orb bursts where it strikes a wall or the ground too, as it does on a foe: those beside it take the splash.
                if(e.equals("firebolt")&&!stop&&shot.hit().isEmpty()&&wall.getType()==net.minecraft.util.hit.HitResult.Type.BLOCK){for(var other:targets(p,at,1.8))hit(p,other,a,.35F*shot.scale());AbilityFx.burst(w,at,.9,color(a));}}
        }SHOTS.addAll(nextShots);
    }
    /**
     * F2: a shot that ends without touching anyone is heard where it stops, not only seen as dust: against a wall, the
     * thud of an arrow or the knock of the block it struck; at the end of its reach, a spell fizzles out (an arrow just
     * falls away, silent). Named "shot_wall" and "shot_fizzle" to the QA listener.
     */
    static void endSound(net.minecraft.server.world.ServerWorld w,Vec3d at,String effect,net.minecraft.util.hit.BlockHitResult wall){
        boolean onWall=wall.getType()==net.minecraft.util.hit.HitResult.Type.BLOCK,arrow=Set.of("arrow","pierce","volley","harpoon").contains(effect);
        if(!onWall&&arrow)return;
        if(com.aetheria.registry.ModSounds.qaListener!=null)com.aetheria.registry.ModSounds.qaListener.accept(onWall?"shot_wall":"shot_fizzle",at);
        var sound=onWall?arrow?net.minecraft.sound.SoundEvents.ENTITY_ARROW_HIT:w.getBlockState(wall.getBlockPos()).getSoundGroup().getHitSound():net.minecraft.sound.SoundEvents.BLOCK_FIRE_EXTINGUISH;
        w.playSound(null,at.x,at.y,at.z,sound,SoundCategory.PLAYERS,onWall?arrow?.7F:.9F:.25F,onWall?arrow?1.2F:.8F:1.4F+w.random.nextFloat()*.2F);
    }
    /** The bursts raised around their caster, which keep to the caster until they go off. */
    static final int TRAP_ARM=10;
    static final Set<String> CASTER_CENTRED=Set.of("wave","holywave","nova","harvest","roots","curseburst","runeburst");
    private static void tickZones(net.minecraft.server.MinecraftServer server){
        var nextZones=new ArrayList<Zone>();for(var z0:ZONES){var p=player(server,z0.player());if(p==null||p.getWorld().getRegistryKey()!=z0.world())continue;var w=p.getServerWorld();
            // F2: a burst raised around its caster goes off around the caster, wherever the second's wait has carried them (within 8 blocks), not on the spot left behind.
            var z=CASTER_CENTRED.contains(z0.skill().effect())&&!AbilityMath.isRingWave(z0.skill().effect())&&p.getPos().squaredDistanceTo(z0.center())<64?new Zone(z0.player(),z0.skill(),p.getPos(),z0.start(),z0.pulses(),z0.world(),z0.radius(),z0.maxPulses(),z0.fx()):z0;long age=w.getTime()-z.start();String kind=z.skill().effect();boolean trap=kind.equals("trap")||kind.equals("runetrap");double radius=z.radius();
            int interval=kind.equals("turret")?22:kind.equals("ward")||kind.equals("aura")?30:20;int pulses=z.pulses();boolean done=false;
            // A sprung trap and the meteor's landing are blows; every other pulse is a tick of something already there.
            Impact.pulsing=!trap&&!(kind.equals("meteor")&&pulses==0);
            // A sprung trap is heard once, as its blow lands on whoever it caught (Impact.landed): no second snap at its centre (F2).
            // F2: a trap arms half a second after it is laid, so it is not spent the very instant it lands on someone already there.
            if(trap){var found=age<TRAP_ARM?List.<LivingEntity>of():around(p,z.center(),radius);if(found.stream().anyMatch(e->foe(p,e))){found.stream().filter(e->foe(p,e)).forEach(e->hit(p,e,z.skill(),1));AbilityFx.end(w,z.fx(),z.center(),radius,color(z.skill()));AbilityFx.burst(w,z.center().add(0,.4,0),radius*.7,color(z.skill()));done=true;}if(age>200){AbilityFx.end(w,z.fx(),z.center(),.5,color(z.skill()));done=true;}}
            // F2: broken off (a step, a blow), the meditation's aura goes with it instead of glowing on for the full three seconds.
            else if(kind.equals("meditate")){if(age>60)done=true;else if(p.getPos().squaredDistanceTo(z.center())>.7||freshlyHurt(p,age)){done=true;AbilityFx.end(w,z.fx(),p.getPos().add(0,1,0),.6,color(z.skill()));com.aetheria.util.QaCounters.bump("meditate_broken");}else if(age%15==0){var resource=ResourcesAttachment.get(p);ResourcesAttachment.set(p,new PlayerResources(Math.min(ResourceService.maxVigor(p),resource.vigor()+6),Math.min(ResourceService.maxMana(p),resource.mana()+5),resource.lastUseTick()));p.heal(.5F);
                // F2: each breath that restores is heard and seen, softly.
                w.spawnParticles(net.minecraft.particle.ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1.2,p.getZ(),5,.35,.4,.35,0);com.aetheria.registry.ModSounds.play(w,p.getPos().add(0,1,0),"heal_sparkle",SoundCategory.PLAYERS,.3F,1.25F);}}
            // F2: a wave strikes each foe as its ring reaches them, from the centre outward, instead of everyone at once a second later.
            else if(AbilityMath.isRingWave(kind)){var a=z.skill();var key=z.player()+"@"+z.start();var struck=WAVE_STRUCK.computeIfAbsent(key,k->new HashSet<>());
                if(age==1){com.aetheria.registry.ModSounds.play(w,z.center(),impactSound(kind),SoundCategory.PLAYERS,.6F,1);shake(w,kind,z.center(),radius);}
                double front=radius*AbilityMath.ringReach(age);
                for(var e:around(p,z.center(),Math.min(radius,front+.6)))if(struck.add(e.getUuid())){hit(p,e,a,1);com.aetheria.util.QaCounters.bump("wave_struck");/* Balance 14/12: the monk's wave unbalances (Slowness II, 2 s), so it is no copy of the Titan's Tremor. */if(kind.equals("wave")&&a.owner().equals("monk")){status(p,a,e,StatusEffects.SLOWNESS,40,1);com.aetheria.util.QaCounters.bump("monk_wave_slow");}if(kind.equals("holywave"))e.takeKnockback(AbilityMath.HOLYWAVE_PUSH,z.center().x-e.getX(),z.center().z-e.getZ());
                    if(DEBUG_WAVE)com.aetheria.Aetheria.LOGGER.info("[ClassQA] WAVEHIT {} age={} dist={}",kind,age,String.format(java.util.Locale.ROOT,"%.2f",e.getPos().distanceTo(z.center())));}
                if(age>=AbilityMath.RING_TICKS){done=true;WAVE_STRUCK.remove(key);}}
            // F2: the Field Workshop stays where it was set down; besides its dome, its centre now shows a short beam and
            // smithing-table chips every half second, so whoever walked away can find their way back into the healing.
            else if(kind.equals("ward")&&age%10==5){Vec3d at=z.center();w.spawnParticles(ParticleTypes.END_ROD,at.x,at.y+.6,at.z,6,.05,.7,.05,.005);
                w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.SMITHING_TABLE.getDefaultState()),at.x,at.y+.3,at.z,5,.2,.1,.2,0);com.aetheria.util.QaCounters.bump("workshop_marker");}
            // F2: the roots and the Crystal Prison close a second after they are cast; their edge now shows during that second,
            // three times, so whoever is caught sees how far to run before it shuts.
            else if(kind.equals("roots")&&pulses==0&&age>0&&age<interval&&age%5==0){AbilityFx.ring(w,z.center().add(0,.05,0),radius,color(z.skill()),12);
                if(crystal(z.skill()))w.spawnParticles(ParticleTypes.SNOWFLAKE,z.center().x,z.center().y+.3,z.center().z,6,radius*.7,.1,radius*.7,0);com.aetheria.util.QaCounters.bump("roots_warning");}
            else if(age>=interval&&age%interval==0){
                var a=z.skill();int col=color(a);
                // F2: the sentry shoots the foe nearest to it, where it will be when the bolt arrives, and only a shot fired is spent (and heard).
                if(kind.equals("turret")){Vec3d from=z.center().add(0,.9,0);var e=around(p,z.center(),8).stream().min(Comparator.comparingDouble(v->v.squaredDistanceTo(z.center()))).orElse(null);
                    if(e==null){if(age+interval>=240)AbilityFx.end(w,z.fx(),from,.6,col);else nextZones.add(new Zone(z.player(),a,z.center(),z.start(),pulses,z.world(),z.radius(),z.maxPulses(),z.fx()));continue;}
                    double lead=Math.min(20,e.getEyePos().distanceTo(from));Vec3d aim=e.getEyePos().add(e.getVelocity().multiply(lead));
                    launch(p,derived(a,"sparkbolt",12,1),from,aim.subtract(from).normalize(),1,0);com.aetheria.util.QaCounters.bump("turret_shot");
                    if(pulses+1>=z.maxPulses())AbilityFx.end(w,z.fx(),from,.6,col);}
                // A ward stays where it was raised; an aura walks with its caster.
                else if(kind.equals("ward")||kind.equals("aura")){boolean bless=augmented(p,a,AbilityMath.Augment.HEAL);Vec3d at=kind.equals("aura")?p.getPos():z.center();healAllies(p,at,radius,AbilityMath.wardHeal(power(p,a))*(bless?AbilityMath.HEAL_BONUS:1),bless);for(var friend:allies(p,at,radius))friend.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,45,0));AbilityFx.ring(w,at.add(0,.05,0),radius,col,14);}
                else if(kind.equals("meteor")){boolean impact=pulses==0;for(var e:around(p,z.center(),radius)){hit(p,e,a,impact?1:.3F);e.setOnFireFor(2);}
                    if(impact){AbilityFx.burst(w,z.center().add(0,.5,0),radius,col);AbilityFx.ring(w,z.center().add(0,.05,0),radius*1.3,col,16);AbilityFx.sigil(w,null,z.center(),radius*.8,col,4,44);}
                    w.spawnParticles(ParticleTypes.FLAME,z.center().x,z.center().y+.2,z.center().z,impact?30:8,radius*.4,.1,radius*.4,.03);}
                else{for(var e:around(p,z.center(),radius)){hit(p,e,a,Set.of("thorns","poisoncloud").contains(kind)?AbilityMath.FIELD_PULSE:1);if(kind.equals("holywave"))e.takeKnockback(AbilityMath.HOLYWAVE_PUSH,z.center().x-e.getX(),z.center().z-e.getZ());}
                    if(Set.of("nova","harvest","curseburst").contains(kind)){AbilityFx.burst(w,z.center().add(0,1,0),radius*.6,col);AbilityFx.ring(w,z.center().add(0,.05,0),radius,col,14);}
                    else if(kind.equals("thorns")||kind.equals("poisoncloud"))AbilityFx.ring(w,z.center().add(0,.05,0),radius,col,10);}
                com.aetheria.registry.ModSounds.play(w,z.center(),impactSound(a),SoundCategory.PLAYERS,.6F,1);if(crystal(a)){w.spawnParticles(ParticleTypes.SNOWFLAKE,z.center().x,z.center().y+.6,z.center().z,40,radius*.4,.4,radius*.4,.02);w.spawnParticles(ParticleTypes.ITEM_SNOWBALL,z.center().x,z.center().y+.3,z.center().z,24,radius*.35,.2,radius*.35,.05);com.aetheria.util.QaCounters.bump("crystal_burst");}if(!kind.equals("meteor")||pulses==0)shake(w,kind,z.center(),radius);
                pulses++;done=pulses>=z.maxPulses();
            }
            if(!done&&age<240)nextZones.add(new Zone(z.player(),z.skill(),z.center(),z.start(),pulses,z.world(),z.radius(),z.maxPulses(),z.fx()));
        }Impact.pulsing=false;ZONES.clear();ZONES.addAll(nextZones);
    }
    public static void cancelActions(ServerPlayerEntity p){UUID id=p.getUuid();AimService.forget(id);CASTS.removeIf(c->c.player().equals(id));SHOTS.removeIf(c->c.player().equals(id));ZONES.removeIf(c->c.player().equals(id));ClassAbilities.cancel(id);ElementalAbilities.cancel(p);com.aetheria.util.HazardZones.forget(id);ClassCompanions.dismiss(p);}
    public static void init(){
        ClassCompanions.init();ElementalAbilities.init();ServerTickEvents.END_SERVER_TICK.register(ClassCombat::tick);
        // Mobs weigh the bolts of spells by the same rule as a thrown rock or an arrow (MobSense.dodge).
        com.aetheria.util.MobSense.shots=(world,box)->{
            if(SHOTS.isEmpty())return List.of();
            var out=new ArrayList<com.aetheria.util.MobSense.Flying>();
            for(var s:SHOTS)if(s.world()==world.getRegistryKey()&&box.contains(s.pos()))out.add(new com.aetheria.util.MobSense.Flying(s.fx(),s.pos(),s.velocity()));
            return out;
        };
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,taken,blocked)->{
            if(taken<=0)return;ClassAbilities.damaged(victim,taken);if(RECURSION.contains(victim.getUuid()))return;
            ElementalAbilities.damaged(victim,source,taken);
            if(source.getAttacker() instanceof ServerPlayerEntity striker&&striker!=victim){CombatFeed.weapon(striker,victim,taken);Lineages.weapon(striker,victim);}
            if(victim instanceof ServerPlayerEntity p){long now=p.getServerWorld().getTime();COMBAT.put(p.getUuid(),now);
                // F2: the riposte answers a blow struck in reach, not an arrow or a bolt; a shot taken while guarding says so once, and the guard holds.
                if(COUNTER.getOrDefault(p.getUuid(),0L)>now&&source.getAttacker() instanceof LivingEntity e&&enemy(p,e)&&source.getSource()!=e&&COUNTER_TOLD.add(p.getUuid())){
                    p.sendMessage(Text.translatable("message.aetheria.ability.counter_melee_only"),true);com.aetheria.util.QaCounters.bump("counter_shot_told");}
                if(COUNTER.getOrDefault(p.getUuid(),0L)>now&&source.getAttacker() instanceof LivingEntity e&&enemy(p,e)&&source.getSource()==e&&p.squaredDistanceTo(e)<25&&p.canSee(e)){COUNTER.remove(p.getUuid());RECURSION.add(e.getUuid());try{e.damage(p.getDamageSources().playerAttack(p),Math.min(20,COUNTER_POWER.getOrDefault(p.getUuid(),6F)));}finally{RECURSION.remove(e.getUuid());}
                    if(!boss(e))e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,20,3));state(e,ComboRules.State.STAGGER,now);var vocation=CharacterService.vocation(p);int col=vocation==null?0xFFFFFF:vocation.color();AbilityFx.slash(p.getServerWorld(),p,e.getPos().subtract(p.getPos()).normalize(),2.6,col,AbilityFx.SWEEP_LEFT,7);AbilityFx.burst(p.getServerWorld(),e.getBoundingBox().getCenter(),1,col);com.aetheria.registry.ModSounds.play(p.getServerWorld(),e.getPos(),"stun_crash",SoundCategory.PLAYERS,.8F,1);}
                var sum=CharacterService.summary(p);double bastion=sum.general("g_bastion");
                if(bastion>0&&p.getHealth()<p.getMaxHealth()*.3F&&now>=BASTION.getOrDefault(p.getUuid(),0L)){BASTION.put(p.getUuid(),now+2400);absorb(p,(float)bastion);AbilityFx.dome(p.getServerWorld(),p,p.getPos(),1.3,0xE8C46A,0,40);}
            }
        });
        // A caster who dies drops what was still to come: the blasts it left on the ground fizzle out where they lay (F2).
        ServerLivingEntityEvents.AFTER_DEATH.register((victim,source)->{if(victim instanceof ServerPlayerEntity dead)cancelActions(dead);});
        ServerLivingEntityEvents.AFTER_DEATH.register((victim,source)->{
            if(!(source.getAttacker() instanceof ServerPlayerEntity p)||!enemy(p,victim)&&!(victim instanceof HostileEntity))return;var profile=CharacterService.get(p);if(!profile.chosen())return;long now=p.getServerWorld().getTime();
            if(profile.lineage().equals("beastkin")&&now>=PREY.getOrDefault(p.getUuid(),0L)){PREY.put(p.getUuid(),now+60);p.heal(2);var r=ResourcesAttachment.get(p);ResourcesAttachment.set(p,r.withVigor(r.vigor()+10,ResourceService.maxVigor(p)));}
            double feast=CharacterService.summary(p).general("g_kill");if(feast>0&&RECURSION.contains(victim.getUuid()))p.heal((float)feast);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{UUID id=handler.player.getUuid();AimService.forget(id);Impact.forget(id);CASTS.removeIf(c->c.player().equals(id));SHOTS.removeIf(c->c.player().equals(id));ZONES.removeIf(c->c.player().equals(id));ClassAbilities.cancel(id);ElementalAbilities.cancel(id);Lineages.forget(id);for(var m:List.of(COMBAT,RECOVERY,COUNTER,FURY,SUSTAIN,AMBUSH,BASTION,PREY))m.remove(id);COUNTER_POWER.remove(id);RUNES.remove(id);});
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{Impact.clear();REACTED.clear();REACTED_TICK.clear();CASTS.clear();SHOTS.clear();ZONES.clear();MARKS.clear();STATES.clear();BLEEDS.clear();RUNES.clear();COUNTER_POWER.clear();COUNTER_TOLD.clear();for(var m:List.of(COMBAT,RECOVERY,COUNTER,FURY,SUSTAIN,AMBUSH,BASTION,PREY))m.clear();DEBUG_EXECUTIONS.clear();DEBUG_STARTS.clear();ClassAbilities.clear();ElementalAbilities.clear();Lineages.clear();});
    }
    private ClassCombat(){}
}
