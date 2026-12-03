package com.aetheria.journey;

import com.aetheria.Aetheria;
import com.aetheria.city.CityDiscovery;
import com.aetheria.city.CitySites;
import com.aetheria.city.CityWorldState;
import com.aetheria.exploration.ExplorationMaps;
import com.aetheria.network.DiaryPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The Traveler's Diary: what the player lived through, written down by the game as it happens and kept with the
 * player. It records and never orders; the client turns the notes into first-person lines (see DiaryRules for the
 * names of the notes).
 */
public final class TravelerDiary {
    /** One line of the diary: its name, the day of the world, where it was written and anything extra (key=value;...). */
    public record Note(String id, long day, int x, int z, String dimension, String arg) {
        public static final Codec<Note> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Note::id),
                Codec.LONG.optionalFieldOf("day", 1L).forGetter(Note::day),
                Codec.INT.optionalFieldOf("x", 0).forGetter(Note::x),
                Codec.INT.optionalFieldOf("z", 0).forGetter(Note::z),
                Codec.STRING.optionalFieldOf("dim", "").forGetter(Note::dimension),
                Codec.STRING.optionalFieldOf("arg", "").forGetter(Note::arg)
        ).apply(i, Note::new));

        DiaryPayload.Entry entry() {
            return new DiaryPayload.Entry(id, day, x, z, dimension, arg);
        }
    }

    /** All notes in the order they were written, and the version of the diary the player was set up for. */
    public record Data(List<Note> notes, int version) {
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Note.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(Data::notes),
                Codec.INT.optionalFieldOf("version", 0).forGetter(Data::version)
        ).apply(i, Data::new));

        public Data {
            // One note per name: the last one written wins, in the place of the first.
            var byId = new LinkedHashMap<String, Note>();
            for (Note n : notes == null ? List.<Note>of() : notes) if (n != null && n.id() != null && !n.id().isBlank()) byId.put(n.id(), n);
            notes = List.copyOf(byId.values());
        }

        public boolean has(String id) {
            for (Note n : notes) if (n.id().equals(id)) return true;
            return false;
        }

        public Note find(String id) {
            for (Note n : notes) if (n.id().equals(id)) return n;
            return null;
        }

        public Set<String> ids() {
            var out = new HashSet<String>();
            for (Note n : notes) out.add(n.id());
            return out;
        }

        public boolean any(String kind) {
            for (Note n : notes) if (DiaryRules.kind(n.id()).equals(kind)) return true;
            return false;
        }

        public Data with(Note note) {
            var next = new ArrayList<>(notes);
            next.removeIf(n -> n.id().equals(note.id()));
            next.add(note);
            return new Data(next, version);
        }

        /** The same note with another argument, in its place. */
        public Data replaced(Note note) {
            var next = new ArrayList<Note>(notes.size());
            for (Note n : notes) next.add(n.id().equals(note.id()) ? note : n);
            return new Data(next, version);
        }

        public Data version(int v) {
            return new Data(notes, v);
        }
    }

    /** 1: the book is handed over and a diary already under way is filled in from what the player had done. */
    public static final int VERSION = 1;
    /** How often the places around each player are looked at. */
    private static final int LOOK_TICKS = 40;

    public static final AttachmentType<Data> DIARY = AttachmentRegistry.create(Identifier.of(Aetheria.MOD_ID, "traveler_diary"),
            b -> b.persistent(Data.CODEC).copyOnDeath().initializer(() -> new Data(List.of(), 0)));

    public static void init() {
        PayloadTypeRegistry.playS2C().register(DiaryPayload.ID, DiaryPayload.CODEC);
        ServerPlayerEvents.JOIN.register(TravelerDiary::joined);
        ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> sync(p));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity p) moment(p, "first_death");
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % LOOK_TICKS != 0) return;
            for (var p : server.getPlayerManager().getPlayerList()) {
                if (!p.isAlive() || p.isSpectator()) continue;
                look(p);
            }
        });
        DiaryItem.register();
        DiaryQaCommands.register();
    }

    public static Data get(ServerPlayerEntity p) {
        return p.getAttachedOrCreate(DIARY);
    }

    public static boolean has(ServerPlayerEntity p, String id) {
        return get(p).has(id);
    }

    // ------------------------------------------------------------------ writing

    /** Writes a note where the player stands; true when it is new. */
    public static boolean note(ServerPlayerEntity p, String id, String arg) {
        return note(p, id, arg, p.getBlockPos(), true);
    }

    public static boolean note(ServerPlayerEntity p, String id, String arg, BlockPos at, boolean announce) {
        var data = get(p);
        if (data.has(id)) return false;
        var note = new Note(id, today(p.getServer()), at.getX(), at.getZ(), p.getWorld().getRegistryKey().getValue().toString(), arg == null ? "" : arg);
        p.setAttached(DIARY, data.with(note));
        send(p, List.of(note), false, announce);
        Aetheria.LOGGER.info("[Diary] player={} note={} arg={}", p.getName().getString(), id, note.arg());
        return true;
    }

    /** Changes the extra facts of a note already written (a rumor whose direction became known). */
    public static void update(ServerPlayerEntity p, String id, String arg) {
        var data = get(p);
        var old = data.find(id);
        if (old == null || old.arg().equals(arg)) return;
        var note = new Note(old.id(), old.day(), old.x(), old.z(), old.dimension(), arg);
        p.setAttached(DIARY, data.replaced(note));
        send(p, List.of(note), false, false);
    }

    /** A first time worth a mark in the corner of the screen. */
    public static boolean moment(ServerPlayerEntity p, String moment) {
        return note(p, DiaryRules.note(DiaryRules.MOMENT, moment), "");
    }

    public static void sync(ServerPlayerEntity p) {
        var notes = get(p).notes();
        send(p, notes.size() > DiaryPayload.MAX ? notes.subList(notes.size() - DiaryPayload.MAX, notes.size()) : notes, true, false);
    }

    private static void send(ServerPlayerEntity p, List<Note> notes, boolean reset, boolean announce) {
        if (p.networkHandler == null || !ServerPlayNetworking.canSend(p, DiaryPayload.ID)) return;
        ServerPlayNetworking.send(p, new DiaryPayload(notes.stream().map(Note::entry).toList(), reset, announce));
    }

    private static long today(MinecraftServer server) {
        return DiaryRules.day(server.getOverworld().getTimeOfDay());
    }

    // ------------------------------------------------------------------ what the game tells the diary

    /** A city reached: by its waystone, or simply by walking into it (the note goes on its center, for the atlas). */
    public static void cityDiscovered(ServerPlayerEntity p, String cityId) {
        if (cityId == null || cityId.isBlank()) return;
        if (note(p, DiaryRules.note(DiaryRules.CITY, cityId), "", cityCenter(p.getServer(), cityId, p.getBlockPos()), true)) moment(p, "first_city");
    }

    private static BlockPos cityCenter(MinecraftServer server, String cityId, BlockPos fallback) {
        var overworld = server.getOverworld();
        var region = CityWorldState.get(overworld).cities.get(cityId);
        if (region != null) return new BlockPos(region.x(), region.y(), region.z());
        if ("atlantida".equals(cityId)) {
            var atlantis = com.aetheria.atlantis.AtlantisState.get(overworld);
            if (atlantis.center != null) return atlantis.center;
        }
        return fallback;
    }

    /** A creature seen (or beaten) for the first time; the bestiary id (FieldJournal.noteId). */
    public static void observed(ServerPlayerEntity p, String id, boolean won) {
        note(p, DiaryRules.note(DiaryRules.CREATURE, id), "");
        if (id.startsWith("dragon_")) moment(p, "first_dragon");
        if (won && (DiaryRules.BOSSES.contains(id) || id.startsWith("beast_") || id.startsWith("dragon_")))
            if (note(p, DiaryRules.note(DiaryRules.BEAT, id), "")) moment(p, "first_boss");
    }

    public static void championDefeated(ServerPlayerEntity p, String element) {
        if (note(p, DiaryRules.note(DiaryRules.BEAT, "champion_" + element), "")) moment(p, "first_boss");
    }

    /** An elemental reaction caused by the player; the name of its kind (ComboRules.Kind). */
    public static void reaction(ServerPlayerEntity p, String kind) {
        if (note(p, DiaryRules.note(DiaryRules.REACTION, kind), "")) moment(p, "first_reaction");
    }

    /** Something of the mod made by the player's hands (crafting table, furnace, smithing, the mod's stations). */
    public static void crafted(ServerPlayerEntity p, ItemStack stack) {
        var id = Registries.ITEM.getId(stack.getItem());
        if (!id.getNamespace().equals(Aetheria.MOD_ID) || stack.isOf(DiaryItem.ITEM)) return;
        if (note(p, DiaryRules.note(DiaryRules.CRAFT, id.getPath()), "")) moment(p, "first_craft");
    }

    public static void tamed(ServerPlayerEntity p) {
        moment(p, "first_tame");
    }

    /** Someone the player talked to: a story character by name, the others by what they are (and where). */
    public static void talkedTo(ServerPlayerEntity p, Entity speaker) {
        String who = person(p, speaker);
        if (who == null) return;
        String city = CityDiscovery.cityAt(p.getServerWorld(), p.getBlockPos());
        note(p, DiaryRules.note(DiaryRules.PERSON, who), city == null ? "" : "city=" + city);
    }

    private static String person(ServerPlayerEntity p, Entity e) {
        if (e instanceof com.aetheria.entity.StoryNpcEntity npc) return npc.identity();
        if (e instanceof com.aetheria.entity.EchoGuideEntity) return "echo_guide";
        if (e instanceof com.aetheria.entity.TravelerEntity t) return "traveler_" + t.kindId();
        if (e instanceof com.aetheria.entity.CitizenEntity) {
            String city = CityDiscovery.cityAt(p.getServerWorld(), e.getBlockPos());
            return city == null ? "citizen" : "citizen_" + city;
        }
        if (e instanceof com.aetheria.atlantis.AtlanteanEntity) return "atlantean";
        if (e instanceof net.minecraft.entity.passive.VillagerEntity) return "villager";
        return null;
    }

    /**
     * The teller passes on the next rumor it knows (DiaryRules.TELLERS), written down with where it was heard and, when
     * the place can be known, its direction. Returns the rumor told, or null when the teller has nothing new.
     */
    public static DiaryRules.Rumor rumor(ServerPlayerEntity p, String teller, BlockPos at) {
        var rumor = DiaryRules.nextRumor(teller, get(p).ids());
        if (rumor == null) return null;
        tellRumor(p, rumor, teller, at, null);
        return rumor;
    }

    /** The rumor that teller would tell now (a conversation being put together asks before the answer is chosen), or null. */
    public static String nextRumor(ServerPlayerEntity p, String teller) {
        var rumor = DiaryRules.nextRumor(teller, get(p).ids());
        return rumor == null ? null : rumor.id();
    }

    /** A conversation's answer told that rumor. */
    public static void heard(ServerPlayerEntity p, String rumorId, String teller, BlockPos at) {
        var rumor = DiaryRules.RUMORS.get(rumorId);
        if (rumor == null || has(p, DiaryRules.note(DiaryRules.RUMOR, rumorId))) return;
        tellRumor(p, rumor, teller, at, null);
    }

    /** {@code known}: where the place is when the teller knows it exactly (a map); otherwise it is worked out. */
    static void tellRumor(ServerPlayerEntity p, DiaryRules.Rumor rumor, String teller, BlockPos at, BlockPos known) {
        var args = new LinkedHashMap<String, String>();
        args.put("src", teller);
        String city = CityDiscovery.cityAt(p.getServerWorld(), at);
        if (city != null) args.put("city", city);
        if (known != null) {
            double dx = known.getX() - at.getX(), dz = known.getZ() - at.getZ();
            args.put("dir", DiaryRules.point(dx, dz));
            args.put("dist", Integer.toString((int) Math.sqrt(dx * dx + dz * dz)));
        } else direction(p.getServer(), rumor, at, args);
        if (note(p, DiaryRules.note(DiaryRules.RUMOR, rumor.id()), DiaryRules.args(args), at, true)) moment(p, "first_rumor");
    }

    /** Puts dir and dist in the arguments when the place is known, "?" while it is still being looked for. */
    private static void direction(MinecraftServer server, DiaryRules.Rumor rumor, BlockPos from, java.util.Map<String, String> args) {
        if (rumor.target().isEmpty()) return;
        Optional<BlockPos> where = target(server, rumor.target(), from);
        if (where == null) { args.put("dir", "?"); return; }
        where.ifPresent(to -> {
            double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
            args.put("dir", DiaryRules.point(dx, dz));
            args.put("dist", Integer.toString((int) Math.sqrt(dx * dx + dz * dz)));
        });
    }

    /** Where a rumor's place is: null while a structure is still being looked for, empty when it cannot be known. */
    private static Optional<BlockPos> target(MinecraftServer server, String target, BlockPos from) {
        ServerWorld overworld = server.getOverworld();
        if (target.startsWith("city:")) {
            String id = target.substring(5);
            var region = CityWorldState.get(overworld).cities.get(id);
            if (region != null) return Optional.of(new BlockPos(region.x(), region.y(), region.z()));
            return Optional.ofNullable(CitySites.plannedPos(overworld, id));
        }
        if (target.equals("atlantis")) return Optional.ofNullable(com.aetheria.atlantis.AtlantisSite.known(server));
        if (target.equals("olympus")) return Optional.ofNullable(com.aetheria.underworld.OlympusTemple.center(server));
        if (target.startsWith("structure:")) return ExplorationMaps.locate(overworld, Identifier.of(target.substring(10)), from);
        return Optional.empty();
    }

    // ------------------------------------------------------------------ joining

    static void joined(ServerPlayerEntity p) {
        var data = get(p);
        if (data.version() < VERSION) {
            boolean veteran = !CityDiscovery.discovered(p).isEmpty() || !com.aetheria.wildlife.FieldJournal.get(p).discovered().isEmpty()
                    || !com.aetheria.quests.QuestDataAttachment.get(p).claimed().isEmpty();
            p.setAttached(DIARY, data.version(VERSION));
            // the first page comes first; a diary begun late then writes, quietly, what the game already knew
            moment(p, veteran ? "late_start" : "first_steps");
            if (veteran) backfill(p);
            sync(p);
            giveBook(p);
            Aetheria.LOGGER.info("[Diary] player={} set up veteran={} notes={}", p.getName().getString(), veteran, get(p).notes().size());
            return;
        }
        sync(p);
    }

    private static void giveBook(ServerPlayerEntity p) {
        p.getInventory().offerOrDrop(new ItemStack(DiaryItem.ITEM));
    }

    /** A diary begun in the middle of the journey: what the game already knew about the player, written quietly. */
    private static void backfill(ServerPlayerEntity p) {
        var data = get(p);
        long day = today(p.getServer());
        var overworld = p.getServer().getOverworld();
        var notes = new ArrayList<Note>();
        for (String city : CityDiscovery.discovered(p)) {
            var region = CityWorldState.get(overworld).cities.get(city);
            if (region != null) notes.add(new Note(DiaryRules.note(DiaryRules.CITY, city), day, region.x(), region.z(), World.OVERWORLD.getValue().toString(), ""));
            else notes.add(new Note(DiaryRules.note(DiaryRules.CITY, city), day, 0, 0, "", ""));
        }
        var field = com.aetheria.wildlife.FieldJournal.get(p);
        for (String id : field.discovered()) notes.add(new Note(DiaryRules.note(DiaryRules.CREATURE, id), day, 0, 0, "", ""));
        for (String id : field.defeated())
            if (DiaryRules.BOSSES.contains(id) || id.startsWith("beast_") || id.startsWith("dragon_"))
                notes.add(new Note(DiaryRules.note(DiaryRules.BEAT, id), day, 0, 0, "", ""));
        var progress = com.aetheria.exploration.AetheriaAdvancements.progress(p);
        for (String kind : progress.reactions()) notes.add(new Note(DiaryRules.note(DiaryRules.REACTION, kind), day, 0, 0, "", ""));
        for (String element : progress.champions()) notes.add(new Note(DiaryRules.note(DiaryRules.BEAT, "champion_" + element), day, 0, 0, "", ""));
        var quests = com.aetheria.quests.QuestDataAttachment.get(p);
        for (String id : quests.claimed())
            com.aetheria.quests.Quests.byId(id).ifPresent(q -> {
                if (com.aetheria.quests.StoryNpcs.IDS.contains(q.npc()))
                    notes.add(new Note(DiaryRules.note(DiaryRules.PERSON, q.npc()), day, 0, 0, "", ""));
            });
        for (Note n : notes) if (!data.has(n.id())) data = data.with(n);
        p.setAttached(DIARY, data);
    }

    // ------------------------------------------------------------------ looking around

    /** Every two seconds: the biome, the structure and the world the player is in, maps in the bag, rumors still without a direction. */
    private static void look(ServerPlayerEntity p) {
        ServerWorld world = p.getServerWorld();
        BlockPos pos = p.getBlockPos();
        var biome = world.getBiome(pos).getKey();
        biome.ifPresent(key -> note(p, DiaryRules.note(DiaryRules.BIOME, key.getValue().toString()), ""));
        // walking into a city is enough for the diary (the waystone is for travel, and does the same)
        String city = CityDiscovery.cityAt(world, pos);
        if (city != null) cityDiscovered(p, city);
        realm(p, world, pos);
        structure(p, world, pos);
        maps(p);
        pendingRumors(p);
    }

    private static void realm(ServerPlayerEntity p, ServerWorld world, BlockPos pos) {
        var key = world.getRegistryKey();
        String realm = key == World.NETHER ? "nether" : key == World.END ? "end"
                : key == com.aetheria.underworld.OlympusSky.KEY ? "olympus" : null;
        if (realm != null && note(p, DiaryRules.note(DiaryRules.PLACE, realm), "")) moment(p, "first_realm");
        if (key == World.NETHER) {
            BlockPos hall = com.aetheria.underworld.AsphodelCitadel.center(p.getServer());
            int reach = com.aetheria.underworld.AsphodelCitadel.HALL + 40;
            if (hall != null && pos.getSquaredDistance(hall.getX(), pos.getY(), hall.getZ()) < reach * reach)
                note(p, DiaryRules.note(DiaryRules.PLACE, "asphodel"), "");
        }
    }

    /** The structure of the mod around the player, if any (only chunks already loaded around them are read). */
    private static void structure(ServerPlayerEntity p, ServerWorld world, BlockPos pos) {
        var accessor = world.getStructureAccessor();
        var registry = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        for (var structure : accessor.getStructureReferences(pos).keySet()) {
            Identifier id = registry.getId(structure);
            if (id == null || !id.getNamespace().equals(Aetheria.MOD_ID) || !DiaryRules.notable(id.getPath())) continue;
            if (has(p, DiaryRules.note(DiaryRules.PLACE, id.getPath()))) continue;
            var start = accessor.getStructureAt(pos, structure);
            if (start == null || !start.hasChildren()) continue;
            boolean dungeon = DiaryRules.SPECIAL_PLACES.contains(id.getPath()) || id.getPath().endsWith("_vault");
            if (note(p, DiaryRules.note(DiaryRules.PLACE, id.getPath()), "") && dungeon) moment(p, "first_dungeon");
        }
    }

    /** A treasure map in the bag is a rumor of the place it points at. */
    private static void maps(ServerPlayerEntity p) {
        var inventory = p.getInventory();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isOf(Items.FILLED_MAP)) continue;
            var name = stack.get(DataComponentTypes.CUSTOM_NAME);
            if (name == null || !(name.getContent() instanceof TranslatableTextContent t)) continue;
            var spec = ExplorationMaps.byNameKey(t.getKey());
            String rumorId = spec == null ? null : RUMOR_OF_MAP.get(spec.id());
            if (rumorId == null) continue;
            var rumor = DiaryRules.RUMORS.get(rumorId);
            if (rumor == null || has(p, DiaryRules.note(DiaryRules.RUMOR, rumorId)) || rumor.confirmed(get(p).ids())) continue;
            tellRumor(p, rumor, "map", p.getBlockPos(), ExplorationMaps.knownTarget(p.getServer().getOverworld(), spec.id()));
        }
    }

    /** Which rumor each map of the catalog is (ExplorationMaps.CATALOG). */
    static final java.util.Map<String, String> RUMOR_OF_MAP = java.util.Map.of(
            "city_vidral", "city_vidral", "city_forjaluto", "city_forjaluto", "city_mare_vela", "city_mare_vela", "city_valcoroa", "city_valcoroa",
            "arena_minotauro", "minotaur", "labirinto_naja", "naja", "cripta_esquecida", "crypt", "santuario_abissal", "abyss",
            "astral_sanctum", "stars", "wreck_galleon", "wrecks");

    /** Rumors heard before their place was found: once the search is over, the direction goes in. */
    private static void pendingRumors(ServerPlayerEntity p) {
        for (Note n : get(p).notes()) {
            if (!DiaryRules.kind(n.id()).equals(DiaryRules.RUMOR)) continue;
            var args = DiaryRules.args(n.arg());
            if (!"?".equals(args.get("dir"))) continue;
            var rumor = DiaryRules.RUMORS.get(DiaryRules.subject(n.id()));
            if (rumor == null) continue;
            BlockPos from = new BlockPos(n.x(), 64, n.z());
            Optional<BlockPos> where = target(p.getServer(), rumor.target(), from);
            if (where == null) continue;
            args.remove("dir");
            where.ifPresent(to -> {
                double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
                args.put("dir", DiaryRules.point(dx, dz));
                args.put("dist", Integer.toString((int) Math.sqrt(dx * dx + dz * dz)));
            });
            update(p, n.id(), DiaryRules.args(args));
        }
    }

    private TravelerDiary() {
    }
}
