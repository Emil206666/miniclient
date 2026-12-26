package client.mini;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class Miner {
    static boolean active = false;
    static String status = "";

    private static boolean wasActive = false;
    private static Direction explore;
    // Der aktuelle Schritt wird erst beendet, bevor der nächste geplant wird
    private static BlockPos next;
    private static List<BlockPos> cells;
    private static boolean jump;
    private static int ticksOnStep;

    static void tick(Minecraft mc, BlockPos debris) {
        LocalPlayer player = mc.player;
        if (!active || player == null) {
            if (wasActive) {
                release(mc);
                wasActive = false;
                next = null;
                active = false;
            }
            return;
        }
        if (!wasActive) {
            wasActive = true;
            explore = player.getDirection();
            next = null;
            status = "Auto-Abbau läuft";
        }
        if (mc.gui.screen() != null) {
            release(mc);
            return;
        }
        if (player.getHealth() < 12) {
            stop(mc, "wenig Leben");
            return;
        }

        Level level = player.level();
        BlockPos feet = player.blockPosition();

        if (next != null && player.onGround() && feet.equals(next)) next = null;
        if (next == null && !plan(mc, level, player, feet, debris)) return;

        if (++ticksOnStep > 300) {
            stop(mc, "komme nicht weiter");
            return;
        }

        for (BlockPos pos : cells) {
            // Vor jedem Block erneut auf Lava prüfen
            if (nearLava(level, pos)) {
                stop(mc, "Lava in der Nähe");
                return;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty()) continue;
            if (state.getDestroySpeed(level, pos) < 0) {
                stop(mc, "Block ist nicht abbaubar");
                return;
            }
            mc.options.keyUp.setDown(false);
            mc.options.keyJump.setDown(false);
            lookAt(player, Vec3.atCenterOf(pos));
            mc.options.keyAttack.setDown(true);
            return;
        }

        mc.options.keyAttack.setDown(false);
        Vec3 goal = Vec3.atCenterOf(next);
        lookAt(player, new Vec3(goal.x, player.getEyeY(), goal.z));
        mc.options.keyUp.setDown(true);
        mc.options.keyJump.setDown(jump && player.getY() < next.getY());
    }

    private static boolean plan(Minecraft mc, Level level, LocalPlayer player, BlockPos feet, BlockPos debris) {
        release(mc);
        if (!player.onGround()) return false;

        int dx = 0, dy = 0, dz = 0;
        Direction dir = explore;
        if (debris != null) {
            dx = debris.getX() - feet.getX();
            dy = debris.getY() - feet.getY();
            dz = debris.getZ() - feet.getZ();
            if (Math.abs(dx) >= Math.abs(dz) && dx != 0) dir = dx > 0 ? Direction.EAST : Direction.WEST;
            else if (dz != 0) dir = dz > 0 ? Direction.SOUTH : Direction.NORTH;
            else dir = player.getDirection();
            status = "Auto-Abbau: grabe zum Debris";
        } else {
            status = "Auto-Abbau: suche (grabe geradeaus)";
        }

        BlockPos ahead = feet.relative(dir);
        boolean up = dy >= 1 && !level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty();
        boolean down = dy <= -1;

        cells = new ArrayList<>();
        if (up) {
            cells.add(feet.above(2));
            cells.add(ahead.above(2));
            cells.add(ahead.above());
            next = ahead.above();
        } else if (down) {
            cells.add(ahead.above());
            cells.add(ahead);
            cells.add(ahead.below());
            next = ahead.below();
        } else {
            cells.add(ahead.above());
            cells.add(ahead);
            next = ahead;
        }
        jump = up;
        ticksOnStep = 0;

        BlockPos floor = next.below();
        if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
            stop(mc, "Abgrund oder Lava voraus");
            return false;
        }
        return true;
    }

    private static boolean nearLava(Level level, BlockPos pos) {
        if (level.getBlockState(pos).is(Blocks.LAVA)) return true;
        for (Direction side : Direction.values()) {
            if (level.getBlockState(pos.relative(side)).is(Blocks.LAVA)) return true;
        }
        return false;
    }

    private static void lookAt(LocalPlayer player, Vec3 target) {
        Vec3 d = target.subtract(player.getEyePosition());
        player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
    }

    private static void release(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keyAttack.setDown(false);
    }

    private static void stop(Minecraft mc, String reason) {
        release(mc);
        active = false;
        wasActive = false;
        next = null;
        status = "Auto-Abbau gestoppt: " + reason;
    }
}
