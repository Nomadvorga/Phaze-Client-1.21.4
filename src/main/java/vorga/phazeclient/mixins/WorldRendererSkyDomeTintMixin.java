package vorga.phazeclient.mixins;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vorga.phazeclient.implement.features.modules.other.SkyCustomizer;

@Mixin(value = SkyRendering.class, priority = 1500)
public abstract class WorldRendererSkyDomeTintMixin {

    @Redirect(
            method = "renderSky(FFF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V",
                    ordinal = 0
            )
    )
    private void phaze$tintSkyDome(float red, float green, float blue, float alpha) {
        int rr = clamp255(Math.round(red * 255.0F));
        int gg = clamp255(Math.round(green * 255.0F));
        int bb = clamp255(Math.round(blue * 255.0F));
        int working = 0xFF000000 | (rr << 16) | (gg << 8) | bb;

        SkyCustomizer module = SkyCustomizer.getInstance();
        if (module != null && module.isEnabled()) {
            net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
            float skyBrightness = 0.5F;
            if (mc != null && mc.world != null) {
                skyBrightness = mc.world.getSkyBrightness(1.0F);
            }
            working = module.applyToSky(working, skyBrightness);
        }

        float tr = ((working >> 16) & 0xFF) / 255.0F;
        float tg = ((working >> 8) & 0xFF) / 255.0F;
        float tb = (working & 0xFF) / 255.0F;
        RenderSystem.setShaderColor(tr, tg, tb, alpha);
    }

    private static int clamp255(int v) {
        if (v < 0) return 0;
        if (v > 255) return 255;
        return v;
    }
}
