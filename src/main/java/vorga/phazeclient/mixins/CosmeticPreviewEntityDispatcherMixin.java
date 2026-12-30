package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.cosmetics.CosmeticPlayerPreviewRenderer;

/** Retain the native21 dispatcher effects while avoiding shared world-state capture for owned GUI pixels. */
@Mixin(EntityRenderDispatcher.class)
public abstract class CosmeticPreviewEntityDispatcherMixin implements CosmeticPlayerPreviewRenderer.DispatcherState {
    @org.spongepowered.asm.mixin.gen.Accessor("renderShadows")
    public abstract boolean phaze$previewRenderShadows();

    @WrapOperation(method = "render(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/EntityRenderer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderer;getAndUpdateRenderState(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;"), require = 1)
    private EntityRenderState phaze$retainOwnedPreviewState(EntityRenderer<?, ?> renderer, Entity entity,
            float tickDelta, Operation<EntityRenderState> original) {
        EntityRenderState retained = CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, entity);
        return retained == null ? original.call(renderer, entity, tickDelta) : retained;
    }
}
