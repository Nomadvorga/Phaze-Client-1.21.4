package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.base.util.NametagTextDecorator;
import vorga.phazeclient.implement.features.modules.hud.NametagHud;
import vorga.phazeclient.implement.features.modules.hud.PingHud;
import vorga.phazeclient.implement.features.modules.hud.TabEditor;
import vorga.phazeclient.implement.features.modules.hud.TotemCounterHud;
import vorga.phazeclient.implement.cosmetics.PreviewMarker;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Unique
    private static final int PHAZE_LINE_HEIGHT = 11;

    @Inject(
            method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"),
            cancellable = true, require = 1
    )
    private void phaze$preparePlayerNametag(PlayerEntityRenderState state, Text text, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {

        if ((state instanceof PreviewMarker marker && marker.phaze$previewSelection() != null)
                || NametagHud.getInstance().shouldHide(true)) {
            ci.cancel();
        }
    }

    // First superclass call draws the optional score; the second always draws the player name.
    @WrapOperation(
            method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(
                    value = "INVOKE", ordinal = 1,
                    target = "Lnet/minecraft/client/render/entity/LivingEntityRenderer;renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"
            )
    )
    private void phaze$decoratePlayerNametagText(PlayerEntityRenderer renderer, EntityRenderState rawState,
            Text original, MatrixStack matrices, VertexConsumerProvider consumers, int light,
            Operation<Void> op, @Local(argsOnly = true) PlayerEntityRenderState state) {
        int offset = 0;
        MinecraftClient client = MinecraftClient.getInstance();
        var ping = PingHud.getInstance();
        boolean showPing = ping.isEnabled() && ping.nametagPing.isValue();
        boolean self = client.player != null && client.player.getId() == state.id;
        PlayerEntity player = client.world != null && client.world.getEntityById(state.id) instanceof PlayerEntity target
                ? target : null;
        Text pingLine = null;
        if (showPing && player != null && client.getNetworkHandler() != null) {
            var entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry != null && (self || !TabEditor.isNpc(entry))) {
                if (entry.getLatency() >= 0 && !original.getStyle().isObfuscated()) {
                    pingLine = ping.nametagLine(entry.getLatency(), self);
                }
            }
        }
        var counter = TotemCounterHud.getInstance();
        Text pops = player == null ? null : counter.nametagCount(player.getUuid());
        Text name = NametagTextDecorator.decoratePlayer(original, self, player, pops);
        if (pops != null && counter.separateNametag.isValue()) {
            int above = (pingLine == null ? 1 : 2) * PHAZE_LINE_HEIGHT;
            int popOffset = counter.renderFirst.isValue() ? offset - above : offset;
            phaze$drawLine(op, renderer, rawState, pops, matrices, consumers, light, popOffset);
            if (!counter.renderFirst.isValue()) offset -= PHAZE_LINE_HEIGHT;
        }
        if (pingLine != null) {
            int pingOffset = ping.pingAbove.isValue() ? offset - PHAZE_LINE_HEIGHT : offset;
            phaze$drawLine(op, renderer, rawState, pingLine, matrices, consumers, light, pingOffset);
            if (!ping.pingAbove.isValue()) offset -= PHAZE_LINE_HEIGHT;
        }
        phaze$drawLine(op, renderer, rawState, name, matrices, consumers, light, offset);

    }
    @Unique
    private static void phaze$drawLine(Operation<Void> op, PlayerEntityRenderer renderer,
            EntityRenderState state, Text text, MatrixStack matrices, VertexConsumerProvider consumers,
            int light, int offset) {
        matrices.push();
        try {
            matrices.translate(0.0, -offset * 0.025, 0.0);
            op.call(renderer, state, text, matrices, consumers, light);
        } finally {
            matrices.pop();
        }
    }
}
