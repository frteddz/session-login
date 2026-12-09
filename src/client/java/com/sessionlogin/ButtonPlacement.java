package com.sessionlogin;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

public final class ButtonPlacement {
    private static final int MARGIN = 4;

    private ButtonPlacement() {
    }

    public static int[] find(Screen screen, int buttonWidth, int buttonHeight) {
        int[][] spots = {
                {MARGIN, MARGIN},
                {screen.width - buttonWidth - MARGIN, MARGIN},
                {MARGIN, screen.height - buttonHeight - MARGIN},
                {screen.width - buttonWidth - MARGIN, screen.height - buttonHeight - MARGIN},
                {MARGIN, MARGIN + 24},
                {screen.width - buttonWidth - MARGIN, MARGIN + 24},
                {screen.width / 2 - buttonWidth / 2, MARGIN}
        };
        for (int[] spot : spots) {
            if (!overlaps(screen, spot[0], spot[1], buttonWidth, buttonHeight)) {
                return spot;
            }
        }
        return spots[0];
    }

    private static boolean overlaps(Screen screen, int x, int y, int width, int height) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) {
                boolean horizontal = x < widget.getX() + widget.getWidth() + 2 && x + width + 2 > widget.getX();
                boolean vertical = y < widget.getY() + widget.getHeight() + 2 && y + height + 2 > widget.getY();
                if (horizontal && vertical) {
                    return true;
                }
            }
        }
        return false;
    }
}
