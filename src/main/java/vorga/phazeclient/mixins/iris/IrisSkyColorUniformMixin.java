package vorga.phazeclient.mixins.iris;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.world.SkyCustomizer;

@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisSkyColorUniformMixin {

    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"), remap = false, require = 1)
    private static Vector3d phaze$tintIrisSkyColor(Vector3d vanilla) {
        if (vanilla == null) {
            return vanilla;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return vanilla;
        ClientWorld world = mc.world;
        if (world == null) return vanilla;

        int r = clamp255((int) Math.round(vanilla.x * 255.0));
        int g = clamp255((int) Math.round(vanilla.y * 255.0));
        int b = clamp255((int) Math.round(vanilla.z * 255.0));
        int incoming = 0xFF000000 | (r << 16) | (g << 8) | b;

        int working = incoming;
        SkyCustomizer module = SkyCustomizer.getInstance();
        if (module != null && module.isEnabled()) {
            float brightness = world.getSkyBrightness(1.0F);
            working = module.applyToSky(incoming, brightness);
        }

        return new Vector3d(
                ((working >> 16) & 0xFF) / 255.0,
                ((working >> 8) & 0xFF) / 255.0,
                (working & 0xFF) / 255.0
        );
    }

    private static int clamp255(int v) {
        if (v < 0) return 0;
        if (v > 255) return 255;
        return v;
    }
}
