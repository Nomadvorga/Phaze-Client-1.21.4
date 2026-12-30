package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.hud.HudBuffer;
import vorga.phazeclient.api.system.draw.GuiProjection;
import vorga.phazeclient.api.system.snapshot.CardSnapshotCache;

/** Keeps native GUI vertices owned by the capture that submitted them. */
@Mixin(DrawContext.class)
public abstract class DrawContextCaptureMixin {
    @ModifyExpressionValue(method = {
            "draw()V",
            "fill(Lnet/minecraft/client/render/RenderLayer;IIIIII)V",
            "fillGradient(Lnet/minecraft/client/render/RenderLayer;IIIIIII)V",
            "fillWithLayer(Lnet/minecraft/client/render/RenderLayer;IIIII)V",
            "drawText(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;IIIZ)I",
            "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)I",
            "drawTexturedQuad(Ljava/util/function/Function;Lnet/minecraft/util/Identifier;IIIIFFFFI)V",
            "drawItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;IIII)V",
            "drawTooltip(Lnet/minecraft/client/font/TextRenderer;Ljava/util/List;IILnet/minecraft/client/gui/tooltip/TooltipPositioner;Lnet/minecraft/util/Identifier;)V",
            "draw(Ljava/util/function/Consumer;)V"
    }, at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/DrawContext;vertexConsumers:Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;", opcode = 180),
            require = 11, allow = 11)
    private VertexConsumerProvider.Immediate phaze$captureOwnedConsumers(VertexConsumerProvider.Immediate original) {
        return HudCapture.routeContext((DrawContext) (Object) this, original);
    }

    /** Native scissor coordinates follow the explicit HUD target, not the window. */
    @ModifyExpressionValue(method = "setScissor(Lnet/minecraft/client/gui/ScreenRect;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;getFramebufferHeight()I"),
            require = 1, allow = 1)
    private int phaze$captureScissorHeight(int original) {
        if (!GuiProjection.hasTargetSize() || !HudCapture.isActive()
                || CardSnapshotCache.getActiveCaptureFramebuffer() != null) return original;
        Framebuffer target = HudBuffer.getActiveCaptureFramebuffer();
        return target == null ? original : target.textureHeight;
    }
}
