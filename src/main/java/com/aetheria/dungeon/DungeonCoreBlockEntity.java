package com.aetheria.dungeon;

import com.aetheria.entity.ModEntities;
import com.aetheria.entity.RootWardenEntity;
import com.aetheria.quests.QuestService;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import com.aetheria.worldcontent.WorldContent;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import java.util.*;

public final class DungeonCoreBlockEntity extends BlockEntity {
    /** F10: the archive's runes, local to the altar (sun, moon, leaf, star) and the spot the echo sounds from. */
    private static final int[][] RUNES = {{-31,0,-2},{-26,0,-2},{-21,0,-2},{-16,0,-2}};
    private com.aetheria.puzzle.EchoSequence echo;
    private int echoFailures, playing = -1;
    private boolean echoSign;
    private final List<UUID> trialMobs = new ArrayList<>();
    private int wave, waveDelay, anchorMask, emptyTicks;
    private long nextBossTime;
    private boolean running, registered, entrancePrepared;
    private UUID bossId;
    public DungeonCoreBlockEntity(BlockPos pos, BlockState state) { super(WorldContent.CORE_TYPE, pos, state); }

    public BlockPos at(int x, int y, int z) {
        Direction facing = getCachedState().get(DungeonCoreBlock.FACING);
        return switch (facing) {
            case EAST -> pos.add(-z, y, x); case SOUTH -> pos.add(-x, y, -z);
            case WEST -> pos.add(z, y, -x); default -> pos.add(x, y, z);
        };
    }
    public Vec3d local(Vec3d point) {
        Vec3d d = point.subtract(Vec3d.ofCenter(pos));
        return switch (getCachedState().get(DungeonCoreBlock.FACING)) {
            case EAST -> new Vec3d(d.z, d.y, -d.x); case SOUTH -> new Vec3d(-d.x, d.y, -d.z);
            case WEST -> new Vec3d(-d.z, d.y, d.x); default -> d;
        };
    }
    public boolean contains(BlockPos point) {
        Vec3d p = local(Vec3d.ofCenter(point));
        return Math.abs(p.x) <= 39 && p.z >= -22 && p.z <= 56 && p.y >= -2 && p.y <= 18;
    }
    private boolean room(ServerPlayerEntity player, int type) {
        Vec3d p = local(player.getPos());
        if (p.y < -1 || p.y > 15) return false;
        return switch (type) {
            case 0 -> p.x >= -35.5 && p.x <= -14.5 && p.z >= -8.5 && p.z <= 10.5;
            case 1 -> com.aetheria.util.DungeonGeometry.waves(p.x,p.y,p.z);
            default -> com.aetheria.util.DungeonGeometry.arena(p.x,p.y,p.z);
        };
    }
    public boolean locks(ServerPlayerEntity player) { return running && room(player, 1) || bossId != null && room(player, 2); }
    public boolean permitsTeleport(ServerPlayerEntity player, Vec3d destination) {
        Vec3d point=local(destination);
        if (running && room(player,1)) return com.aetheria.util.DungeonGeometry.waves(point.x,point.y,point.z);
        if (bossId!=null && room(player,2)) return com.aetheria.util.DungeonGeometry.arena(point.x,point.y,point.z);
        return true;
    }
    private List<ServerPlayerEntity> players(int type) {
        return ((ServerWorld) Objects.requireNonNull(world)).getPlayers(p -> p.isAlive() && !p.isSpectator() && room(p, type));
    }
    public void interact(ServerPlayerEntity player, int rune, BlockPos clicked) {
        if (!(world instanceof ServerWorld level)) return;
        if (rune < 4 && room(player, 0)) {
            // F10: the archive echoes a hidden order of the runes' notes; crouch and touch a rune to hear it again.
            var e = echo(level);
            if (player.isSneaking()) { if (playing < 0) { e.reset(); playing = 0; } return; }
            if (playing >= 0) return;
            var result = e.press(rune, level.getTime());
            level.playSound(null, clicked, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.BLOCKS, 1, com.aetheria.puzzle.EchoSequence.pitch(rune));
            if (result == com.aetheria.puzzle.EchoSequence.Result.SOLVED) {
                level.spawnParticles(ParticleTypes.ENCHANT, clicked.getX()+.5, clicked.getY()+1.2, clicked.getZ()+.5, 40, .6, .8, .6, .2);
                for (var member : players(0)) {
                    EchoWorldState.get(level).grant(pos, member.getUuid(), "puzzle");
                    member.sendMessage(Text.translatable("dungeon.aetheria.puzzle_complete"), false);
                    com.aetheria.registry.ModSounds.song(member, "puzzle");
                }
            } else if (result == com.aetheria.puzzle.EchoSequence.Result.PROGRESS) {
                level.spawnParticles(ParticleTypes.ENCHANT, clicked.getX()+.5, clicked.getY()+1.2, clicked.getZ()+.5, 18, .3, .5, .3, .1);
                player.sendMessage(Text.translatable("dungeon.aetheria.rune_progress", e.step(), e.length()), true);
            } else {
                level.playSound(null, clicked, SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.BLOCKS, 1, .5F);
                player.sendMessage(Text.translatable(e.failures() >= com.aetheria.puzzle.EchoSequence.HINT_AFTER ? "dungeon.aetheria.rune_wrong_hint" : "dungeon.aetheria.rune_wrong"), true);
            }
            echoFailures = e.failures(); markDirty();
        } else if (rune == 4 && room(player, 1)) {
            if (!running) { running = true; wave = 0; waveDelay = 40; trialMobs.clear(); seal(true); markDirty(); }
        } else if (rune == 5 && bossId != null && room(player, 2)) {
            for (int i = 0; i < 3; i++) {
                BlockPos anchor = anchor(i);
                if (clicked.equals(anchor) && (anchorMask & (1 << i)) != 0) {
                    anchorMask &= ~(1 << i);
                    level.spawnParticles(ParticleTypes.COMPOSTER, clicked.getX()+.5, clicked.getY()+1, clicked.getZ()+.5, 32, .5, 1, .5, .1);
                    level.playSound(null, clicked, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.BLOCKS, 1, 1.3F);
                    player.sendMessage(Text.translatable("dungeon.aetheria.anchors", Integer.bitCount(anchorMask)), true);
                    if (anchorMask == 0) boss().ifPresent(RootWardenEntity::breakShield);
                }
            }
        } else if (rune == 6 && bossId == null && room(player, 2)) {
            teleport(player, at(0, 0, 0));
        }
    }
    public boolean openBoss(ServerPlayerEntity player) {
        if (!(world instanceof ServerWorld level)) return false;
        EchoWorldState saved = EchoWorldState.get(level);
        if (!saved.has(pos, player.getUuid(), "puzzle") || !saved.has(pos, player.getUuid(), "waves")) {
            player.sendMessage(Text.translatable("dungeon.aetheria.boss_locked"), false); return false;
        }
        if (boss().isEmpty()) {
            if (level.getTime() < nextBossTime) {
                player.sendMessage(Text.translatable("dungeon.aetheria.boss_rest", (nextBossTime-level.getTime()+1199)/1200), true); return false;
            }
            RootWardenEntity boss = ModEntities.ROOT_WARDEN.create(level);
            if (boss == null) return false;
            boss.bindArena(pos, at(0, 0, 44));
            BlockPos spawn = at(0, 0, 46);
            boss.refreshPositionAndAngles(spawn.getX()+.5, spawn.getY(), spawn.getZ()+.5, 180, 0);
            if (!level.spawnEntity(boss)) return false;
            bossId = boss.getUuid(); anchorMask = 7; emptyTicks = 0; markDirty();
        }
        teleport(player, at(0, 0, 35));
        return true;
    }
    private void teleport(ServerPlayerEntity player, BlockPos to) {
        player.teleport((ServerWorld) Objects.requireNonNull(world), to.getX()+.5, to.getY()+.05, to.getZ()+.5, Set.of(), player.getYaw(), player.getPitch());
    }
    public Optional<RootWardenEntity> boss() {
        if (bossId == null || !(world instanceof ServerWorld level)) return Optional.empty();
        Entity entity = level.getEntity(bossId);
        return entity instanceof RootWardenEntity boss && boss.isAlive() ? Optional.of(boss) : Optional.empty();
    }
    public boolean ownsBoss(UUID id) { return id.equals(bossId); }
    public void activateAnchors() { anchorMask = 7; markDirty(); }
    private com.aetheria.puzzle.EchoSequence echo(ServerWorld level) {
        if (echo == null) { echo = new com.aetheria.puzzle.EchoSequence(4, level.getSeed() ^ pos.asLong() * 0x9E3779B97F4A7C15L); echo.restore(echoFailures); }
        return echo;
    }
    /** One note of the echo every half second, from the middle of the room (the pitch alone tells which rune). */
    private void playEcho(ServerWorld level) {
        if (playing < 0) return;
        var e = echo(level);
        if (playing >= e.length()) { playing = -1; return; }
        BlockPos middle = at(-24, 2, 2); int note = e.noteAt(playing);
        level.playSound(null, middle, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.BLOCKS, 1.4F, com.aetheria.puzzle.EchoSequence.pitch(note));
        level.spawnParticles(ParticleTypes.NOTE, middle.getX()+.5, middle.getY()+.5, middle.getZ()+.5, 1, 0, 0, 0, 0);
        int hint = e.hint(playing);
        if (hint >= 0) { BlockPos r = at(RUNES[hint][0], RUNES[hint][1], RUNES[hint][2]); level.spawnParticles(ParticleTypes.GLOW, r.getX()+.5, r.getY()+1.4, r.getZ()+.5, 10, .25, .3, .25, 0); }
        playing++;
    }
    /** The archive's sign once gave the answer; it now tells how to listen. Rewritten once per altar, old worlds too. */
    private void writeEchoSign(ServerWorld level) {
        BlockPos at = at(-35, 1, 0);
        if (!level.isChunkLoaded(at)) return;
        if (level.getBlockEntity(at) instanceof net.minecraft.block.entity.SignBlockEntity sign) {
            var text = new net.minecraft.block.entity.SignText();
            for (int i = 0; i < 4; i++) text = text.withMessage(i, Text.translatable("dungeon.aetheria.echo_sign." + (i + 1)));
            sign.setText(text.withColor(net.minecraft.util.DyeColor.GREEN), true);
            level.updateListeners(at, sign.getCachedState(), sign.getCachedState(), 3);
        }
        echoSign = true; markDirty();
    }
    public BlockPos anchor(int index) { return switch (index) { case 0 -> at(-11, 0, 42); case 1 -> at(11, 0, 42); default -> at(0, 0, 53); }; }
    public void victory() {
        if (!(world instanceof ServerWorld level)) return;
        EchoWorldState saved = EchoWorldState.get(level);
        for (var player : players(2)) {
            if (!saved.has(pos, player.getUuid(), "reward")) {
                saved.grant(pos, player.getUuid(), "reward");
                ItemStack loot = new ItemStack(WorldContent.ANCIENT_HEART);
                if (!player.giveItemStack(loot)) player.dropItem(loot, false);
                StatsService.set(player, StatsAttachment.get(player).gainXp(500));
                player.sendMessage(Text.translatable("dungeon.aetheria.victory"), false);
            }
        }
        bossId = null; anchorMask = 0; nextBossTime = level.getTime()+24000; markDirty();
    }
    private void seal(boolean closed) {
        if (world == null) return;
        for (int z = -1; z <= 3; z++) for (int y = 0; y < 4; y++)
            world.setBlockState(at(14, y, z), closed ? Blocks.BARRIER.getDefaultState() : Blocks.AIR.getDefaultState(), 3);
        if (world instanceof ServerWorld level) {
            BlockPos gate = at(14, 1, 1);
            level.playSound(null, gate, closed ? SoundEvents.BLOCK_IRON_DOOR_CLOSE : SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
                    SoundCategory.BLOCKS, 1.0F, closed ? 0.65F : 1.2F);
            Text msg = Text.translatable(closed ? "dungeon.aetheria.room_sealed" : "dungeon.aetheria.room_unsealed")
                    .formatted(closed ? net.minecraft.util.Formatting.GOLD : net.minecraft.util.Formatting.GREEN);
            for (var player : players(1)) player.sendMessage(msg, false);
        }
    }
    private void fail() {
        if (world instanceof ServerWorld level) for (UUID id : trialMobs) { Entity e = level.getEntity(id); if (e != null) e.discard(); }
        running = false; trialMobs.clear(); wave = 0; seal(false); markDirty();
    }
    private void spawnWave(ServerWorld level) {
        int count = 3 + wave * 2;
        for (int i = 0; i < count; i++) {
            EntityType<?> type = wave == 2 && i == 0 ? com.aetheria.wildlife.CreatureCatalog.TYPES.get("lantern_wraith") : i % 3 == 0 ? com.aetheria.wildlife.CreatureCatalog.TYPES.get("root_scuttler") : ModEntities.ROOT_STALKER;
            Entity entity = type.create(level);
            if (entity == null) continue;
            BlockPos target = at(21 + (i % 3)*4, 0, -5 + (i / 3)*5);
            entity.refreshPositionAndAngles(target.getX()+.5, target.getY(), target.getZ()+.5, 0, 0);
            entity.addCommandTag("aetheria_dungeon_trial");
            if (entity instanceof net.minecraft.entity.mob.MobEntity mob) { mob.setPersistent(); mob.setPositionTarget(at(25,0,1), 8); }
            if (level.spawnEntity(entity)) trialMobs.add(entity.getUuid());
        }
        if (trialMobs.isEmpty()) fail();
    }
    private void update(ServerWorld level) {
        if (!registered) {
            EchoWorldState saved = EchoWorldState.get(level);
            if (saved.cores.add(pos.asLong())) saved.markDirty();
            registered = true;
            if (running) fail();
        }
        if (!echoSign) writeEchoSign(level);
        playEcho(level);
        if (!running && level.getTime()%100==0) {
            for (Entity entity : level.getEntitiesByClass(Entity.class, new Box(pos).expand(60,20,60),
                    e -> e.getCommandTags().contains("aetheria_dungeon_trial") && contains(e.getBlockPos()))) entity.discard();
        }
        if (running) {
            List<ServerPlayerEntity> members = players(1);
            if (members.isEmpty()) { fail(); return; }
            trialMobs.removeIf(id -> { Entity e = level.getEntity(id); return e == null || !e.isAlive(); });
            if(level.getTime()%40==0) for (var player : members) player.sendMessage(Text.translatable("dungeon.aetheria.wave", Math.min(wave+1,3), 3, trialMobs.size()), true);
            if (trialMobs.isEmpty()) {
                if (waveDelay > 0) { waveDelay -= 10; if (waveDelay <= 0) spawnWave(level); }
                else if (++wave >= 3) {
                    for (var player : members) {
                        boolean first=!EchoWorldState.get(level).has(pos,player.getUuid(),"waves");
                        EchoWorldState.get(level).grant(pos, player.getUuid(), "waves");
                        QuestService.onTrialComplete(player, "forest_waves");
                        var trials=com.aetheria.trial.TrialDataAttachment.get(player);
                        if(!trials.isCompleted("forest_waves"))com.aetheria.trial.TrialDataAttachment.set(player,trials.withStart("forest_waves").finish(true));
                        if(first) StatsService.set(player, StatsAttachment.get(player).gainXp(80));
                        player.sendMessage(Text.translatable("dungeon.aetheria.waves_complete"), false);
                    }
                    running = false; seal(false); markDirty();
                } else waveDelay = 40;
            }
        }
        if (bossId != null) {
            if (boss().isEmpty()) {
                emptyTicks+=10;
                if(emptyTicks>=600){bossId=null;anchorMask=0;markDirty();}
            }
            else if (players(2).isEmpty()) {
                emptyTicks += 10;
                if (emptyTicks >= 600) { boss().ifPresent(Entity::discard); bossId = null; anchorMask = 0; markDirty(); }
            } else emptyTicks = 0;
            for (int i = 0; i < 3; i++) if ((anchorMask & (1 << i)) != 0) {
                BlockPos a = anchor(i);
                level.spawnParticles(ParticleTypes.HAPPY_VILLAGER, a.getX()+.5, a.getY()+1.3, a.getZ()+.5, 3, .4, .4, .4, 0);
            }
        }
    }
    public int clearEntrance(){
        if(!(world instanceof ServerWorld level))return 0;int cleared=0;boolean ready=true;
        for(int z=-28;z<=-18;z++)for(int x=-2;x<=2;x++)for(int y=18;y<=23;y++){
            var at=at(x,y,z);if(!level.isChunkLoaded(at)){ready=false;continue;}var state=level.getBlockState(at);
            if(state.isIn(net.minecraft.registry.tag.BlockTags.LOGS)||state.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||(state.isReplaceable()&&state.getFluidState().isEmpty())){
                if(!state.isAir()){level.setBlockState(at,Blocks.AIR.getDefaultState(),3);cleared++;}
            }
        }if(entrancePrepared!=ready||cleared>0){entrancePrepared=ready;markDirty();}return cleared;
    }
    public static void tick(World world, BlockPos pos, BlockState state, DungeonCoreBlockEntity core) {
        if (world instanceof ServerWorld level && world.getTime() % 10 == 0) {if(!core.entrancePrepared)core.clearEntrance();core.update(level);}
    }
    @Override protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup); nbt.putBoolean("running", running);nbt.putBoolean("entrance_prepared",entrancePrepared);
        if (bossId != null) nbt.putUuid("boss", bossId);
        nbt.putInt("anchors", anchorMask);
        nbt.putLong("next_boss_time", nextBossTime);
        nbt.putInt("echo_failures", echoFailures); nbt.putBoolean("echo_sign", echoSign);
    }
    @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup); running = nbt.getBoolean("running");entrancePrepared=nbt.contains("entrance_prepared")?nbt.getBoolean("entrance_prepared"):nbt.contains("running");
        bossId = nbt.containsUuid("boss") ? nbt.getUuid("boss") : null; anchorMask = nbt.getInt("anchors");
        nextBossTime = nbt.getLong("next_boss_time");
        echoFailures = nbt.getInt("echo_failures"); echoSign = nbt.getBoolean("echo_sign");
    }
}
