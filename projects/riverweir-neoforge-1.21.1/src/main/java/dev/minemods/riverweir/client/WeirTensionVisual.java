package dev.minemods.riverweir.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;

public final class WeirTensionVisual {
    private WeirTensionVisual() {}

    public static void pulse(Level level, BlockPos pos, int side) {
        if (!(level instanceof ClientLevel client)) return;
        double normal = side >= 0 ? 1.0 : -1.0;
        for (int i = 0; i < 5; i++) {
            double along = (i - 2) * 0.13;
            double x = pos.getX() + 0.5 + (normal * 0.53);
            double y = pos.getY() + 0.35 + (i % 2) * 0.22;
            double z = pos.getZ() + 0.5 + along;
            client.addParticle(ParticleTypes.BUBBLE, x, y, z, -normal * 0.025, 0.015, 0.0);
        }
    }
}
