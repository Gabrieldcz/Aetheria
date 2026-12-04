package com.aetheria.client;

import com.aetheria.network.TreeSyncPayload;

import java.util.List;

/** Estado da arvore recebido do servidor. Cache de exibicao, nao fonte de verdade. */
public final class ClientTree {

    private static volatile TreeSyncPayload latest = new TreeSyncPayload(0, 1, List.of());

    public static void update(TreeSyncPayload payload) {
        latest = payload;
    }

    public static TreeSyncPayload get() {
        return latest;
    }

    private ClientTree() {
    }
}
