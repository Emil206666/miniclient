package client.mini;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    public MenuScreen() {
        super(Component.literal("MiniClient"));
    }

    @Override
    protected void init() {
        toggle(0, "HUD", () -> MiniClient.hud, () -> MiniClient.hud = !MiniClient.hud);
        toggle(1, "Fullbright", () -> MiniClient.fullbright, () -> MiniClient.fullbright = !MiniClient.fullbright);
        toggle(2, "Auto-Sprint", () -> MiniClient.autoSprint, () -> MiniClient.autoSprint = !MiniClient.autoSprint);
        toggle(3, "Debris-Suche", () -> MiniClient.debrisFinder, () -> MiniClient.debrisFinder = !MiniClient.debrisFinder);
        toggle(4, "Auto-Abbau", () -> Miner.active, () -> Miner.active = !Miner.active);
    }

    private void toggle(int row, String name, BooleanSupplier state, Runnable flip) {
        addRenderableWidget(Button.builder(label(name, state), button -> {
            flip.run();
            button.setMessage(label(name, state));
        }).bounds(width / 2 - 75, height / 2 - 36 + row * 24, 150, 20).build());
    }

    private static Component label(String name, BooleanSupplier state) {
        return Component.literal(name + ": " + (state.getAsBoolean() ? "AN" : "AUS"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
