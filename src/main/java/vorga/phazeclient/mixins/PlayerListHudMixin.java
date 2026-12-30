package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import vorga.phazeclient.base.util.PhazeBadgeUtil;
import vorga.phazeclient.api.system.hud.ExordiumAnimationBridge;
import vorga.phazeclient.implement.features.modules.hud.TabEditor;
import vorga.phazeclient.implement.features.modules.hud.TotemCounterHud;
import vorga.phazeclient.implement.features.modules.graphics.Animations;
import vorga.phazeclient.implement.features.modules.chat.NickHider;

import java.util.Collection;
import java.util.List;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Unique
    private boolean phaze$tabTransformPushed = false;
    @Unique
    private List<PlayerListEntry> phaze$rowEntries;
    @Unique
    private int phaze$rowIndex;

    @Inject(method = "collectPlayerEntries", at = @At("RETURN"), cancellable = true)
    private void phaze$moveSelfToTop(CallbackInfoReturnable<List<PlayerListEntry>> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        Collection<PlayerListEntry> listed = client.player == null ? null
                : client.player.networkHandler.getListedPlayerListEntries();
        TabEditor editor = TabEditor.getInstance();
        List<PlayerListEntry> shown = editor.moveSelfFirst(editor.visibleEntries(cir.getReturnValue()), listed);
        phaze$rowEntries = shown;
        if (shown != cir.getReturnValue()) {
            cir.setReturnValue(shown);
        }
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;header:Lnet/minecraft/text/Text;", opcode = Opcodes.GETFIELD)
    )
    private Text phaze$disableHeader(Text header) {
        return TabEditor.getInstance().hidesHeader() ? null : header;
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;footer:Lnet/minecraft/text/Text;", opcode = Opcodes.GETFIELD)
    )
    private Text phaze$disableFooter(Text footer) {
        return TabEditor.getInstance().hidesFooter() ? null : footer;
    }

    @ModifyExpressionValue(
            method = "render",
            at = {
                    @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;isInSingleplayer()Z"),
                    @At(value = "INVOKE", target = "Lnet/minecraft/network/ClientConnection;isEncrypted()Z")
            }
    )
    private boolean phaze$playerHeads(boolean original) {
        return original && TabEditor.getInstance().showsPlayerHeads();
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "CONSTANT", args = "intValue=13"))
    private int phaze$pingSlotWidth(int original) {
        MinecraftClient client = MinecraftClient.getInstance();
        return TabEditor.getInstance().pingSlotWidth(original, client.textRenderer);
    }

    @ModifyArg(method = "render", index = 4, require = 1, allow = 1,
            slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)I", ordinal = 0)),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
    private int phaze$headerColor(int original) {
        return TabEditor.getInstance().headerColor(original);
    }

    @ModifyArg(method = "render", index = 4, require = 1, allow = 1,
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)I", ordinal = 0),
                    to = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/GameOptions;getTextBackgroundColor(I)I")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
    private int phaze$backgroundColor(int original) {
        return TabEditor.getInstance().backgroundColor(original);
    }

    @ModifyArg(method = "render", index = 4, require = 1, allow = 1,
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;renderLatencyIcon(Lnet/minecraft/client/gui/DrawContext;IIILnet/minecraft/client/network/PlayerListEntry;)V")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
    private int phaze$footerColor(int original) {
        return TabEditor.getInstance().footerColor(original);
    }

    @WrapOperation(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 2)
    , require = 1, allow = 1)
    private void phaze$rowColor(DrawContext context, int x1, int y1, int x2, int y2, int color, Operation<Void> operation) {
        int row = phaze$rowIndex++;
        List<PlayerListEntry> entries = phaze$rowEntries;
        PlayerListEntry entry = entries != null && row < entries.size() ? entries.get(row) : null;
        operation.call(context, x1, y1, x2, y2, TabEditor.getInstance().rowColor(color, entry));
    }

    @Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true)
    private void phaze$renderPingAsNumber(DrawContext context, int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
        TabEditor editor = TabEditor.getInstance();
        if (!editor.isEnabled()) {
            return;
        }
        int ping = entry.getLatency();
        if (editor.hidesPing(ping)) {
            ci.cancel();
            return;
        }
        if (!editor.showsNumericPing()) {
            return;
        }
        ci.cancel();

        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        String text = String.valueOf(ping);
        int textWidth = renderer.getWidth(text);
        int textX = x + width - textWidth - 1;
        ExordiumAnimationBridge.recordTabElement(
                context, textX - 1.0F, y - 1.0F, textX + textWidth + 1.0F, y + 10.0F
        );
        context.drawText(renderer, text, textX, y, phaze$applyTabAlpha(editor.pingTextColor(ping)),
                editor.pingNumberShadow.isValue());
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void phaze$resetTabAnimationState(DrawContext context, int scaledWindowWidth,
                                              net.minecraft.scoreboard.Scoreboard scoreboard,
                                              net.minecraft.scoreboard.ScoreboardObjective objective,
                                              CallbackInfo ci) {
        phaze$tabTransformPushed = false;
        phaze$rowIndex = 0;
        Animations module = Animations.getInstance();
        if (module != null && module.isTabSlideEnabled() && !ExordiumAnimationBridge.isCapturingPlayerList()
                && module.currentTabAlpha() <= 0.018F) {
            ci.cancel();
        }
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/hud/PlayerListHud;header:Lnet/minecraft/text/Text;",
                    opcode = Opcodes.GETFIELD,
                    ordinal = 0
            ),
            locals = LocalCapture.CAPTURE_FAILHARD
    )
    private void phaze$pushTabSlide(DrawContext context, int scaledWindowWidth,
                                    net.minecraft.scoreboard.Scoreboard scoreboard,
                                    net.minecraft.scoreboard.ScoreboardObjective objective,
                                    CallbackInfo ci,
                                    List<PlayerListEntry> entries,
                                    List<?> scoreEntries,
                                    int emptyWidth,
                                    int maxNameWidth,
                                    int maxScoreWidth,
                                    int totalPlayers,
                                    int rowsPerColumn,
                                    int columns,
                                    boolean showSkins,
                                    int scoreWidth,
                                    int columnWidth,
                                    int left,
                                    int top,
                                    int totalWidth,
                                    List<?> headerLines) {
        Animations module = Animations.getInstance();
        if (module == null || !module.isTabSlideEnabled() || phaze$tabTransformPushed) {
            return;
        }

        if (ExordiumAnimationBridge.isCapturingPlayerList()) {
            float pivotX = scaledWindowWidth * 0.5F;
            float pivotY = module.isTabSlideScaleStyle()
                    ? top
                    : top + rowsPerColumn * 9.0F * 0.5F;
            ExordiumAnimationBridge.recordTabGeometry(pivotX, pivotY);
            return;
        }

        context.draw();
        context.getMatrices().push();
        phaze$tabTransformPushed = true;

        if (module.isTabSlideStyle()) {
            float offsetY = module.currentTabSlideOffset();
            if (offsetY != 0.0F) {
                context.getMatrices().translate(0.0F, offsetY, 0.0F);
            }
            return;
        }

        float progress = module.currentTabProgress();
        float scale = Math.max(0.01F, progress);
        float pivotX = scaledWindowWidth * 0.5F;
        float pivotY = module.isTabSlideScaleStyle()
                ? top
                : top + rowsPerColumn * 9.0F * 0.5F;
        context.getMatrices().translate(pivotX, pivotY, 0.0F);
        context.getMatrices().scale(scale, scale, 1.0F);
        context.getMatrices().translate(-pivotX, -pivotY, 0.0F);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void phaze$popTabSlide(DrawContext context, int scaledWindowWidth,
                                   net.minecraft.scoreboard.Scoreboard scoreboard,
                                   net.minecraft.scoreboard.ScoreboardObjective objective,
                                   CallbackInfo ci) {
        Animations module = Animations.getInstance();
        if (module == null || !module.isTabSlideEnabled() || !phaze$tabTransformPushed) {
            return;
        }
        context.draw();
        context.getMatrices().pop();
        phaze$tabTransformPushed = false;
    }

    @ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"))
    private Text phaze$editTabName(Text name, PlayerListEntry entry) {
        if (name == null || entry == null) {
            return name;
        }
        name = TabEditor.getInstance().styleOwnName(entry, name);
        name = phaze$colorTeammate(entry, name);
        NickHider hider = NickHider.getInstance();
        if (hider != null && hider.isEnabled()) {
            name = hider.rewrite(name);
        }
        name = TotemCounterHud.getInstance().decorateTab(name, entry.getProfile().getId());
        String username = entry.getProfile().getName();
        if (name != null && PhazeBadgeUtil.isPhazeUser(username)) {
            boolean codeBadge = PhazeBadgeUtil.isCodeBadgeUser(username);
            boolean onRight = TabEditor.getInstance().badgeOnRight();
            int extraSpaces = !onRight && phaze$needsExtraNickHiderPadding(entry) ? 1 : 0;
            Text decorated = PhazeBadgeUtil.withBadge(onRight ? Text.empty() : name, codeBadge, extraSpaces);
            name = onRight ? name.copy().append(decorated) : decorated;
        }
        return name;
    }

    @Unique
    private static Text phaze$colorTeammate(PlayerListEntry entry, Text name) {
        if (name == null || vorga.phazeclient.base.util.MessengerService.getInstance().getTeammates().isEmpty()) return name;
        if (!vorga.phazeclient.implement.messenger.ChatWorld.isTeammate(entry.getProfile().getName())) return name;
        MutableText styled = name.copy();
        styled.setStyle(styled.getStyle().withColor(vorga.phazeclient.implement.messenger.ChatWorld.TEAMMATE_COLOR));
        return styled;
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"
            ),
            require = 0
    )
    private void phaze$fadeTabFill(
            DrawContext context,
            int x1,
            int y1,
            int x2,
            int y2,
            int color,
            Operation<Void> operation
    ) {
        if (ExordiumAnimationBridge.isCapturingPlayerList()) {
            ExordiumAnimationBridge.recordTabElement(context, x1, y1, x2, y2);
            operation.call(context, x1, y1, x2, y2, color);
            return;
        }
        operation.call(context, x1, y1, x2, y2, phaze$applyTabFillAlpha(color));
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/PlayerSkinDrawer;draw(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/util/Identifier;IIIZZI)V"
            ),
            require = 0
    )
    private void phaze$fadeTabPlayerHead(
            DrawContext context,
            Identifier texture,
            int x,
            int y,
            int size,
            boolean drawHat,
            boolean upsideDown,
            int color,
            Operation<Void> operation
    ) {
        if (ExordiumAnimationBridge.isCapturingPlayerList()) {
            ExordiumAnimationBridge.recordTabElement(context, x, y, x + size, y + size);
        }
        phaze$withTabTextureAlpha(context, () ->
                operation.call(context, texture, x, y, size, drawHat, upsideDown, color)
        );
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)I"
            ),
            require = 0
    )
    private int phaze$drawTabBadge(
            DrawContext context,
            TextRenderer renderer,
            Text text,
            int x,
            int y,
            int color,
            Operation<Integer> operation,
            @Local PlayerListEntry entry
    ) {
        int textWidth = renderer.getWidth(text);
        ExordiumAnimationBridge.recordTabElement(
                context, x - 3.0F, y - 3.0F, x + textWidth + 1.0F, y + 10.0F
        );
        var tab = TabEditor.getInstance();
        if (tab.isEnabled()) color = (color & 0xFF000000) | (tab.textColor.getColor() & 0xFFFFFF);
        int fadedColor = phaze$applyTabAlpha(color);
        if (entry != null && PhazeBadgeUtil.isPhazeUser(entry.getProfile().getName())) {
            context.draw();
            boolean codeBadge = PhazeBadgeUtil.isCodeBadgeUser(entry.getProfile().getName());
            int size = (int) PhazeBadgeUtil.TAB_BADGE_SIZE;
            int badgeX = tab.badgeOnRight() ? x + textWidth - size : x;
            context.drawTexture(net.minecraft.client.render.RenderLayer::getGuiTextured,
                    codeBadge ? PhazeBadgeUtil.CODE_BADGE_ICON : PhazeBadgeUtil.BADGE_ICON,
                    badgeX, y, 0.0F, 0.0F, size, size, 16, 16, 16, 16, PhazeBadgeUtil.alphaWhite(fadedColor));
        }
        if (!tab.drawsNameShadow()) {
            return context.drawText(renderer, text, x, y, fadedColor, false);
        }
        return operation.call(context, renderer, text, x, y, fadedColor);
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)I"
            ),
            require = 0
    )
    private int phaze$fadeTabOrderedText(
            DrawContext context,
            TextRenderer renderer,
            OrderedText text,
            int x,
            int y,
            int color,
            Operation<Integer> operation
    ) {
        ExordiumAnimationBridge.recordTabElement(
                context, x - 1.0F, y - 1.0F, x + renderer.getWidth(text) + 1.0F, y + 10.0F
        );
        return operation.call(context, renderer, text, x, y, phaze$applyTabAlpha(color));
    }

    @WrapOperation(
            method = {"renderHearts", "renderLatencyIcon"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Ljava/util/function/Function;Lnet/minecraft/util/Identifier;IIII)V"
            ),
            require = 1
    )
    private void phaze$fadeTabGuiTexture(
            DrawContext context,
            java.util.function.Function<?, ?> layerFactory,
            Identifier texture,
            int x,
            int y,
            int width,
            int height,
            Operation<Void> operation
    ) {
        ExordiumAnimationBridge.recordTabElement(context, x, y, x + width, y + height);
        phaze$withTabTextureAlpha(context, () ->
                operation.call(context, layerFactory, texture, x, y, width, height)
        );
    }

    @WrapOperation(
            method = "renderScoreboardObjective",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)I"
            ),
            require = 0
    )
    private int phaze$fadeTabScoreText(
            DrawContext context,
            TextRenderer renderer,
            Text text,
            int x,
            int y,
            int color,
            Operation<Integer> operation
    ) {
        ExordiumAnimationBridge.recordTabElement(
                context, x - 1.0F, y - 1.0F, x + renderer.getWidth(text) + 1.0F, y + 10.0F
        );
        return operation.call(context, renderer, text, x, y, phaze$applyTabAlpha(color));
    }

    private static boolean phaze$needsExtraNickHiderPadding(PlayerListEntry entry) {
        NickHider hider = NickHider.getInstance();
        if (hider == null || !hider.isEnabled()) {
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        return client != null
                && client.player != null
                && entry.getProfile().getId().equals(client.player.getUuid());
    }

    @Unique
    private static int phaze$applyTabAlpha(int color) {
        if (ExordiumAnimationBridge.isCapturingPlayerList()) {
            return color;
        }
        Animations module = Animations.getInstance();
        if (module == null || !module.isTabSlideEnabled()) {
            return color;
        }
        float alphaMultiplier = module.currentTabAlpha();
        if (alphaMultiplier >= 0.999F) {
            return color;
        }

        int baseAlpha = color >>> 24;
        if (baseAlpha == 0 && (color & 0x00FFFFFF) != 0) {
            baseAlpha = 0xFF;
        }
        int scaledAlpha = Math.max(4, Math.min(255, Math.round(baseAlpha * alphaMultiplier)));
        return (color & 0x00FFFFFF) | (scaledAlpha << 24);
    }

    @Unique
    private static int phaze$applyTabFillAlpha(int color) {
        Animations module = Animations.getInstance();
        if (module == null || !module.isTabSlideEnabled()) return color;
        return (color & 0xFFFFFF) | (Math.round((color >>> 24) * module.currentTabAlpha()) << 24);
    }

    @Unique
    private static void phaze$withTabTextureAlpha(DrawContext context, Runnable draw) {
        if (ExordiumAnimationBridge.isCapturingPlayerList()) {
            draw.run();
            return;
        }
        Animations module = Animations.getInstance();
        if (module == null || !module.isTabSlideEnabled()) {
            draw.run();
            return;
        }

        float alphaMultiplier = module.currentTabAlpha();
        if (alphaMultiplier >= 0.999F) {
            draw.run();
            return;
        }

        context.draw();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alphaMultiplier);
        try {
            draw.run();
            context.draw();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

}

