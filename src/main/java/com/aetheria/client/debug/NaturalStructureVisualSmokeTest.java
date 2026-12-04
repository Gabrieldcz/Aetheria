package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.ScreenshotRecorder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Captura estruturas geradas naturalmente, com o template atual, num mundo de QA descartável. */
@Environment(EnvType.CLIENT)
public final class NaturalStructureVisualSmokeTest {
    private record Sample(String index, String slug, String id, String dimension, String biome,
                          String entryX, String entryY, String entryZ, String entryYaw, String entryPitch,
                          String interiorX, String interiorY, String interiorZ, String interiorYaw, String interiorPitch,
                          String aerialX, String aerialY, String aerialZ, String aerialYaw, String aerialPitch,
                          String chunkX, String chunkZ, String templateHash, String world) {}

    private final List<Sample> samples = new ArrayList<>();
    private boolean initialized;
    private boolean completed;
    private boolean finishPending;
    private boolean palettePlaced;
    private boolean paletteBossesCleared;
    private String pendingCaptureName;
    private int pendingCaptureDelay;
    private int waitTicks;
    private int stage;
    private int index;
    private int clientTicks;
    private boolean connectionAttempted;
    private boolean awaitingScene;
    private int sceneWaitTicks;
    private int sceneReadyTicks;
    private double expectedX;
    private double expectedY;
    private double expectedZ;
    private String expectedDimension;
    private String expectedSceneLabel;
    private int expectedSceneView;

    private void expectScene(Sample sample, double x, double y, double z, int view) {
        expectedX = x;
        expectedY = y;
        expectedZ = z;
        expectedDimension = sample.dimension();
        expectedSceneLabel = sample.id() + " view=" + view;
        expectedSceneView = view;
        sceneWaitTicks = 0;
        sceneReadyTicks = 0;
        awaitingScene = true;
    }

    private boolean sceneReady(MinecraftClient client) {
        if (client.world == null || client.player == null
                || !client.world.getRegistryKey().getValue().toString().equals(expectedDimension)) return false;
        if (Math.abs(client.player.getX() - expectedX) > 1.0
                || Math.abs(client.player.getY() - expectedY) > 1.0
                || Math.abs(client.player.getZ() - expectedZ) > 1.0) return false;
        int chunkX = ((int) Math.floor(expectedX)) >> 4;
        int chunkZ = ((int) Math.floor(expectedZ)) >> 4;
        int radius = expectedSceneView == 2 ? 3 : 1;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (client.world.getChunkManager().getWorldChunk(chunkX + dx, chunkZ + dz) == null) return false;
            }
        }
        return true;
    }

    private boolean waitForScene(MinecraftClient client) {
        if (!awaitingScene) return false;
        sceneWaitTicks++;
        if (sceneReady(client)) {
            if (++sceneReadyTicks >= 10) {
                awaitingScene = false;
                Aetheria.LOGGER.info("[StructureVisualQA] sceneLoaded={} afterTicks={}", expectedSceneLabel, sceneWaitTicks);
                return false;
            }
        } else {
            sceneReadyTicks = 0;
        }
        if (sceneWaitTicks >= 400) {
            String result = "FAIL: client scene did not load within " + sceneWaitTicks
                    + " ticks for " + expectedSceneLabel + " at " + expectedDimension
                    + " [" + expectedX + ", " + expectedY + ", " + expectedZ + "]\n";
            try {
                Files.writeString(client.runDirectory.toPath().resolve("structure-visual-smoke-result.txt"), result);
            } catch (IOException error) {
                Aetheria.LOGGER.error("[StructureVisualQA] could not persist scene-load failure", error);
            }
            Aetheria.LOGGER.error("[StructureVisualQA] sceneLoadTimeout={} afterTicks={}", expectedSceneLabel, sceneWaitTicks);
            awaitingScene = false;
            completed = true;
            client.scheduleStop();
        }
        return true;
    }

    private void command(MinecraftClient client, String command) {
        if (client.getNetworkHandler() != null) client.getNetworkHandler().sendChatCommand(command);
    }

    private void teleport(MinecraftClient client, Sample sample, int view) {
        if (Boolean.getBoolean("aetheria.structureVisualForcePlacement")) {
            int sampleIndex = Integer.parseInt(sample.index());
            int baseX = 80 + (sampleIndex - 1) * 128;
            double x;
            double y;
            double z;
            String yaw;
            String pitch;
            if (sample.id().equals("aetheria:tidal_sanctum")) {
                if (view == 0) {
                    x = baseX + 32.5; y = 13.5; z = 72.5; yaw = "0"; pitch = "5";
                } else if (view == 1) {
                    x = baseX + 32.5; y = 14; z = 109; yaw = "0"; pitch = "0";
                } else {
                    x = baseX + 63; y = 30; z = 115; yaw = "90"; pitch = "10";
                }
            } else if (sample.id().equals("aetheria:observatory")) {
                if (view == 0) {
                    x = baseX + 9.5; y = 82; z = 74.5; yaw = "0"; pitch = "5";
                } else if (view == 1) {
                    x = baseX + 9.5; y = 84; z = 89.5; yaw = "0"; pitch = "10";
                } else {
                    x = baseX + 19; y = 119; z = 104; yaw = "145"; pitch = "60";
                }
            } else {
                if (view == 0) {
                    x = baseX + 24.5; y = 72; z = 70; yaw = "0"; pitch = "15";
                } else if (view == 1) {
                    x = baseX + 16; y = 76; z = 110; yaw = "0"; pitch = "18";
                } else {
                    x = baseX + 37.3; y = 128; z = 144.8; yaw = "135"; pitch = "48";
                }
            }
            command(client, "execute in " + sample.dimension() + " run tp @s " + x + " " + y + " " + z + " " + yaw + " " + pitch);
            expectScene(sample, x, y, z, view);
            return;
        }
        String x = view == 0 ? sample.entryX() : view == 1 ? sample.interiorX() : sample.aerialX();
        String y = view == 0 ? sample.entryY() : view == 1 ? sample.interiorY() : sample.aerialY();
        String z = view == 0 ? sample.entryZ() : view == 1 ? sample.interiorZ() : sample.aerialZ();
        String yaw = view == 0 ? sample.entryYaw() : view == 1 ? sample.interiorYaw() : sample.aerialYaw();
        String pitch = view == 0 ? sample.entryPitch() : view == 1 ? sample.interiorPitch() : sample.aerialPitch();
        command(client, "execute in " + sample.dimension() + " run tp @s " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        expectScene(sample, Double.parseDouble(x), Double.parseDouble(y), Double.parseDouble(z), view);
    }

    private void placePaletteSamples(MinecraftClient client) {
        if (!Boolean.getBoolean("aetheria.structureVisualForcePlacement")) return;
        for (Sample sample : samples) {
            int index = Integer.parseInt(sample.index());
            int x = 80 + (index - 1) * 128;
            int y = sample.id().equals("aetheria:tidal_sanctum") ? 5 : 64;
            int z = 80;
            String template = switch (sample.id()) {
                case "aetheria:tidal_sanctum" -> "aetheria:ocean/tidal_sanctum";
                case "aetheria:astral_sanctum" -> "aetheria:realms/astral_sanctum";
                case "aetheria:cinder_citadel" -> "aetheria:realms/cinder_citadel";
                case "aetheria:moon_archive" -> "aetheria:realms/moon_archive";
                case "aetheria:observatory" -> "aetheria:enchanted_village/plains/observatory";
                default -> throw new IllegalStateException("StructureVisualQA: no palette template for " + sample.id());
            };
            if (sample.id().equals("aetheria:tidal_sanctum")) {
                // Mantém o template atual do oceano abaixo de uma superfície de água no mundo de QA descartável.
                for (int fillY = 4; fillY <= 44; fillY += 5) {
                    int endY = Math.min(44, fillY + 4);
                    command(client, "execute in minecraft:overworld run fill " + (x - 1) + " " + fillY + " " + (z - 1)
                            + " " + (x + 65) + " " + endY + " " + (z + 70) + " minecraft:water");
                }
            } else {
                command(client, "execute in minecraft:overworld run fill " + (x - 8) + " 60 " + (z - 8)
                        + " " + (x + 72) + " 62 " + (z + 72) + " minecraft:dirt");
                command(client, "execute in minecraft:overworld run fill " + (x - 8) + " 63 " + (z - 8)
                        + " " + (x + 72) + " 63 " + (z + 72) + " minecraft:grass_block");
            }
            command(client, "execute in minecraft:overworld run place template " + template + " " + x + " " + y + " " + z);
        }
    }

    private void clearPaletteBosses(MinecraftClient client) {
        command(client, "execute in minecraft:overworld run kill @e[type=aetheria:astral_sentinel]");
        command(client, "execute in minecraft:overworld run kill @e[type=aetheria:cinder_archon]");
        command(client, "execute in minecraft:overworld run kill @e[type=aetheria:lantern_wraith]");
    }

    private void markPaletteChunks(MinecraftClient client, boolean add) {
        if (!Boolean.getBoolean("aetheria.structureVisualForcePlacement")) return;
        for (Sample sample : samples) {
            int index = Integer.parseInt(sample.index());
            int x = 80 + (index - 1) * 128;
            int z = 80;
            String operation = add ? "add" : "remove";
            command(client, "execute in minecraft:overworld run forceload " + operation + " "
                    + (x - 8) + " " + (z - 8) + " " + (x + 72) + " " + (z + 72));
        }
    }

    private void capture(MinecraftClient client, String name) {
        if (client.currentScreen != null) client.setScreen(null);
        client.options.hudHidden = true;
        client.inGameHud.getChatHud().clear(false);
        pendingCaptureName = name;
        pendingCaptureDelay = 3;
    }

    private void savePendingCapture(MinecraftClient client) {
        if (client.currentScreen != null) client.setScreen(null);
        client.options.hudHidden = true;
        client.inGameHud.getChatHud().clear(false);
        if (pendingCaptureDelay-- > 0) return;
        String name = pendingCaptureName;
        pendingCaptureName = null;
        ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(),
                text -> Aetheria.LOGGER.info("[StructureVisualQA] {}", text.getString()));
    }

    private void loadQueue() {
        String file = System.getProperty("aetheria.structureVisualQueue");
        if (file == null || file.isBlank()) throw new IllegalStateException("StructureVisualQA: queue property is missing");
        try {
            for (String line : Files.readAllLines(Path.of(file))) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("\t", -1);
                if (f.length != 24) throw new IllegalStateException("StructureVisualQA: expected 24 columns, found " + f.length);
                samples.add(new Sample(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9],
                        f[10], f[11], f[12], f[13], f[14], f[15], f[16], f[17], f[18], f[19],
                        f[20], f[21], f[22], f[23]));
            }
        } catch (IOException error) {
            throw new IllegalStateException("StructureVisualQA: cannot read queue " + file, error);
        }
        if (samples.isEmpty()) throw new IllegalStateException("StructureVisualQA: queue has no samples");
        String scope = Boolean.getBoolean("aetheria.structureVisualForcePlacement")
                ? "current-hash templates queued for forced palette preview only (not natural-generation evidence)"
                : "current-hash natural structures queued";
        Aetheria.LOGGER.info("[StructureVisualQA] {} {}", samples.size(), scope);
    }

    private void finish(MinecraftClient client) {
        markPaletteChunks(client, false);
        try {
            Path result = client.runDirectory.toPath().resolve("structure-visual-smoke-result.txt");
            boolean nightOnly = Boolean.getBoolean("aetheria.structureVisualNightOnly");
            boolean singleView = Integer.getInteger("aetheria.structureVisualSingleView",-1)>=0;
            boolean forcedPlacement = Boolean.getBoolean("aetheria.structureVisualForcePlacement");
            String evidenceScope = forcedPlacement
                    ? "PASS: " + samples.size() + " forced current-hash template palette previews in a disposable world; not natural-generation approval; "
                    : "PASS: " + samples.size() + " naturally generated current-hash structures; ";
            Files.writeString(result, evidenceScope
                    + (nightOnly || singleView ? samples.size() + " single-view captures (capture completion only; visual review separate)\n"
                    : samples.size() * 3 + " entrance/interior/exterior captures\n"));
        } catch (IOException error) {
            throw new IllegalStateException("StructureVisualQA: cannot save result", error);
        }
        client.options.hudHidden = false;
        completed = true;
        boolean nightOnly = Boolean.getBoolean("aetheria.structureVisualNightOnly");
        Aetheria.LOGGER.info("[StructureVisualQA] scenario=PASS mode={} sites={} captures={}",
                Boolean.getBoolean("aetheria.structureVisualForcePlacement") ? "forced-template-palette-only" : "natural",
                samples.size(), nightOnly || Integer.getInteger("aetheria.structureVisualSingleView",-1)>=0 ? samples.size() : samples.size() * 3);
        client.scheduleStop();
    }

    public void tick(MinecraftClient client) {
        if (completed) return;
        clientTicks++;
        if (client.player == null || client.getNetworkHandler() == null) {
            if (clientTicks > 620) {
                Aetheria.LOGGER.error("[StructureVisualQA] clientTimedOutWaitingForServer");
                client.scheduleStop();
            } else if (!connectionAttempted && clientTicks >= 20
                    && !(client.currentScreen instanceof ConnectScreen)) {
                connectionAttempted = true;
                String address = System.getProperty("aetheria.structureVisualServer", "127.0.0.1:25626");
                var parent = client.currentScreen == null ? new TitleScreen() : client.currentScreen;
                ConnectScreen.connect(parent, client, ServerAddress.parse(address),
                        new ServerInfo("Aetheria structure palette QA", address, ServerInfo.ServerType.OTHER), false, null);
                Aetheria.LOGGER.info("[StructureVisualQA] clientStartedLocalServerConnection address={}", address);
            }
            return;
        }
        if (pendingCaptureName != null) {
            savePendingCapture(client);
            return;
        }
        if (finishPending) {
            if (waitTicks > 0) {
                waitTicks--;
                return;
            }
            finish(client);
            return;
        }
        if (!initialized) {
            loadQueue();
            // Este cliente automatizado isolado perde o foco da janela o tempo todo.
            // Impede o loop de renderização de reabrir o menu de pausa entre
            // o tick que o fecha e a captura do framebuffer.
            client.options.pauseOnLostFocus = false;
            client.setScreen(null);
            client.options.hudHidden = true;
            command(client, "gamemode spectator");
            boolean nightOnly = Boolean.getBoolean("aetheria.structureVisualNightOnly");
            command(client, nightOnly ? "effect clear @s minecraft:night_vision"
                    : "effect give @s minecraft:night_vision 10000 0 true");
            command(client, "weather clear");
            command(client, nightOnly ? "time set midnight" : "time set day");
            command(client, "gamerule doDaylightCycle false");
            markPaletteChunks(client, true);
            initialized = true;
            // Os comandos vão para a fila do servidor local; os ticks do cliente podem avançar enquanto os preenchimentos atrasam.
            // Deixa os tickets de chunk e a colocação do template terminarem antes de tirar qualquer frame de prévia.
            waitTicks = Boolean.getBoolean("aetheria.structureVisualForcePlacement") ? 600 : 40;
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        if (waitForScene(client)) return;
        if (Boolean.getBoolean("aetheria.structureVisualForcePlacement") && !palettePlaced) {
            placePaletteSamples(client);
            palettePlaced = true;
            waitTicks = 600;
            return;
        }
        if (Boolean.getBoolean("aetheria.structureVisualForcePlacement") && !paletteBossesCleared) {
            clearPaletteBosses(client);
            paletteBossesCleared = true;
            waitTicks = 10;
            return;
        }

        Sample sample = samples.get(index);
        int singleView=Integer.getInteger("aetheria.structureVisualSingleView",-1);
        if (Boolean.getBoolean("aetheria.structureVisualNightOnly")||singleView>=0) {
            if (stage == 0) {
                teleport(client, sample, singleView>=0?Math.min(2,singleView):1);
                stage = 1;
                waitTicks = singleView>=0?10:30;
            } else if (stage == 1) {
                capture(client, "structure-" + sample.index() + "-" + sample.slug() + (singleView>=0?"-sampled-view-"+singleView:"-night-interior")+".png");
                stage = 2;
            } else {
                index++;
                stage = 0;
                waitTicks = singleView>=0?2:15;
                if (index % 10 == 0 || index == samples.size())
                    Aetheria.LOGGER.info("[StructureVisualQA] night progress={}/{}", index, samples.size());
                if (index == samples.size()) {
                    finishPending = true;
                    waitTicks = 40;
                }
            }
            return;
        }
        if (stage == 0) {
            if(Boolean.getBoolean("aetheria.structureVisualSurvivalApproach")) {
                command(client,"effect give @s minecraft:resistance 300 255 true");
                command(client,"attribute @s minecraft:generic.knockback_resistance base set 1");
                command(client,"gamemode survival");
            }
            teleport(client, sample, 0);
            stage = 1;
            waitTicks = Boolean.getBoolean("aetheria.structureVisualSurvivalApproach")?200:30;
        } else if (stage == 1) {
            if(Boolean.getBoolean("aetheria.structureVisualSurvivalApproach")) {
                command(client,"execute in "+sample.dimension()+" run structuredefectqa "+sample.id()+" "+(Integer.parseInt(sample.chunkX())*16)+" 80 "+(Integer.parseInt(sample.chunkZ())*16));
                Aetheria.LOGGER.info("[MiniBossApproachQA] survival approach waited 200 client ticks at {} start={},{}",sample.id(),sample.chunkX(),sample.chunkZ());
            }
            capture(client, "structure-" + sample.index() + "-" + sample.slug() + "-entrance.png");
            stage = 2;
        } else if (stage == 2) {
            teleport(client, sample, 1);
            stage = 3;
            waitTicks = 30;
        } else if (stage == 3) {
            capture(client, "structure-" + sample.index() + "-" + sample.slug() + "-interior.png");
            stage = 4;
        } else if (stage == 4) {
            if(Boolean.getBoolean("aetheria.structureVisualSurvivalApproach"))command(client,"gamemode spectator");
            teleport(client, sample, 2);
            stage = 5;
            waitTicks = 40;
        } else if (stage == 5) {
            capture(client, "structure-" + sample.index() + "-" + sample.slug() + "-exterior.png");
            stage = 6;
        } else {
            index++;
            stage = 0;
            waitTicks = 15;
            if (index % 10 == 0 || index == samples.size())
                Aetheria.LOGGER.info("[StructureVisualQA] progress={}/{}", index, samples.size());
            if (index == samples.size()) {
                finishPending = true;
                waitTicks = 40;
            }
        }
    }
}
