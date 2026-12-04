package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;

/** Roda e espera a auditoria de spawn natural no servidor real isolado. */
public final class EcologyPopulationSmokeTest {
    private static final String QA_SERVER_ADDRESS = System.getProperty("aetheria.ecologySpawnServer", "127.0.0.1:25609");
    private static final String SITE = System.getProperty("aetheria.ecologySpawnSite", "144,72,-736").replace(',', ' ');
    private static final int TIMEOUT_TICKS=Integer.getInteger("aetheria.ecologySpawnClientTimeout",7200);
    private int tick;
    private int disconnectedTicks;
    private boolean connectionAttempted;
    private boolean auditRequested;
    private int auditTicks;

    public void tick(MinecraftClient client) {
        tick++;
        if (client.player == null) {
            if (auditRequested && ++disconnectedTicks > 40) {
                Aetheria.LOGGER.info("[EcologySpawnQA] clientObservedServerShutdownAfterAudit=PASS");
                client.scheduleStop();
            } else if (!connectionAttempted && tick >= 20) {
                connectionAttempted = true;
                var parent = client.currentScreen == null ? new TitleScreen() : client.currentScreen;
                ConnectScreen.connect(parent, client, ServerAddress.parse(QA_SERVER_ADDRESS),
                        new ServerInfo("Aetheria QA", QA_SERVER_ADDRESS, ServerInfo.ServerType.OTHER), false, null);
                Aetheria.LOGGER.info("[EcologySpawnQA] clientStartedLocalServerConnection address={}", QA_SERVER_ADDRESS);
            } else if (tick > TIMEOUT_TICKS+100) {
                Aetheria.LOGGER.error("[EcologySpawnQA] clientTimedOutWaitingForAuditServer");
                client.scheduleStop();
            }
            return;
        }
        disconnectedTicks = 0;
        if (!auditRequested && tick >= 20) {
            client.setScreen(null);
            client.getNetworkHandler().sendChatCommand("ecologyspawnqa start " + SITE);
            auditRequested = true;
            Aetheria.LOGGER.info("[EcologySpawnQA] clientRequestedNaturalSpawnAudit");
        }
        if(auditRequested&&Boolean.getBoolean("aetheria.ecologySpawnCapture")) {
            auditTicks++;
            if(auditTicks==780||auditTicks==3180){client.setScreen(null);client.player.setPitch(28);}
            if(auditTicks==800||auditTicks==3200) {
                client.inGameHud.getChatHud().clear(false);
                String name=auditTicks==800?"ecology-natural-day.png":"ecology-natural-night.png";
                net.minecraft.client.util.ScreenshotRecorder.saveScreenshot(client.runDirectory,name,client.getFramebuffer(),
                        message->Aetheria.LOGGER.info("[EcologySpawnQA] capture={}",message.getString()));
            }
        }
        if (tick > TIMEOUT_TICKS) {
            Aetheria.LOGGER.error("[EcologySpawnQA] clientTimedOutWhileServerWasStillConnected");
            client.getNetworkHandler().sendChatCommand("stop");
            client.scheduleStop();
        }
    }
}
