package vorga.phazeclient.test.exordium.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Test-only mount-health bridge; invokes the native renderer with the original context. */
@Mixin(InGameHud.class)
public abstract class ExordiumNamedHealthBridgeMixin {
    @Shadow private void renderMountHealth(DrawContext context) { throw new AssertionError(); }

    public void method_1741(DrawContext context) { renderMountHealth(context); }
}
