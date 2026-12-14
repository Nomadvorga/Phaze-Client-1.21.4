package vorga.phazeclient.implement.features.modules;

import vorga.phazeclient.implement.features.modules.other.AspectRatio;
import vorga.phazeclient.implement.features.modules.other.NoRender;
import vorga.phazeclient.implement.features.modules.other.WeatherChanger;

import java.util.List;

public final class LegacyRenderSettingsChecks {
    public static void main(String[] args) {
        AspectRatio aspect = AspectRatio.getInstance();
        List<String> presets = List.of("4:3", "5:4", "1:1", "3:2", "16:10", "16:9", "21:9", "32:9");
        check(aspect.preset.getList().equals(presets), "preset choices");
        aspect.usePreset.setValue(true);
        float fallback = 16f / 9f;
        check(aspect.getRatio() == fallback, "default preset");
        float[] ratios = {4f / 3f, 1.25f, 1f, 1.5f, 1.6f, fallback, 21f / 9f, 32f / 9f};
        for (int i = 0; i < ratios.length; i++) {
            aspect.preset.setSelected(presets.get(i));
            check(aspect.getRatio() == ratios[i], presets.get(i));
        }
        aspect.preset.setSelected("12.5 : 2.5");
        check(aspect.getRatio() == 5f, "fractional profile ratio");
        for (String invalid : new String[]{null, "0:1", "1:0", "-1:2", "1:2:3", "invalid"}) {
            aspect.preset.setSelected(invalid);
            check(aspect.getRatio() == fallback, "invalid ratio " + invalid);
        }
        aspect.usePreset.setValue(false);
        aspect.factor.setValue(1.25f);
        check(aspect.getRatio() == 1.25f, "manual ratio");

        NoRender render = NoRender.getInstance();
        render.particleTypes.selected("Hit Particles");
        render.particles.setValue(true);
        check(!render.shouldHidePrecipitation(), "disabled module");
        render.setStateSilent(true);
        check(render.shouldHidePrecipitation(), "Particles alone");
        render.particles.setValue(false);
        check(!render.shouldHidePrecipitation(), "unrelated particles");
        render.particleTypes.selected("Rain");
        check(render.shouldHidePrecipitation(), "Rain alone");
        render.setStateSilent(false);

        WeatherChanger weather = WeatherChanger.getInstance();
        weather.setStateSilent(true);
        weather.weatherType.setSelected("Clear");
        check(WeatherChanger.visualRain(1f) == 0f, "clear");
        weather.weatherType.setSelected("Rain");
        weather.rainDensity.setValue(25);
        check(WeatherChanger.visualRain(0f) == .25f, "rain density");
        weather.weatherType.setSelected("Thunder");
        weather.thunderStrength.setValue(50);
        check(WeatherChanger.visualRain(0f) == 1f && weather.getThunderGradient() == .5f, "thunder");
        weather.weatherType.setSelected("Snow");
        weather.snowDensity.setValue(75);
        check(WeatherChanger.visualRain(0f) == .75f && weather.getThunderGradient() == 0f, "snow after thunder");
        weather.setStateSilent(false);
        check(WeatherChanger.visualRain(.4f) == .4f, "restore world intensity");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
