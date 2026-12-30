package vorga.phazeclient.mixins.sodiumextra;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.overlay.FakeFps;

/** Sodium Extra0.6.1 displays current FPS directly; its native tick handler owns min/avg/max. */
@Mixin(targets = "me.flashyreese.mods.sodiumextra.client.gui.SodiumExtraHud", remap = false)
public abstract class SodiumExtraHudMixin {
    @ModifyExpressionValue(method = "onStartTick", at = @At(value = "INVOKE",
            target = "Lme/flashyreese/mods/sodiumextra/mixin/gui/MinecraftClientAccessor;getFPS()I", remap = false), require = 1, remap = false)
    private int phaze$fakeCurrentFps(int actual) {
        FakeFps module = FakeFps.getInstance();
        return module != null && module.isEnabled() ? module.getFakeFps() : actual;
    }
}
