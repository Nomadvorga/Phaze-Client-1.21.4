package vorga.phazeclient.mixins;

import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import net.minecraft.client.render.FogShape;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.implement.features.modules.world.CustomFog;

@Mixin(BackgroundRenderer.class)
public class BackgroundRendererCustomFogMixin {

    @Unique
    private static boolean phaze$shouldntApplyCustomFog(Camera camera, BackgroundRenderer.FogType fogType) {
        CustomFog module = CustomFog.getInstance();
        return module == null || !module.appliesTo(camera, fogType == BackgroundRenderer.FogType.FOG_SKY);
    }

    @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true, require = 1)
    private static void phaze$getFogColor(Camera camera,
                                          float tickDelta,
                                          net.minecraft.client.world.ClientWorld world,
                                          int viewDistance,
                                          float skyDarkness,
                                          CallbackInfoReturnable<Vector4f> cir) {
        Vector4f vanilla = cir.getReturnValue();
        if (phaze$shouldntApplyCustomFog(camera, BackgroundRenderer.FogType.FOG_TERRAIN)) {
            return;
        }
        CustomFog module = CustomFog.getInstance();
        int rgb = module.getResolvedRgb();
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        cir.setReturnValue(new Vector4f(r, g, b, vanilla.w));
    }

    @Inject(method = "applyFog", at = @At("HEAD"), cancellable = true, require = 1)
    private static void phaze$applyFog(Camera camera,
                                       BackgroundRenderer.FogType fogType,
                                       Vector4f color,
                                       float viewDistance,
                                       boolean thickFog,
                                       float tickProgress,
                                       CallbackInfoReturnable<Fog> cir) {
        if (phaze$shouldntApplyCustomFog(camera, fogType)) {
            return;
        }
        cir.setReturnValue(phaze$buildCustomFog());
    }

    @Unique
    private static float clamp01(float v) {
        if (v < 0.0F) return 0.0F;
        if (v > 1.0F) return 1.0F;
        return v;
    }

    @Unique
    private static Fog phaze$buildCustomFog() {
        CustomFog module = CustomFog.getInstance();
        float distance = Math.max(2.0F, module.getDistance());
        float density = clamp01(module.getDensity());
        float start = distance * (1.0F - density);
        float end = distance;

        int rgb = module.getResolvedRgb();
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;

        return new Fog(start, end, FogShape.CYLINDER, r, g, b, 1.0F);
    }
}
