package com.aetheria.journey;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.text.Text;

import java.util.List;

import static net.minecraft.server.command.CommandManager.literal;

/**
 * Operator tools for the automated QA of the Traveler's Diary: {@code /aetheria diary qa dump} writes every note of the
 * player to the server log, and {@code /aetheria diary qa veteran} sets the diary up again as if the player had just
 * joined with the version before it (what an old save goes through once).
 */
final class DiaryQaCommands {
    static void register() {
        CommandRegistrationCallback.EVENT.register((d, r, e) -> d.register(literal("aetheria").requires(s -> s.hasPermissionLevel(2))
                .then(literal("diary").then(literal("qa")
                        .then(literal("dump").executes(ctx -> {
                            var p = ctx.getSource().getPlayerOrThrow();
                            var notes = TravelerDiary.get(p).notes();
                            for (var n : notes) Aetheria.LOGGER.info("[Diary] dump player={} note={} day={} at={},{} dim={} arg={}", p.getName().getString(), n.id(), n.day(), n.x(), n.z(), n.dimension(), n.arg());
                            ctx.getSource().sendFeedback(() -> Text.literal("diary notes=" + notes.size()), false);
                            return notes.size();
                        }))
                        .then(literal("veteran").executes(ctx -> {
                            var p = ctx.getSource().getPlayerOrThrow();
                            p.setAttached(TravelerDiary.DIARY, new TravelerDiary.Data(List.of(), 0));
                            TravelerDiary.joined(p);
                            return TravelerDiary.get(p).notes().size();
                        }))))));
    }

    private DiaryQaCommands() {
    }
}
