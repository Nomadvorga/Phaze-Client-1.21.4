package vorga.phazeclient.implement.cosmetics;

import net.minecraft.client.util.math.MatrixStack;

/** Optional vanilla-buffer fast path; decorated and modded consumers keep their normal vertex API. */
public interface CosmeticsBatchWriter {
    boolean phaze$writeCosmetics(float[] quads, MatrixStack.Entry transform, int light, int color);
}
