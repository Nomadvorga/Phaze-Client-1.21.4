package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.features.modules.world.CustomFog;

@Mixin(SkyRendering.class)
public abstract class WorldRendererSkyDomeTintMixin {
    @Inject(method = "renderGlowingSky", at = @At("HEAD"), cancellable = true, require = 1)
    private void phaze$suppressSunriseGlow(CallbackInfo callback) {
        CustomFog module = CustomFog.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();
        if (module != null && client != null && client.gameRenderer != null
                && module.appliesTo(client.gameRenderer.getCamera(), true)) {
            callback.cancel();
        }
    }
}
