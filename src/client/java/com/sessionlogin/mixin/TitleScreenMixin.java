package com.sessionlogin.mixin;

import com.sessionlogin.AccountsScreen;
import com.sessionlogin.ButtonPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void sessionLoginButton(CallbackInfo ci) {
        int[] spot = ButtonPlacement.find(this, 96, 20);
        addRenderableWidget(Button.builder(Component.literal("Session Login"), button ->
                        Minecraft.getInstance().setScreen(new AccountsScreen(this)))
                .bounds(spot[0], spot[1], 96, 20)
                .build());
    }
}
