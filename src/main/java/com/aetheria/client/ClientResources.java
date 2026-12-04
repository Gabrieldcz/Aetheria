package com.aetheria.client;

import com.aetheria.network.ResourcesSyncPayload;

/**
 * Ultimo estado de recursos recebido do servidor.
 *
 * <p>Cache de exibicao, nao fonte de verdade: se estiver defasado, o pior que acontece e
 * o HUD mostrar um numero velho por 200 ms. Toda decisao de jogo continua no servidor.</p>
 */
public final class ClientResources {

    private static volatile ResourcesSyncPayload latest =
            new ResourcesSyncPayload(100.0, 100.0, 50.0, 50.0);

    public static void update(ResourcesSyncPayload payload) {
        latest = payload;
    }

    public static ResourcesSyncPayload get() {
        return latest;
    }

    private ClientResources() {
    }
}
