package vorga.phazeclient.mixins;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Snapshot access for scoped native cosmetic-preview lighting restoration. */
@Mixin(RenderSystem.class)
public interface CosmeticsRenderSystemAccessor {
    @Accessor("shaderLightDirections")
    static Vector3f[] phaze$getShaderLightDirections() {
        throw new AssertionError("Mixin accessor was not transformed");
    }
}
