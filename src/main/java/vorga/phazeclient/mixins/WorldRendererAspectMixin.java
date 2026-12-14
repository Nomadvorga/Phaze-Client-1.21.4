package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.other.AspectRatio;

/** Vanilla caches visible chunks at fixed yaw and pitch. Sodium replaces setupTerrain. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererAspectMixin {
    @Unique private float phaze$lastAspectOverride;

    @ModifyExpressionValue(method = "setupTerrain", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/ChunkRenderingDataPreparer;method_52836()Z"))
    private boolean phaze$refreshVisibleChunks(boolean dirty) {
        AspectRatio aspect = AspectRatio.getInstance();
        float ratio = aspect.isEnabled() ? aspect.getRatio() : 0.0F;
        if (ratio == phaze$lastAspectOverride) return dirty;
        phaze$lastAspectOverride = ratio;
        return true;
    }
}
