package vorga.phazeclient.mixins;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.features.modules.other.HitboxCustomizer;
import vorga.phazeclient.util.HitboxRenderUtil;

@Mixin(WorldRenderer.class)
public class EntityRendererHitboxMixin {

    @Inject(
        method = "method_3956",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void phaze$renderCustomHitbox(MatrixStack matrices, VertexConsumer vertices, Entity entity, float tickDelta, float red, float green, float blue, CallbackInfo ci) {
        HitboxCustomizer module = HitboxCustomizer.getInstance();
        
        if (module.isEnabled()) {
            HitboxRenderUtil.drawBox(matrices, vertices, entity, tickDelta);
            ci.cancel();
        }
    }
}
