package client.mini;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class MiniClient implements ClientModInitializer {
    static boolean hud = true;
    static boolean fullbright = false;
    static boolean autoSprint = false;
    static boolean debrisFinder = false;

    private BlockPos debris;
    private int scanTimer;

    private KeyMapping menuKey;
    private KeyMapping zoomKey;
    private Integer oldFov;
    private boolean gaveNightVision;

    @Override
    public void onInitializeClient() {
        menuKey = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("Menü öffnen", InputConstants.KEY_RSHIFT, KeyMapping.Category.MISC));
        zoomKey = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("Zoom", InputConstants.KEY_C, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("miniclient", "hud"),
            (graphics, delta) -> drawHud(graphics));
    }

    private void tick(Minecraft mc) {
        while (menuKey.consumeClick()) {
            if (mc.gui.screen() == null) mc.gui.setScreen(new MenuScreen());
        }

        // Zoom
        if (zoomKey.isDown() && oldFov == null) {
            oldFov = mc.options.fov().get();
            mc.options.fov().set(30);
        } else if (!zoomKey.isDown() && oldFov != null) {
            mc.options.fov().set(oldFov);
            oldFov = null;
        }

        LocalPlayer player = mc.player;
        if (player == null) {
            gaveNightVision = false;
            return;
        }

        // Ancient-Debris-Suche alle 2 Sekunden
        if (debris != null && !player.level().getBlockState(debris).is(Blocks.ANCIENT_DEBRIS)) {
            debris = null;
            scanTimer = 0;
        }
        if (!debrisFinder && !Miner.active) {
            debris = null;
            scanTimer = 0;
        } else if (--scanTimer <= 0) {
            debris = findDebris(player);
            scanTimer = 40;
        }

        Miner.tick(mc, debris);

        // Fullbright: Nachtsicht nur auf deinem Client
        if (fullbright) {
            if (gaveNightVision || !player.hasEffect(MobEffects.NIGHT_VISION)) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
                gaveNightVision = true;
            }
        } else if (gaveNightVision) {
            player.removeEffect(MobEffects.NIGHT_VISION);
            gaveNightVision = false;
        }

        // Auto-Sprint
        if (autoSprint && mc.options.keyUp.isDown() && !player.isShiftKeyDown()
                && !player.horizontalCollision && player.getFoodData().getFoodLevel() > 6) {
            player.setSprinting(true);
        }
    }

    private BlockPos findDebris(LocalPlayer player) {
        BlockPos center = player.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        for (int x = -32; x <= 32; x++) {
            for (int z = -32; z <= 32; z++) {
                for (int y = 8; y <= 119; y++) {
                    pos.set(center.getX() + x, y, center.getZ() + z);
                    if (!player.level().getBlockState(pos).is(Blocks.ANCIENT_DEBRIS)) continue;
                    double distance = pos.distSqr(center);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos.immutable();
                    }
                }
            }
        }
        return best;
    }

    private void drawHud(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!hud || player == null) return;

        int y = 4;
        graphics.text(mc.font, "FPS: " + mc.getFps(), 4, y, 0xFFFFFFFF);
        y += 10;
        graphics.text(mc.font, String.format("XYZ: %.0f / %.0f / %.0f",
            Math.floor(player.getX()), Math.floor(player.getY()), Math.floor(player.getZ())), 4, y, 0xFFFFFFFF);

        if (debrisFinder) {
            y += 10;
            String text = "Debris: nichts in der Nähe";
            if (debris != null) {
                int meters = (int) Math.sqrt(debris.distSqr(player.blockPosition()));
                text = "Debris: " + debris.getX() + " / " + debris.getY() + " / " + debris.getZ()
                    + " (" + meters + " Blöcke)";
            }
            graphics.text(mc.font, text, 4, y, 0xFFFFAA00);
        }

        if (!Miner.status.isEmpty()) {
            y += 10;
            graphics.text(mc.font, Miner.status, 4, y, 0xFFFFAA00);
        }

        String[] names = {"Helm", "Brust", "Hose", "Schuhe"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = player.getItemBySlot(slots[i]);
            if (stack.isEmpty() || !stack.isDamageableItem()) continue;
            y += 10;
            int left = stack.getMaxDamage() - stack.getDamageValue();
            graphics.text(mc.font, names[i] + ": " + left, 4, y, 0xFFFFFFFF);
        }
    }
}
