package com.aetheria.dungeon;

import net.minecraft.nbt.*;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import java.util.*;

/** A descoberta por mundo e o crédito de masmorra por jogador sobrevivem a reinícios. */
public final class EchoWorldState extends PersistentState {
    private static final Type<EchoWorldState> TYPE = new Type<>(EchoWorldState::new, EchoWorldState::read, null);
    public final Set<Long> cores = new HashSet<>();
    public final Set<String> credits = new HashSet<>();
    public final Map<Long, UUID> guides = new HashMap<>();
    public final Map<Long, Long> destinations = new HashMap<>();
    public final Map<Long, BlockPos> pendingGuides = new LinkedHashMap<>();
    public static EchoWorldState get(ServerWorld world) { return world.getPersistentStateManager().getOrCreate(TYPE, "aetheria_exploration"); }
    public boolean has(BlockPos core, UUID player, String kind) { return credits.contains(core.asLong() + ":" + player + ":" + kind); }
    public void grant(BlockPos core, UUID player, String kind) { if (credits.add(core.asLong() + ":" + player + ":" + kind)) markDirty(); }
    @Override public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        nbt.putLongArray("cores", new ArrayList<>(cores));
        NbtList list = new NbtList(); credits.stream().sorted().forEach(value -> list.add(NbtString.of(value))); nbt.put("credits", list);
        NbtCompound g = new NbtCompound(); guides.forEach((key, value) -> g.putUuid(key.toString(), value)); nbt.put("guides", g);
        NbtCompound d = new NbtCompound(); destinations.forEach((key, value) -> d.putLong(key.toString(), value)); nbt.put("destinations", d);
        return nbt;
    }
    private static EchoWorldState read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        EchoWorldState state = new EchoWorldState();
        for (long core : nbt.getLongArray("cores")) state.cores.add(core);
        NbtList list = nbt.getList("credits", NbtElement.STRING_TYPE);
        for (int i = 0; i < list.size(); i++) state.credits.add(list.getString(i));
        NbtCompound g = nbt.getCompound("guides");
        for (String key : g.getKeys()) { try { state.guides.put(Long.parseLong(key), g.getUuid(key)); } catch (IllegalArgumentException ignored) { state.markDirty(); } }
        NbtCompound d = nbt.getCompound("destinations");
        for (String key : d.getKeys()) { try { state.destinations.put(Long.parseLong(key), d.getLong(key)); } catch (NumberFormatException ignored) { state.markDirty(); } }
        return state;
    }
}
