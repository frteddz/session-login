package com.sessionlogin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AddAccountScreen extends Screen {
    private final AccountsScreen parent;
    private int mode;
    private EditBox field;
    private String message = "";

    public AddAccountScreen(AccountsScreen parent) {
        super(Component.literal("Add account"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int row = height / 2 - 60;

        addRenderableWidget(Button.builder(Component.literal("Minecraft token"), button -> setMode(0))
                .bounds(center - 170, row, 110, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Microsoft token"), button -> setMode(1))
                .bounds(center - 55, row, 110, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Refresh token"), button -> setMode(2))
                .bounds(center + 60, row, 110, 20)
                .build());

        field = new EditBox(font, center - 200, height / 2 - 20, 400, 20, Component.literal("Token"));
        field.setMaxLength(8192);
        field.setHint(Component.literal(hint()));
        addRenderableWidget(field);

        addRenderableWidget(Button.builder(Component.literal("Add"), button -> add())
                .bounds(center - 100, height / 2 + 16, 200, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> minecraft.setScreen(parent))
                .bounds(center - 100, height / 2 + 42, 200, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFFFF);
        graphics.drawCenteredString(font, hint(), width / 2, height / 2 - 34, 0xFFAAAAAA);
        if (!message.isEmpty()) {
            graphics.fill(width / 2 - 170, height / 2 + 64, width / 2 + 170, height / 2 + 82, 0xD0000000);
            graphics.drawCenteredString(font, message, width / 2, height / 2 + 68, 0xFFFF8888);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private void setMode(int mode) {
        this.mode = mode;
        field.setHint(Component.literal(hint()));
    }

    private String hint() {
        return switch (mode) {
            case 1 -> "Paste a Microsoft access token";
            case 2 -> "Paste a Microsoft refresh token";
            default -> "Paste a Minecraft access token";
        };
    }

    private void add() {
        String token = field.getValue().trim();
        if (token.isEmpty()) {
            message = "Paste a token first.";
            return;
        }
        message = "Looking up the account";
        SessionActions.resolve(token, parent::addAccount, error -> message = error);
    }
}
