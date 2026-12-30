package vorga.phazeclient.implement.features.modules.chat;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class ChatHudClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(mc -> mc.getOverlay() == null);
        try (var world = context.worldBuilder().create()) {
            context.waitFor(mc -> mc.player != null && mc.world != null);
            context.runOnClient(LegacyMentionHighlightChecks::run);
            context.runOnClient(ChatHudClientTest::checkChat);
        }
    }

    private static void checkChat(MinecraftClient mc) {
        Animations animations = Animations.getInstance();
        boolean enabled = animations.isState(), slide = animations.chatSmoothScroll.isValue();
        try {
            animations.chatSmoothScroll.setValue(true);
            for (boolean focused : new boolean[]{false, true}) {
                animations.setStateSilent(false);
                int off = firstFrame(mc, focused);
                animations.setStateSilent(true);
                int on = firstFrame(mc, focused);
                if (off == 0 || off != on) throw new AssertionError("Chat focused=" + focused + " opacity off/on " + off + "/" + on);
            }
        } finally {
            animations.chatSmoothScroll.setValue(slide);
            animations.setStateSilent(enabled);
        }
    }

    private static int firstFrame(MinecraftClient mc, boolean focused) {
        var draw = new DrawContext(mc, mc.getBufferBuilders().getEntityVertexConsumers()) {
            int opacity;

            @Override public void fill(int x1, int y1, int x2, int y2, int color) { }

            @Override public int drawTextWithShadow(TextRenderer renderer, OrderedText text, int x, int y, int color) {
                opacity = color >>> 24;
                return renderer.getWidth(text);
            }
        };
        var chat = new ChatHud(mc);
        chat.addMessage(Text.literal("First frame"));
        chat.render(draw, mc.inGameHud.getTicks(), -1, -1, focused);
        return draw.opacity;
    }
}
