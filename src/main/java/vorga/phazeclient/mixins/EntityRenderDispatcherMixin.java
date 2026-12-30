package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.nametag.NametagBlurStorage;
import vorga.phazeclient.api.system.render.IrisCompat;
import vorga.phazeclient.api.system.render.Render3DUtil;
import vorga.phazeclient.api.system.render.WorldOverlayRenderer;
import vorga.phazeclient.implement.features.modules.overlay.HitboxCustomizer;
import vorga.phazeclient.util.HitboxRenderStats;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Inject(method = "render(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/EntityRenderer;)V", at = @At("HEAD"))
    private void startNametagBatching(CallbackInfo ci) {
        NametagBlurStorage.setEnabled(true);
        NametagBlurStorage.clear();
    }

    @WrapOperation(method = "renderHitbox", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/render/VertexRendering;drawBox(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/util/math/Box;FFFF)V"), require = 1)
    private static void phaze$redirectHitboxRender(MatrixStack matrices, VertexConsumer vertices, Box box,
            float red, float green, float blue, float alpha, Operation<Void> original,
            @Local(argsOnly = true) Entity entity) {
        HitboxCustomizer module = HitboxCustomizer.getInstance();
        if (module == null || !module.isEnabled() || !WorldOverlayRenderer.isRecording()) {
            original.call(matrices, vertices, box, red, green, blue, alpha);
            return;
        }
        if (IrisCompat.isShadowPass()) return;
        int color = module.getHitboxColor();
        if (module.redInReach.isValue() && phaze$isCrosshairTarget(entity)) color = module.reachColor.getColor();
        Render3DUtil.drawBox(matrices, box, color, module.isFillEnabled() ? module.getFillOpacity() : 0,
                module.outlineThickness.getValue(), true);
        HitboxRenderStats.recordCustomStyle();
        // Native server debug calls this same method with green instead of white.
        HitboxRenderStats.recordMainBox(entity.getId(), red == 0 && green == 1 && blue == 0);
    }

    @WrapOperation(method = "renderHitbox", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/render/VertexRendering;drawVector(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lorg/joml/Vector3f;Lnet/minecraft/util/math/Vec3d;I)V"), require = 1)
    private static void phaze$hideVanillaLookLine(MatrixStack matrices, VertexConsumer vertices,
            Vector3f from, Vec3d direction, int color, Operation<Void> original) {
        HitboxCustomizer module = HitboxCustomizer.getInstance();
        if (module != null && module.isEnabled() && !module.showLookLine.isValue()) return;
        original.call(matrices, vertices, from, direction, color);
    }

    @WrapOperation(method = "renderHitbox", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/render/VertexRendering;drawBox(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;DDDDDDFFFF)V"), require = 1)
    private static void phaze$hideVanillaEyeLineBox(MatrixStack matrices, VertexConsumer vertices,
            double x1, double y1, double z1, double x2, double y2, double z2,
            float red, float green, float blue, float alpha, Operation<Void> original) {
        HitboxCustomizer module = HitboxCustomizer.getInstance();
        if (module != null && module.isEnabled() && !module.showLookLine.isValue()) return;
        original.call(matrices, vertices, x1, y1, z1, x2, y2, z2, red, green, blue, alpha);
    }

    private static boolean phaze$isCrosshairTarget(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() != null && hit.getEntity().getId() == entity.getId();
    }
}
