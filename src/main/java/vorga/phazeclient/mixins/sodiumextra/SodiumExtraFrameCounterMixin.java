package vorga.phazeclient.mixins.sodiumextra;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import vorga.phazeclient.implement.features.modules.overlay.FakeFps;

// Sodium Extra's config plugin creates ClientTickHandler before Mixin prepares targets.
// Intercept its three displayed results in the later-loaded HUD instead.
@Mixin(targets = "me.flashyreese.mods.sodiumextra.client.gui.SodiumExtraHud", remap = false)
public class SodiumExtraFrameCounterMixin {

    @Unique
    private static int phaze$fakeFpsOrMinusOne() {
        FakeFps module = FakeFps.getInstance();
        if (module == null || !module.isEnabled()) {
            return -1;
        }
        return module.getFakeFps();
    }

    @ModifyExpressionValue(method = "onStartTick", at = @At(value = "INVOKE",
            target = "Lme/flashyreese/mods/sodiumextra/client/ClientTickHandler;getHighestFps()I", remap = false),
            require = 1, allow = 1, remap = false)
    private int phaze$fakeHighestFps(int actual) {
        int fake = phaze$fakeFpsOrMinusOne();
        return fake >= 0 ? fake : actual;
    }

    @ModifyExpressionValue(method = "onStartTick", at = @At(value = "INVOKE",
            target = "Lme/flashyreese/mods/sodiumextra/client/ClientTickHandler;getAverageFps()I", remap = false),
            require = 1, allow = 1, remap = false)
    private int phaze$fakeAverageFps(int actual) {
        int fake = phaze$fakeFpsOrMinusOne();
        return fake >= 0 ? fake : actual;
    }

    @ModifyExpressionValue(method = "onStartTick", at = @At(value = "INVOKE",
            target = "Lme/flashyreese/mods/sodiumextra/client/ClientTickHandler;getLowestFps()I", remap = false),
            require = 1, allow = 1, remap = false)
    private int phaze$fakeLowestFps(int actual) {
        int fake = phaze$fakeFpsOrMinusOne();
        return fake >= 0 ? fake : actual;
    }

}
