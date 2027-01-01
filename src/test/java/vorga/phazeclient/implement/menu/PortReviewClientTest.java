package vorga.phazeclient.implement.menu;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import vorga.phazeclient.api.feature.module.ModuleCategory;
import vorga.phazeclient.implement.features.modules.hud.ComboCounterHud;
import vorga.phazeclient.implement.features.modules.graphics.Animations;
import vorga.phazeclient.implement.features.modules.world.WeatherChanger;

public final class PortReviewClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(mc -> mc.getOverlay() == null);
        int width = context.computeOnClient(mc -> mc.getWindow().getWidth());
        int height = context.computeOnClient(mc -> mc.getWindow().getHeight());
        try (var world = context.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            context.runOnClient(PortReviewClientTest::checkWeather);
            context.runOnClient(mc -> {
                var combo = ComboCounterHud.getInstance();
                for (int hit = 0; hit < 2; hit++) {
                    combo.onAttack(42);
                    combo.onMeleeDamage(42);
                }
                if (combo.getCombo() != 2) throw new AssertionError("Combo counter");
            });
            context.getInput().resizeWindow(1600, 900);
            context.runOnClient(mc -> MenuScreen.INSTANCE.openGui());
            for (var category : new ModuleCategory[]{ModuleCategory.ALL, ModuleCategory.HUD,
                    ModuleCategory.UTILITIES, ModuleCategory.OTHER}) {
                context.runOnClient(mc -> MenuScreen.INSTANCE.category = category);
                context.waitTicks(15);
                context.takeScreenshot("review-" + category.name());
            }
            context.runOnClient(mc -> MenuScreen.INSTANCE.openModuleDetail(Animations.getInstance()));
            context.waitTicks(15);
            context.takeScreenshot("review-animations");
            context.getInput().resizeWindow(960, 540);
            context.waitTicks(15);
            context.takeScreenshot("review-resized");
            context.runOnClient(mc -> {
                MenuScreen.INSTANCE.closeModuleDetail();
                mc.setScreen(null);
            });
        } finally {
            context.getInput().resizeWindow(width, height);
        }
        context.waitTicks(110);
        context.runOnClient(mc -> {
            if (ComboCounterHud.getInstance().getCombo() != 0) throw new AssertionError("Stale combo after disconnect");
        });
    }

    private static void checkWeather(MinecraftClient mc) {
        var weather = WeatherChanger.getInstance();
        boolean enabled = weather.isState();
        String mode = weather.weatherType.getSelected();
        try {
            weather.setStateSilent(false);
            float rain = mc.world.getRainGradient(1), thunder = mc.world.getThunderGradient(1);
            var pos = mc.player.getBlockPos();
            var biome = mc.world.getBiome(pos).value();
            var precipitation = biome.getPrecipitation(pos, mc.world.getSeaLevel());
            weather.setStateSilent(true);
            for (String choice : new String[]{"Clear", "Rain", "Thunder", "Snow"}) {
                weather.weatherType.setSelected(choice);
                if (mc.world.getRainGradient(1) != rain || mc.world.getThunderGradient(1) != thunder
                        || biome.getPrecipitation(pos, mc.world.getSeaLevel()) != precipitation
                        || WeatherChanger.visualRain(rain) != (choice.equals("Clear") ? 0 : 1)) {
                    throw new AssertionError("Weather override " + choice);
                }
            }
        } finally {
            weather.weatherType.setSelected(mode);
            weather.setStateSilent(enabled);
        }
    }
}
