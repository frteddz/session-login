package com.sessionlogin;

import net.fabricmc.api.ClientModInitializer;

public final class SessionLogin implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AccountStore.load();
    }
}
