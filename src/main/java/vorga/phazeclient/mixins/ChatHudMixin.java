package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.OrderedText;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.base.util.PhazeBadgeUtil;
import vorga.phazeclient.base.util.animation.Interpolation;
import vorga.phazeclient.api.system.hud.ChatAnimationFrameAccess;
import vorga.phazeclient.api.system.hud.ExordiumAnimationBridge;
import vorga.phazeclient.helpers.ChatScrollState;
import vorga.phazeclient.implement.features.modules.graphics.Animations;
import vorga.phazeclient.implement.features.modules.chat.ChatHelper;
import vorga.phazeclient.implement.features.modules.chat.MentionHighlight;
import vorga.phazeclient.implement.features.modules.chat.NickHider;
import vorga.phazeclient.implement.features.modules.chat.Translator;

import java.util.List;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin implements ChatAnimationFrameAccess, ChatHelper.HoveredMessage {

    @Shadow private int scrolledLines;

    @Shadow @Final private List<ChatHudLine.Visible> visibleMessages;

    @Shadow protected abstract int getLineHeight();

    @Shadow public abstract int getWidth();
    @Shadow private double getChatScale() { throw new AssertionError(); }
    @Shadow private boolean isChatHidden() { throw new AssertionError(); }
    @Shadow @Final private List<ChatHudLine> messages;

    @Override public Text phaze$messageAt(double x, double y) {
        if (isChatHidden()) return null;
        var client = MinecraftClient.getInstance();
        double scale = getChatScale();
        if (scale <= 0 || x < 0 || x > getWidth() + 8 * scale) return null;
        double bottom = Math.floor((client.getWindow().getScaledHeight() - 40) / scale);
        int row = (int) Math.floor((bottom - y / scale) / getLineHeight());
        if (row < 0 || row >= ((ChatHud) (Object) this).getVisibleLineCount()) return null;
        int target = row + scrolledLines;
        if (target >= visibleMessages.size()) return null;
        int index = -1;
        for (int i = 0; i <= target; i++) if (visibleMessages.get(i).endOfEntry()) index++;
        return index < 0 || index >= messages.size() ? null : messages.get(index).content();
    }

    @Inject(method = "isChatHidden", at = @At("HEAD"), cancellable = true)
    private void phaze$toggleChat(CallbackInfoReturnable<Boolean> ci) {
        if (ChatHelper.getInstance().isHidden()) ci.setReturnValue(true);
    }

    @Inject(method = "getHeight()I", at = @At("RETURN"), cancellable = true)
    private void phaze$tallChat(CallbackInfoReturnable<Integer> ci) {
        ChatHelper helper = ChatHelper.getInstance();
        if (helper.isEnabled() && helper.tallChat.isValue() && ((ChatHud) (Object) this).isChatFocused()) {
            ci.setReturnValue(Math.max(getLineHeight(), (int) ((MinecraftClient.getInstance().getWindow().getScaledHeight() - 48) / getChatScale())));
        }
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void phaze$clearStacks(boolean clearHistory, CallbackInfo ci) {
        ChatHelper.getInstance().clearStacks();
        Translator.getInstance().deactivate();
    }

    @Unique private static final float UP_DISPLACEMENT_SCALE = 0.2F;
    @Unique private static final float LEFT_DISPLACEMENT_SCALE = 1.0F;

    @Unique private long phaze$lastMessageNanos = 0L;
    @Unique private int phaze$latestAddedTick = Integer.MIN_VALUE;

    @Unique private float phaze$frameDx = 0.0F;
    @Unique private float phaze$frameDy = 0.0F;
    @Unique private boolean phaze$frameActive = false;

    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Text phaze$mentionThenHide(Text original) {
        if (PhazeBadgeUtil.hasBadge(original)) {
            return original;
        }

        Text afterMention = original;
        MentionHighlight mention = MentionHighlight.getInstance();
        if (mention != null && mention.isEnabled()) {
            afterMention = mention.processIncoming(original);
        }
        String sender = PhazeBadgeUtil.extractChatSender(afterMention != null ? afterMention.getString() : null);
        NickHider hider = NickHider.getInstance();
        Text result = hider == null ? afterMention : hider.rewrite(afterMention);

        if (sender != null && PhazeBadgeUtil.isPhazeUser(sender)) {
            return PhazeBadgeUtil.withChatBadge(result, sender, PhazeBadgeUtil.isCodeBadgeUser(sender));
        }
        return result;
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void phaze$filterIncoming(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        if (ChatHelper.getInstance().discard(message)) ci.cancel();
    }

    @ModifyArg(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHudLine;<init>(ILnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V"), index = 1)
    private Text phaze$formatIncoming(Text text) {
        return ChatHelper.getInstance().formatMessage((ChatHud) (Object) this, text);
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("TAIL")
    )
    private void phaze$translateIncoming(Text message, MessageSignatureData signature, MessageIndicator indicator,
                                         CallbackInfo ci, @Local ChatHudLine line) {
        Translator.getInstance().onIncomingChat(message, line);
    }

    @ModifyExpressionValue(
            method = {
                    "addVisibleMessage",
                    "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V",
                    "addToMessageHistory"
            },
            at = @At(value = "CONSTANT", args = "intValue=100")
    )
    private int phaze$expandHistoryLimit(int original) {
        ChatHelper helper = ChatHelper.getInstance();
        if (helper == null) {
            return original;
        }
        return helper.getChatHistoryLimit();
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V",
            at = @At("TAIL")
    )
    private void phaze$stampMessageArrival(ChatHudLine line, CallbackInfo ci) {
        phaze$lastMessageNanos = System.nanoTime();
        if (!visibleMessages.isEmpty()) {
            phaze$latestAddedTick = visibleMessages.get(0).addedTime();
        }

        ExordiumAnimationBridge.requestImmediateCapture(ExordiumAnimationBridge.CHAT);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void phaze$prepareFrame(DrawContext context, int currentTick, int mouseX, int mouseY,
                                    boolean focused, CallbackInfo ci) {
        phaze$tickAnimationFrame();
    }

    @Override
    public void phaze$tickAnimationFrame() {
        phaze$frameActive = false;
        phaze$frameDx = 0.0F;
        phaze$frameDy = 0.0F;

        Animations module = Animations.getInstance();
        if (module == null || phaze$lastMessageNanos == 0L) {
            ExordiumAnimationBridge.updateChatAnimation(0.0F, 0.0F, 1.0F, false);
            return;
        }

        float lifetimeMs = (System.nanoTime() - phaze$lastMessageNanos) / 1_000_000.0F;

        ChatHelper chat = ChatHelper.getInstance();
        if ((chat.isEnabled() ? chat.smooth.isValue() : module.isChatSmoothScrollEnabled())
                && !ChatScrollState.suppressSlide
                && scrolledLines == 0) {
            boolean left = module.isChatMessageSlideLeft();
            float fadeMs = left ? module.chatLeftSlideFadeMs() : module.chatSlideFadeMs();
            if (chat.isEnabled()) fadeMs = (left ? 4000f : 1000f) / Math.max(1f, chat.smoothSpeed.getValue());
            if (fadeMs > 0.0F && lifetimeMs < fadeMs) {
                float alpha = lifetimeMs / fadeMs;
                if (alpha < 0.0F) alpha = 0.0F;
                if (alpha > 1.0F) alpha = 1.0F;

                if (left) {
                    float maxLeft = getWidth() * LEFT_DISPLACEMENT_SCALE;
                    Interpolation interp = module.getChatLeftInterpolation();
                    float shaped = (float) interp.interpolate(alpha);
                    phaze$frameDx = -maxLeft * (1.0F - shaped);
                    phaze$frameDy = 0.0F;
                    phaze$frameActive = Math.abs(phaze$frameDx) >= 1.0F;
                } else {
                    float maxUp = getLineHeight() * UP_DISPLACEMENT_SCALE;
                    phaze$frameDx = 0.0F;
                    phaze$frameDy = Math.round(maxUp * (1.0F - alpha));
                    phaze$frameActive = phaze$frameDy >= 1.0F;
                }
            }
        }

        ExordiumAnimationBridge.updateChatAnimation(
                phaze$frameDx,
                phaze$frameDy,
                1.0F,
                phaze$frameActive
        );
    }

    @Unique
    private boolean phaze$shouldShift(ChatHudLine.Visible visible) {
        return phaze$frameActive
                && visible != null
                && visible.addedTime() == phaze$latestAddedTick;
    }

    @WrapOperation(
            method = "render",
            at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 0),
                  @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 1)},
            require = 2
    )
    private void phaze$shiftFill(DrawContext ctx, int x1, int y1, int x2, int y2, int color,
                                 Operation<Void> op,
                                 @Local ChatHudLine.Visible visible) {
        ChatHelper chat = ChatHelper.getInstance();
        if (chat.isEnabled()) color = Math.round((color >>> 24) * chat.chatOpacity.getValue()) << 24 | (color & 0xFFFFFF);
        if (ExordiumAnimationBridge.isCapturingChat()) {
            ExordiumAnimationBridge.recordChatElement(
                    ctx, x1, y1, x2, y2,
                    visible != null && visible.addedTime() == phaze$latestAddedTick
            );
            op.call(ctx, x1, y1, x2, y2, color);
            return;
        }
        if (phaze$shouldShift(visible)) {
            int dx = Math.round(phaze$frameDx);
            int dy = Math.round(phaze$frameDy);
            op.call(ctx, x1 + dx, y1 + dy, x2 + dx, y2 + dy, color);
        } else {
            op.call(ctx, x1, y1, x2, y2, color);
        }
    }

    @WrapOperation(
            method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)I"),
            require = 1
    )
    private int phaze$shiftText(DrawContext ctx, TextRenderer renderer, OrderedText text,
                                int x, int y, int color,
                                Operation<Integer> op,
                                @Local ChatHudLine.Visible visible) {
        text = ChatHelper.getInstance().styleLine(text);
        if (ExordiumAnimationBridge.isCapturingChat()) {
            ExordiumAnimationBridge.recordChatElement(
                    ctx,
                    x - 1.0F,
                    y - 1.0F,
                    x + renderer.getWidth(text) + 2.0F,
                    y + 10.0F,
                    visible != null && visible.addedTime() == phaze$latestAddedTick
            );
            int badge = PhazeBadgeUtil.badgeAt(text);
            if (badge != PhazeBadgeUtil.NO_BADGE) {
                PhazeBadgeUtil.drawChatBadgeAsText(
                        ctx, renderer, x - 1.0F, y - 1.0F, PhazeBadgeUtil.alphaWhite(color),
                        badge == PhazeBadgeUtil.CODE_BADGE
                );
            }
            return op.call(ctx, renderer, text, x, y, color);
        }

        int drawX = x;
        int drawY = y;
        if (phaze$shouldShift(visible)) {
            drawX += Math.round(phaze$frameDx);
            drawY += Math.round(phaze$frameDy);
        }

        int badge = PhazeBadgeUtil.badgeAt(text);
        if (badge != PhazeBadgeUtil.NO_BADGE) {
            PhazeBadgeUtil.drawChatBadgeAsText(
                    ctx, renderer, drawX - 1.0F, drawY - 1.0F, PhazeBadgeUtil.alphaWhite(color),
                    badge == PhazeBadgeUtil.CODE_BADGE
            );
        }

        return op.call(ctx, renderer, text, drawX, drawY, color);
    }
    @Override
    public boolean phaze$shouldShiftChatLine(ChatHudLine.Visible line) {
        return phaze$shouldShift(line);
    }

    @Override
    public boolean phaze$isLatestChatLine(ChatHudLine.Visible line) {
        return line != null && line.addedTime() == phaze$latestAddedTick;
    }

    @Override
    public float phaze$getChatFrameDx() {
        return phaze$frameDx;
    }

    @Override
    public float phaze$getChatFrameDy() {
        return phaze$frameDy;
    }

    @Override
    public boolean phaze$shouldDrawChatBadge(ChatHudLine.Visible visible) {
        return visible != null && PhazeBadgeUtil.badgeAt(visible.content()) != PhazeBadgeUtil.NO_BADGE;
    }

    @Override
    public boolean phaze$isCodeBadge(ChatHudLine.Visible visible) {
        return visible != null && PhazeBadgeUtil.badgeAt(visible.content()) == PhazeBadgeUtil.CODE_BADGE;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHud;drawIndicatorIcon(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/client/gui/hud/MessageIndicator$Icon;)V"), require = 1)
    private void phaze$shiftIndicator(ChatHud hud, DrawContext context, int x, int y, MessageIndicator.Icon icon,
            Operation<Void> original, @Local ChatHudLine.Visible visible) {
        int dx = phaze$shouldShift(visible) ? Math.round(phaze$frameDx) : 0;
        int dy = phaze$shouldShift(visible) ? Math.round(phaze$frameDy) : 0;
        original.call(hud, context, x + dx, y + dy, icon);
    }
}
