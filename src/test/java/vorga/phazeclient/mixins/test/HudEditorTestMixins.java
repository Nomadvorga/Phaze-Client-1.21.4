package vorga.phazeclient.mixins.test;

import net.minecraft.client.gui.DrawContext;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.text.OrderedText;
import org.joml.Matrix4f;
import vorga.phazeclient.implement.hud.HudTextDrawClientProbe;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.api.system.hud.BatchedHudBuffer;
import vorga.phazeclient.api.system.hud.HudBuffer;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.shape.implement.Blur;
import vorga.phazeclient.implement.features.modules.hud.HudEditorProbe;
import vorga.phazeclient.implement.hud.PaperDollRenderer;

public final class HudEditorTestMixins {
    private HudEditorTestMixins() {}

    @Mixin(value = BatchedHudBuffer.class, remap = false)
    public abstract static class Batch {
        @Inject(method = "openCapture()Lvorga/phazeclient/api/system/hud/HudCapture;", at = @At("RETURN"))
        private void capture(CallbackInfoReturnable<HudCapture> cir) {
            if (cir.getReturnValue() != null) HudEditorProbe.capture(false);
        }
    }

    @Mixin(value = HudBuffer.class, remap = false)
    public abstract static class Child {
        @Inject(method = "openCapture()Lvorga/phazeclient/api/system/hud/HudCapture;", at = @At("RETURN"))
        private void capture(CallbackInfoReturnable<HudCapture> cir) {
            if (cir.getReturnValue() != null && HudEditorProbe.recording
                    && (Object) this == vorga.phazeclient.implement.hud.HudStateProbe.editedBuffer()) HudEditorProbe.capture(true);
        }
    }

    @Mixin(DrawContext.class)
    public abstract static class TextSubmissions {
        @WrapOperation(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)I",
                at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;draw(Lnet/minecraft/text/OrderedText;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/font/TextRenderer$TextLayerType;II)I"),
                require = 1, allow = 1)
        private int text(TextRenderer renderer, OrderedText text, float x, float y, int color, boolean shadow,
                         Matrix4f pose, VertexConsumerProvider consumers, TextRenderer.TextLayerType layer,
                         int background, int light, Operation<Integer> original) {
            int result = original.call(renderer, text, x, y, color, shadow, pose, consumers, layer, background, light);
            HudTextDrawClientProbe.nativeText((DrawContext) (Object) this, text, consumers);
            return result;
        }
    }

    @Mixin(value = HudCapture.class, remap = false)
    public abstract static class TextRoutes {
        @Shadow private static HudCapture active;

        @Inject(method = "routeContext(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;)Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;",
                at = @At("RETURN"), require = 3, allow = 3)
        private static void route(DrawContext context, VertexConsumerProvider.Immediate original,
                                  CallbackInfoReturnable<VertexConsumerProvider.Immediate> cir) {
            HudTextDrawClientProbe.nativeRoute(active, context, original, cir.getReturnValue());
        }
    }

    @Mixin(DrawContext.class)
    public abstract static class Items {
        @Inject(method = "drawItem(Lnet/minecraft/item/ItemStack;II)V", at = @At("HEAD"))
        private void item(CallbackInfo ci) {
            if (HudEditorProbe.recording && HudBuffer.activeCaptureTarget >= 0) HudEditorProbe.cachedItems++;
        }
    }

    @Mixin(EntityRenderDispatcher.class)
    public abstract static class Models {
        @Inject(method = "render(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
                at = @At("HEAD"))
        private void model(CallbackInfo ci) {
            if (PaperDollRenderer.isDrawing()) HudEditorProbe.model();
        }
    }

    @Mixin(value = Blur.class, remap = false)
    public abstract static class Masks {
        @Inject(method = "renderCachedPanel", at = @At("HEAD"))
        private void panel(CallbackInfoReturnable<Boolean> ci) {
            if (HudEditorProbe.recording && HudBuffer.activeCaptureTarget >= 0) HudEditorProbe.blurMasks++;
        }

        @Inject(method = {"renderCached", "renderCachedBatch"}, at = @At("HEAD"))
        private void mask(CallbackInfo ci) {
            if (HudEditorProbe.recording && HudBuffer.activeCaptureTarget >= 0) HudEditorProbe.blurMasks++;
        }
    }

    @Mixin(ChatHud.class)
    public abstract static class Chat {
        @Inject(method = "render", at = @At("HEAD"))
        private void chat(CallbackInfo ci) {
            if (!HudEditorProbe.recording) return;
            HudEditorProbe.chatRenders++;
            if (HudBuffer.activeCaptureTarget >= 0) HudEditorProbe.capturedChat++;
        }
    }
}
