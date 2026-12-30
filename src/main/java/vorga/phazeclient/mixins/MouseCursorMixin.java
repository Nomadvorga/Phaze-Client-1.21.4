package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

@Mixin(Mouse.class)
public abstract class MouseCursorMixin {

    @Inject(method = "onMouseScroll", at = @At("HEAD"), require = 1)
    private void phaze$cursorOnScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.currentScreen == null) {
            return;
        }
        CursorManager.notifyScroll(horizontal, vertical);
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void phaze$cursorOnMouseButton(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == GLFW.GLFW_RELEASE && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            CursorManager.endDrag();
        }
    }
}
