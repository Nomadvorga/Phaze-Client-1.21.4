package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.font.TextRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import vorga.phazeclient.api.system.nametag.NametagBatchRenderer;
import vorga.phazeclient.api.system.render.WorldOverlayRenderer;
import vorga.phazeclient.api.system.render.IrisCompat;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.base.util.MessengerService;
import vorga.phazeclient.base.util.NametagTextDecorator;
import vorga.phazeclient.base.util.PhazeBadgeUtil;
import vorga.phazeclient.implement.messenger.ChatWorld;
import vorga.phazeclient.implement.cosmetics.PreviewMarker;
import vorga.phazeclient.implement.features.modules.hud.NametagHud;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "hasLabel(Lnet/minecraft/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void phaze$allowOwnNametagInFirstPerson(Entity entity, double squaredDistanceToCamera, CallbackInfoReturnable<Boolean> cir) {
        if (vorga.phazeclient.implement.hud.PaperDollRenderer.isDrawing()) {
            cir.setReturnValue(false);
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.isRenderingPreview() && client != null && client.player == entity) {
            cir.setReturnValue(true);
            return;
        }

        NametagHud module = NametagHud.getInstance();
        if (!module.isEnabled()) return;

        if (client == null || client.options == null || client.player == null) return;

        if (module.hideInF1.isValue() && client.options.hudHidden) {
            cir.setReturnValue(false);
            return;
        }

        boolean isSelf = entity == client.getCameraEntity() || entity == client.player;
        if (!isSelf) return;

        boolean firstPerson = client.options.getPerspective().isFirstPerson();
        cir.setReturnValue(!firstPerson && module.thirdPersonNametag.isValue());
    }

    @Inject(
            method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void phaze$controlNametagVisibility(EntityRenderState state, Text text, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {

        if (vorga.phazeclient.implement.hud.PaperDollRenderer.isDrawing()) {
            ci.cancel();
            return;
        }
        if (state instanceof PreviewMarker marker && marker.phaze$previewSelection() != null) {
            ci.cancel();
            return;
        }
        NametagHud module = NametagHud.getInstance();
        if (!module.isEnabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return;

        if (module.shouldHide(false)) {
            ci.cancel();
            return;
        }

        if (state.squaredDistanceToCamera > 4096.0) {
            ci.cancel();
            return;
        }
    }

    @ModifyVariable(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("HEAD"), argsOnly = true)
    private Text phaze$decorateNametagText(Text original) {
        Text decorated = NametagTextDecorator.decorate(original,
                (Object) this instanceof PlayerEntityRenderer);
        if (decorated == null || !((Object) this instanceof PlayerEntityRenderer)) return decorated;
        if (MessengerService.getInstance().getTeammates().isEmpty()) return decorated;
        String identity = PhazeBadgeUtil.extractNametagIdentity(decorated.getString());
        if (!ChatWorld.isTeammate(identity)) return decorated;
        MutableText styled = decorated.copy();
        styled.setStyle(styled.getStyle().withColor(ChatWorld.TEAMMATE_COLOR));
        return styled;
    }

    @WrapOperation(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;draw(Lnet/minecraft/text/Text;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/font/TextRenderer$TextLayerType;II)I"), require = 2)
    private int phaze$drawLabel(TextRenderer renderer, Text text, float x, float y, int color, boolean shadow,
            Matrix4f matrix, VertexConsumerProvider consumers, TextRenderer.TextLayerType layer,
            int background, int light, Operation<Integer> original, @Local(argsOnly = true) EntityRenderState state) {
        NametagHud module = NametagHud.getInstance();
        boolean custom = module != null && module.isEnabled();
        boolean badge = text != null && PhazeBadgeUtil.hasBadgePadding(text);
        if ((custom || badge) && IrisCompat.isShadowPass()) return 0;
        boolean through = layer == TextRenderer.TextLayerType.SEE_THROUGH;
        if (custom) {
            shadow = module.nametagTextShadow.isValue();
            background = NametagBatchRenderer.ownsBackground(through, color, background) && module.background.isValue()
                    ? module.getResolvedBackgroundColor(MinecraftClient.getInstance()) : 0;
        }
        VertexConsumerProvider backdrop = null;
        if ((custom || badge) && WorldOverlayRenderer.isRecording()) {
            consumers = WorldOverlayRenderer.LABELS;
            if ((background >>> 24) != 0) {
                float radius = custom ? module.backgroundBlurRadius.getValue() : 0;
                float fade = radius > 0 ? NametagBatchRenderer.fade(state.squaredDistanceToCamera) : 0;
                backdrop = NametagBatchRenderer.capture(background, radius, fade, !through);
            }
        }
        int result = original.call(renderer, text, x, y, color, shadow, matrix,
                backdrop == null ? consumers : backdrop, layer, background, light);
        if (badge) {
            String identity = PhazeBadgeUtil.extractNametagIdentity(text.getString());
            if (identity != null && PhazeBadgeUtil.isPhazeUser(identity)) {
                PhazeBadgeUtil.drawWorldBadge(matrix, consumers, layer, x - .5F, y, 8, light,
                        PhazeBadgeUtil.alphaWhite(color), PhazeBadgeUtil.isCodeBadgeUser(identity));
            }
        }
        return result;
    }
}
