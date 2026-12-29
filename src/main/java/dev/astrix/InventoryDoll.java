package dev.astrix;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;

/** В обычном инвентаре игра сама рисует персонажа, поэтому добавляем его только в остальные окна. */
public final class InventoryDoll {
    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?>) || screen instanceof InventoryScreen
                    || screen instanceof CreativeInventoryScreen) return;
            ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) -> {
                if (!Config.on("Inventory Doll") || client.player == null) return;
                int x = 6, y = height / 2 - 50;
                Ui.panel(context, x, y, 56, 100);
                InventoryScreen.drawEntity(context, x + 2, y + 4, x + 54, y + 96, 38, 0.0625f,
                        mouseX, mouseY, client.player);
            });
        });
    }
}
