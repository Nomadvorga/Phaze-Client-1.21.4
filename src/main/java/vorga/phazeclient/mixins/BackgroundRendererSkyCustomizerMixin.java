package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.other.SkyCustomizer;

@Mixin(value = BackgroundRenderer.class, priority = 900)
public abstract class BackgroundRendererSkyCustomizerMixin {

    @ModifyReturnValue(method = "getFogColor", at = @At("RETURN"))
    private static Vector4f phaze$tintFogColor(Vector4f vanilla, Camera camera, float tickDelta, ClientWorld world,
                                               int viewDistance, float skyDarkness) {
        if (vanilla == null) {
            return vanilla;
        }
        if (camera != null) {
            switch (camera.getSubmersionType()) {
                case WATER:
                case LAVA:
                case POWDER_SNOW:
                    return vanilla;
                default:
                    break;
            }
            if (camera.getFocusedEntity() instanceof LivingEntity living
                    && (living.hasStatusEffect(StatusEffects.BLINDNESS)
                    || living.hasStatusEffect(StatusEffects.DARKNESS))) {
                return vanilla;
            }
        }

        int r = clamp255(Math.round(vanilla.x * 255.0F));
        int g = clamp255(Math.round(vanilla.y * 255.0F));
        int b = clamp255(Math.round(vanilla.z * 255.0F));
        int incoming = 0xFF000000 | (r << 16) | (g << 8) | b;

        int working = incoming;
        SkyCustomizer module = SkyCustomizer.getInstance();
        if (module != null && module.isEnabled()) {
            float brightness = world != null ? world.getSkyBrightness(tickDelta) : 0.5F;
            working = module.applyToSky(incoming, brightness);
        }

        vanilla.x = ((working >> 16) & 0xFF) / 255.0F;
        vanilla.y = ((working >> 8) & 0xFF) / 255.0F;
        vanilla.z = (working & 0xFF) / 255.0F;
        return vanilla;
    }

    private static int clamp255(int v) {
        if (v < 0) return 0;
        if (v > 255) return 255;
        return v;
    }
}
