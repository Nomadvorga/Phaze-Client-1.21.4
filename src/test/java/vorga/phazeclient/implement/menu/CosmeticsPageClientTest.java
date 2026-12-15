package vorga.phazeclient.implement.menu;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.SoundInstanceListener;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import org.lwjgl.glfw.GLFW;
import vorga.phazeclient.api.system.animation.Direction;
import vorga.phazeclient.base.util.Lang;
import vorga.phazeclient.implement.cosmetics.CosmeticsCatalog;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsState;
import vorga.phazeclient.implement.features.modules.client.Settings;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import vorga.phazeclient.implement.menu.components.implement.other.CosmeticsViewComponent;

/** Screenshots and real-client interaction checks in an isolated game directory. */
public final class CosmeticsPageClientTest implements FabricClientGameTest {
    private static int checks;
    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> {
            Path run = client.runDirectory.toPath().toAbsolutePath().normalize();
            check(System.getProperty("fabric.client.gametest") != null && run.getParent() != null
                    && run.getParent().getFileName().equals(Path.of("build")),
                    "cosmetics checks use an isolated build directory");
        });
        Saved saved = context.computeOnClient(client -> new Saved(Settings.getInstance().language.getSelected(),
                Settings.getInstance().menuTheme.getSelected(), MenuUiSettings.getInstance().getGuiScale(),
                client.getWindow().getWidth(), client.getWindow().getHeight(), client.options.getPerspective(),
                client.options.getEnableVsync().getValue(), client.options.getMaxFps().getValue(),
                CosmeticsState.getInstance().getSelectedWing(), CosmeticsState.getInstance().getSelectedHat(),
                CosmeticsState.getInstance().isWingEquipped(), CosmeticsState.getInstance().isHatEquipped(),
                CosmeticsState.getInstance().isHideElytra(), CosmeticsState.getInstance().getWingMotion(),
                CosmeticsState.getInstance().getVisibility()));
        try (var world = context.worldBuilder().adjustSettings(creator -> {
            creator.setWorldName("Phaze Cosmetics Page Test");
            creator.setGameMode(WorldCreator.Mode.CREATIVE);
            creator.setDifficulty(Difficulty.PEACEFUL);
        }).create()) {
            context.waitFor(client -> client.player != null && client.world != null);
            context.runOnClient(client -> {
                Settings.getInstance().language.setSelected(Lang.EN);
                Settings.getInstance().menuTheme.setSelected("Lunar Blue");
                MenuUiSettings.getInstance().setGuiScale(1.0F);
                check(CosmeticsState.getInstance().getCatalog().stream().map(CosmeticsState.CosmeticEntry::name).sorted().toList()
                                .equals(CosmeticsCatalog.entries().stream().map(CosmeticsCatalog.Definition::id).sorted().toList()),
                        "catalog contains the curated Blockbench cosmetics");
                check(CosmeticsState.getInstance().getCatalog().stream()
                                .allMatch(entry -> entry.file().getFileName().toString().endsWith(".bbmodel")),
                        "catalog contains only Blockbench models");
                MenuScreen.INSTANCE.openGui();
                MenuScreen.INSTANCE.animation.setDirectionAndFinish(Direction.FORWARDS);
                MenuScreen.INSTANCE.openCosmeticsView();
            });
            boolean pastelFit = "pastel-fit".equals(System.getProperty("phaze.cosmetics.capture"));
            if (pastelFit || "glass-fit".equals(System.getProperty("phaze.cosmetics.capture"))) {
                resize(context, 1280, 720);
                context.runOnClient(client -> {
                    MenuScreen.INSTANCE.closeCosmeticsView();
                    MenuScreen.INSTANCE.close();
                    client.setScreen(null);
                    client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                    client.options.hudHidden = true;
                    client.options.getFov().setValue(30);
                    client.player.setPitch(0);
                    client.player.setYaw(0);
                    var state = CosmeticsState.getInstance();
                    for (var entry : state.getCatalog()) if (state.isEquipped(entry.name())) state.setEquipped(entry.name(), false);
                });
                context.waitTicks(30);
                if (pastelFit) {
                    capturePastelFit(context);
                    return;
                }
                for (String id : List.of("baseline", "golden_monocle_chain", "brass_diving_helmet", "pineapple_pixel_sunglasses")) {
                    if (!id.equals("baseline")) context.runOnClient(client -> {
                        var state = CosmeticsState.getInstance();
                        state.setSelected(id);
                        state.setEquipped(id, true);
                        check(state.isEquipped(id), "glass capture equipped " + id);
                    });
                    context.waitTicks(12);
                    worldScreenshot(context, "glass-fit-" + id);
                }
                context.runOnClient(client -> {
                    var state = CosmeticsState.getInstance();
                    state.setEquipped("pineapple_pixel_sunglasses", false);
                    state.setEquipped("iridescent_soap_bubbles_trail", true);
                    client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                    client.options.forwardKey.setPressed(true);
                });
                try {
                    context.waitTicks(20);
                    worldScreenshot(context, "glass-fit-bubbles");
                } finally {
                    context.runOnClient(client -> client.options.forwardKey.setPressed(false));
                }
                context.waitTicks(25);
                worldScreenshot(context, "glass-fit-back");
                context.runOnClient(client -> {
                    // Place films between the camera and the head, including over the second skin layer.
                    var stamps = (java.util.Deque<?>) rendererField("TRAIL_STAMPS");
                    check(stamps.isEmpty(), "expired bubbles clear before overlap capture");
                    try {
                        var ctor = Class.forName(CosmeticsRenderer.class.getName() + "$TrailStamp").getDeclaredConstructors()[0];
                        ctor.setAccessible(true);
                        double now = (double) rendererField("companionTime");
                        for (int i = 0; i < 6; i++) {
                            var pos = client.player.getPos().add((i % 3 - 1) * .12, 1.32 + i / 3 * .13, -.48);
                            ((java.util.Deque<Object>) stamps).add(ctor.newInstance(pos, 0F, now, i));
                        }
                    } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
                });
                context.waitTicks(2);
                worldScreenshot(context, "glass-fit-overlap");
                return;
            }
            if ("red-dragon-fit".equals(System.getProperty("phaze.cosmetics.capture"))) {
                captureRedDragonFit(context);
                return;
            }
            if (List.of("spectrum-fit", "seasons-fit").contains(System.getProperty("phaze.cosmetics.capture", ""))) {
                captureSeasonalFit(context);
                return;
            }
            context.waitTicks(40);
            context.runOnClient(client -> {
                check((float) read(page(), "previewYaw") == -35.0F && (float) read(page(), "previewPitch") == 18.0F,
                        "fitting room starts in the requested elevated three-quarter pose");
                check(((vorga.phazeclient.api.system.animation.Animation) read(page(), "sortAnimation")).getMs() == 250,
                        "the complete sort popup uses the requested 0.25 second transition");
            });
            if (!"before".equals(System.getProperty("phaze.cosmetics.capture"))) {
                context.runOnClient(client -> check(!(boolean) read(page(), "livePlayerPreview"),
                        "small fitting room uses the player snapshot cache"));
            }
            System.out.println("Cosmetics page screenshot: " + context.takeScreenshot("cosmetics-" + System.getProperty("phaze.cosmetics.capture", "redesign") + "-en"));
            if (!"before".equals(System.getProperty("phaze.cosmetics.capture"))) {
                exerciseInteractions(context);
                screenshot(context, "cosmetics-redesign-cached-preview");
                boolean live = context.computeOnClient(client -> (boolean) read(page(), "livePlayerPreview"));
                context.runOnClient(client -> write(page(), "livePlayerPreview", true));
                context.waitTicks(3);
                screenshot(context, "cosmetics-redesign-live-preview");
                context.runOnClient(client -> write(page(), "livePlayerPreview", live));
                context.runOnClient(client -> Settings.getInstance().language.setSelected(Lang.RU));
                context.waitTicks(5);
                screenshot(context, "cosmetics-redesign-ru-854");
                resize(context, 720, 480);
                context.runOnClient(client -> check((int) call(layout(), "columns") == 2,
                        "minimum window uses two readable catalog columns"));
                screenshot(context, "cosmetics-redesign-ru-minimum");
                screenshotSettings(context, "cosmetics-redesign-settings-ru-minimum");
                resize(context, 1280, 720);
                screenshot(context, "cosmetics-redesign-ru-1280");
                resize(context, 1920, 1080);
                context.runOnClient(client -> {
                    Settings.getInstance().language.setSelected(Lang.EN);
                    MenuUiSettings.getInstance().setGuiScale(1.5F);
                });
                context.waitTicks(5);
                checkActionToggle(context);
                screenshot(context, "cosmetics-redesign-en-scale-1.5");
                context.runOnClient(client -> {
                    MenuUiSettings.getInstance().setGuiScale(0.9F);
                    Settings.getInstance().menuTheme.setSelected("Snow");
                });
                context.waitTicks(10);
                screenshot(context, "cosmetics-redesign-snow-scale-0.9");
                screenshotSettings(context, "cosmetics-redesign-settings-snow-scale-0.9");
                context.runOnClient(client -> {
                    Settings.getInstance().menuTheme.setSelected("Lunar Blue");
                    MenuUiSettings.getInstance().setGuiScale(1.0F);
                });
                var reload = context.computeOnClient(client -> client.reloadResources());
                context.waitFor(client -> reload.isDone() && client.getOverlay() == null);
                reload.join();
                context.waitTicks(10);
                context.runOnClient(client -> check(!(boolean) read(page(), "livePlayerPreview"),
                        "player cache recovers after resource reload"));
                screenshot(context, "cosmetics-redesign-after-reload");
                context.runOnClient(client -> {
                    MenuScreen.INSTANCE.closeCosmeticsView();
                    MenuScreen.INSTANCE.openCosmeticsView();
                });
                context.waitTicks(10);
                screenshot(context, "cosmetics-redesign-reopened");
                if (Boolean.getBoolean("phaze.cosmetics.performance")) resize(context, saved.width(), saved.height());
                else resize(context, 1280, 720);
                benchmarkOnPlayer(context);
            }
        } finally {
            resize(context, saved.width(), saved.height());
            context.runOnClient(client -> {
                MenuScreen.INSTANCE.closeCosmeticsView();
                Settings.getInstance().language.setSelected(saved.language());
                Settings.getInstance().menuTheme.setSelected(saved.theme());
                MenuUiSettings.getInstance().setGuiScale(saved.scale());
                client.options.setPerspective(saved.perspective());
                client.options.getEnableVsync().setValue(saved.vsync());
                client.options.getMaxFps().setValue(saved.maxFps());
                client.getInactivityFpsLimiter().setMaxFps(saved.maxFps());
                CosmeticsState cosmetics = CosmeticsState.getInstance();
                cosmetics.setEquipped(cosmetics.getSelectedWing(), false);
                cosmetics.setEquipped(cosmetics.getSelectedHat(), false);
                cosmetics.setSelected(saved.selectedWing());
                cosmetics.setSelectedHat(saved.selectedHat());
                cosmetics.setEquipped(saved.selectedWing(), saved.wingEquipped());
                cosmetics.setEquipped(saved.selectedHat(), saved.hatEquipped());
                cosmetics.setHideElytra(saved.hideElytra());
                cosmetics.setWingMotion(saved.wingMotion());
                cosmetics.setVisibility(saved.visibility());
            });
        }
        System.out.println("Cosmetics page client checks passed: " + checks);
    }

    private static void captureSeasonalFit(ClientGameTestContext context) {
        resize(context, 1280, 720);
        List<String> previous = context.computeOnClient(client -> CosmeticsState.getInstance().getCatalog().stream()
                .filter(entry -> CosmeticsState.getInstance().isEquipped(entry.name()))
                .map(CosmeticsState.CosmeticEntry::name).toList());
        boolean hiddenHud = context.computeOnClient(client -> client.options.hudHidden);
        try {
            context.runOnClient(client -> {
                CosmeticsState state = CosmeticsState.getInstance();
                for (var entry : state.getCatalog()) if (state.isEquipped(entry.name())) state.setEquipped(entry.name(), false);
                write(page(), "livePlayerPreview", true);
                write(page(), "hideEquippedCosmetics", true);
                write(page(), "previewPitch", 8.0F);
            });
            List<String> ids = CosmeticsCatalog.entries().stream().map(CosmeticsCatalog.Definition::id).toList();
            check(ids.size() == 239, "all collections are installed");
            for (String id : ids) {
                context.runOnClient(client -> {
                    var entry = CosmeticsState.getInstance().resolveEntry(id);
                    write(page(), "previewSelection", id);
                    boolean back = switch (entry.type()) { case WING, BACK, TAIL, TRAIL -> true; default -> false; };
                    write(page(), "previewYaw", back ? 145.0F : -20.0F);
                    check(!Lang.t("cosmetics.name." + id).equals("cosmetics.name." + id), "localized name for " + id);
                });
                context.waitTicks(3);
                System.out.println("Catalog fit: " + context.takeScreenshot("seasons-fit-" + id));
            }
            context.runOnClient(client -> {
                Settings.getInstance().language.setSelected(Lang.RU);
                for (String id : ids) check(!Lang.t("cosmetics.name." + id).equals("cosmetics.name." + id), "Russian name for " + id);
                write(page(), "previewSelection", "jingle_bell_anklet_boots");
            });
            context.waitTicks(4);
            System.out.println("Russian UI: " + context.takeScreenshot("seasons-fit-russian-bell"));
            context.runOnClient(client -> {
                CosmeticsState state = CosmeticsState.getInstance();
                for (String id : List.of("snowflake_ice_crystal_wings", "aurora_borealis_halo", "fluffy_arctic_fox_tail",
                        "knit_frost_scarf", "cute_arctic_penguin_pet", "iridescent_soap_bubbles_trail", "polar_bear_fluffy_mittens",
                        "figure_ice_skates_boots", "quilted_puffer_winter_parka")) {
                    state.setSelected(id); state.setEquipped(id, true);
                    check(state.isEquipped(id), "winter set includes " + id);
                }
                MenuScreen.INSTANCE.closeCosmeticsView();
                MenuScreen.INSTANCE.close(); client.setScreen(null);
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                client.options.hudHidden = true;
                client.player.setYaw(0); client.player.setPitch(15);
            });
            context.waitTicks(15);
            context.runOnClient(client -> check(read(rendererField("LOCAL_PET"), "position") != null, "world hook placed the companion"));
            System.out.println("Winter set: " + context.takeScreenshot("seasons-fit-world-back"));
            context.runOnClient(client -> client.options.forwardKey.setPressed(true));
            context.waitTicks(16);
            context.runOnClient(client -> {
                check(!((java.util.Collection<?>) rendererField("TRAIL_STAMPS")).isEmpty(), "movement creates trail stamps");
                client.options.forwardKey.setPressed(false);
            });
            System.out.println("Walking: " + context.takeScreenshot("seasons-fit-world-moving"));
            context.waitTicks(25);
            context.runOnClient(client -> check(((java.util.Collection<?>) rendererField("TRAIL_STAMPS")).isEmpty(),
                    "trail disappears after standing still"));
            checkWorldMotion(context);
            context.runOnClient(client -> { client.options.setPerspective(Perspective.FIRST_PERSON); client.options.hudHidden = false; });
            context.waitTicks(8);
            System.out.println("First person: " + context.takeScreenshot("seasons-fit-first-person"));
            Object originalTextures = context.computeOnClient(client -> {
                Object entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                Object original = read(entry, "texturesSupplier");
                var textures = new net.minecraft.client.util.SkinTextures(
                        net.minecraft.util.Identifier.ofVanilla("textures/entity/player/slim/alex.png"), null, null, null,
                        net.minecraft.client.util.SkinTextures.Model.SLIM, false);
                write(entry, "texturesSupplier", (Supplier<net.minecraft.client.util.SkinTextures>) () -> textures);
                return original;
            });
            try {
                context.waitTicks(8);
                context.runOnClient(client -> check(client.player.getSkinTextures().model()
                        == net.minecraft.client.util.SkinTextures.Model.SLIM, "Alex uses slim arms"));
                System.out.println("Alex hands: " + context.takeScreenshot("seasons-fit-alex-first-person"));
                for (String gloves : List.of("wool_knitted_fingerless_gloves", "celestial_starlight_gauntlets")) {
                    context.runOnClient(client -> CosmeticsState.getInstance().setEquipped(gloves, true));
                    context.waitTicks(6);
                    System.out.println("Alex hands: " + context.takeScreenshot("alex-first-" + gloves));
                }
                context.runOnClient(client -> {
                    client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                    CosmeticsState state = CosmeticsState.getInstance();
                    state.setSelected("celestial_starlight_gauntlets"); state.setEquipped("celestial_starlight_gauntlets", true);
                    client.options.hudHidden = true;
                });
                context.waitTicks(8);
                System.out.println("Alex fit: " + context.takeScreenshot("seasons-fit-alex-front"));
                for (var pair : List.of(List.of("polar_bear_fluffy_mittens", "wooden_sleigh_runner_boots"),
                        List.of("red_crab_claw_gauntlets", "buckled_leather_explorer_boots"),
                        List.of("crimson_vampire_coat"), List.of("leather_alchemist_apron_tunic"),
                        List.of("frozen_ice_lantern_backpack"), List.of("brass_telescope_backpack"))) {
                    context.runOnClient(client -> {
                        CosmeticsState state = CosmeticsState.getInstance();
                        for (var entry : state.getCatalog()) if (state.isEquipped(entry.name())) state.setEquipped(entry.name(), false);
                        for (String id : pair) state.setEquipped(id, true);
                        boolean pack = pair.getFirst().endsWith("backpack");
                        client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                        client.player.setPitch(pack ? -76 : -6);
                        client.options.sneakKey.setPressed(true);
                    });
                    context.waitTicks(8);
                    context.runOnClient(client -> check(client.player.isInSneakingPose(), "Alex crouches with " + pair));
                    System.out.println("Alex crouch: " + context.takeScreenshot("alex-crouch-" + pair.getFirst()));
                }
            } finally {
                context.runOnClient(client -> client.options.sneakKey.setPressed(false));
                context.runOnClient(client -> write(client.getNetworkHandler().getPlayerListEntry(client.player.getUuid()),
                        "texturesSupplier", originalTextures));
            }
            for (String id : List.of("snowflake_ice_crystal_wings", "peppermint_candy_cane_ribbon_wings", "icicle_mantle_wings",
                    "stained_glass_sunburst_wings", "astral_constellation_wings", "midnight_crow_feather_wings")) {
                context.runOnClient(client -> {
                    CosmeticsState state = CosmeticsState.getInstance();
                    for (var entry : state.getCatalog()) if (state.isEquipped(entry.name())) state.setEquipped(entry.name(), false);
                    state.setSelected(id); state.setEquipped(id, true);
                    client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                    client.options.hudHidden = true;
                    client.player.setYaw(0); client.player.setPitch(10);
                });
                context.waitTicks(8);
                System.out.println("Detailed wing fit: " + context.takeScreenshot("wing-fit-" + id));
                if (id.equals("astral_constellation_wings")) {
                    context.waitTicks(20);
                    System.out.println("Detailed wing motion: " + context.takeScreenshot("wing-fit-astral-next-pose"));
                }
            }
            for (String id : List.of("fluffy_arctic_fox_tail", "iridescent_mermaid_tail_fin", "glowing_blue_comet_tail", "emerald_peacock_fan_tail",
                    "orbiting_moon_phases_halo", "radiant_sunflower_halo", "aurora_borealis_halo", "daisy_flower_crown_halo")) {
                context.runOnClient(client -> {
                    CosmeticsState state = CosmeticsState.getInstance();
                    for (var entry : state.getCatalog()) if (state.isEquipped(entry.name())) state.setEquipped(entry.name(), false);
                    state.setSelected(id); state.setEquipped(id, true);
                });
                context.waitTicks(8);
                System.out.println("Unique cosmetic fit: " + context.takeScreenshot("unique-fit-" + id));
            }
            context.runOnClient(client -> check(((java.util.Set<?>) rendererField("FAILED_MODELS")).isEmpty(),
                    "every exercised model decoded and uploaded in the real client"));
            System.out.println("Seasonal client checks passed: " + checks);
        } finally {
            context.runOnClient(client -> {
                client.options.forwardKey.setPressed(false);
                client.options.hudHidden = hiddenHud;
                CosmeticsState state = CosmeticsState.getInstance();
                for (var entry : state.getCatalog()) if (state.isEquipped(entry.name())) state.setEquipped(entry.name(), false);
                for (String id : previous) { state.setSelected(id); state.setEquipped(id, true); }
            });
        }
    }

    private static void checkWorldMotion(ClientGameTestContext context) {
        int[] rings = {0};
        SoundInstanceListener listener = (sound, set, range) -> {
            if (sound.getId().equals(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME.id())) rings[0]++;
        };
        context.runOnClient(client -> {
            client.getSoundManager().registerListener(listener);
            CosmeticsState.getInstance().setEquipped("jingle_bell_anklet_boots", true);
            client.options.backKey.setPressed(true);
        });
        try {
            context.waitTicks(20);
            context.runOnClient(client -> {
                var stamps = (java.util.Deque<?>) rendererField("TRAIL_STAMPS");
                Vec3d origin = (Vec3d) read(stamps.getLast(), "position");
                Vec3d last = (Vec3d) rendererField("lastTrailPosition");
                check(Math.abs(origin.z - last.z - .18) < .01, "backward trail starts at the hip");
                check(stamps.size() >= 2 && stamps.size() <= 10, "sparse bubbles while walking");
                check(stamps.stream().map(stamp -> ((Vec3d) read(stamp, "position")).x).distinct().count() > 1,
                        "bubbles vary across a straight stride");
                check(rings[0] > 0, "ankle bells sound on actual footsteps");
                CosmeticsState.getInstance().setEquipped("jingle_bell_anklet_boots", false);
                rings[0] = 0;
                client.options.backKey.setPressed(false);
                client.options.leftKey.setPressed(true);
            });
            context.waitTicks(20);
            context.runOnClient(client -> {
                var stamps = (java.util.Deque<?>) rendererField("TRAIL_STAMPS");
                Vec3d origin = (Vec3d) read(stamps.getLast(), "position");
                Vec3d last = (Vec3d) rendererField("lastTrailPosition");
                check(Math.abs(last.x - origin.x - .18) < .01, "strafing trail starts at the right hip");
                check(rings[0] == 0, "footsteps are free of chimes after removing the bells");
            });
        } finally {
            context.runOnClient(client -> {
                client.getSoundManager().unregisterListener(listener);
                client.options.backKey.setPressed(false);
                client.options.leftKey.setPressed(false);
                CosmeticsState.getInstance().setEquipped("figure_ice_skates_boots", true);
            });
        }
        context.waitTicks(30);
        Vec3d start = context.computeOnClient(client -> {
            client.player.setYaw(180);
            return (Vec3d) read(rendererField("LOCAL_PET"), "position");
        });
        for (int tick = 0; tick < 18; tick++) {
            context.waitTicks(1);
            context.runOnClient(client -> {
                Vec3d pos = (Vec3d) read(rendererField("LOCAL_PET"), "position");
                check(pos.subtract(client.player.getPos()).horizontalLength() >= .94, "pet clears owner on a half-turn");
            });
        }
        context.runOnClient(client -> {
            Vec3d end = (Vec3d) read(rendererField("LOCAL_PET"), "position");
            check(end.subtract(start).horizontalLength() > 1.8, "pet reaches opposite side after a half-turn");
            client.player.setYaw(0);
            checkPetDiagonalsAndDescent();
        });
        context.waitTicks(20);
    }

    private static void checkPetDiagonalsAndDescent() {
        Object pet = rendererField("LOCAL_PET");
        Object savedPosition = read(pet, "position"), savedCenter = read(pet, "lastCenter");
        Vec3d center = new Vec3d(10, 200, 15);
        Vec3d offset = new Vec3d(.85F, .03, -.45F);
        Class<?>[] signature = {Vec3d.class, Vec3d.class, double.class, double.class};
        try {
            Vec3d position = center.add(offset);
            for (Vec3d velocity : List.of(new Vec3d(4, 0, 4), new Vec3d(-4, 0, 4), new Vec3d(6, -52, 6), new Vec3d(0, -32, 0))) {
                for (int i = 0; i < 60; i++) {
                    double dt = 1.0 / (i % 2 == 0 ? 30 : 144);
                    write(pet, "position", position);
                    write(pet, "lastCenter", center);
                    center = center.add(velocity.multiply(dt));
                    Vec3d target = center.add(offset);
                    position = (Vec3d) call(pet, "follow", signature, center, target, 1 - Math.exp(-dt * 6), dt);
                    check(position.distanceTo(target) < 1e-6, "pet keeps offset during diagonal movement and descent");
                }
            }
        } finally {
            write(pet, "position", savedPosition);
            write(pet, "lastCenter", savedCenter);
        }
    }

    private static Object rendererField(String name) {
        try {
            if (name.equals("TRAIL_STAMPS") || name.equals("lastTrailPosition")) {
                Object trail = rendererField("LOCAL_TRAIL");
                Field member = trail.getClass().getDeclaredField(name.equals("TRAIL_STAMPS") ? "stamps" : "lastPosition");
                member.setAccessible(true);
                return member.get(trail);
            }
            Field field = CosmeticsRenderer.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void resize(ClientGameTestContext context, int width, int height) {
        context.getInput().resizeWindow(width, height);
        context.waitFor(client -> client.getWindow().getWidth() == width && client.getWindow().getHeight() == height);
        context.waitTicks(5);
    }

    private static void screenshot(ClientGameTestContext context, String name) {
        context.runOnClient(client -> {
            checkLayout();
            checkCatalogOrder((boolean) read(page(), "sortDescending"));
        });
        context.getInput().setCursorPos(0, 0);
        // Let eased hover colors settle after the preceding real mouse click;
        // screenshots compare the idle button color, not one transient frame.
        context.waitTicks(8);
        Path capture = context.takeScreenshot(name);
        System.out.println("Cosmetics page screenshot: " + capture);
        if (context.computeOnClient(client -> {
            String selection = (String) read(page(), "previewSelection");
            return !CosmeticsState.getInstance().isAvailable(selection) || CosmeticsState.getInstance().isEquipped(selection);
        })) return;
        double[] point = cursor(context, () -> {
            Object action = rect("action");
            return new double[]{number(action, "x") + 8, number(action, "centerY")};
        });
        int expected = 0xFF12351B;
        try {
            var image = ImageIO.read(capture.toFile());
            int actual = image.getRGB((int) Math.round(point[0]), (int) Math.round(point[1]));
            int error = Math.max(Math.abs((actual & 255) - (expected & 255)),
                    Math.max(Math.abs(((actual >> 8) & 255) - ((expected >> 8) & 255)),
                            Math.abs(((actual >> 16) & 255) - ((expected >> 16) & 255))));
            check(error <= 12, "rendered action matches pointer coordinates at this window and GUI scale: "
                    + name + " (actual=" + Integer.toHexString(actual) + ", expected=" + Integer.toHexString(expected) + ")");
        } catch (java.io.IOException failure) {
            throw new AssertionError("Cannot inspect native screenshot " + capture, failure);
        }
    }

    private static void exerciseInteractions(ClientGameTestContext context) {
        exerciseCatalogControls(context);
        clickCategory(context, "WINGS");
        exerciseSelection(context, 1);
        exerciseSettings(context);
        float yaw = context.computeOnClient(client -> (float) read(page(), "previewYaw"));
        float pitch = context.computeOnClient(client -> (float) read(page(), "previewPitch"));
        drag(context, () -> center(rect("playerViewport")), () -> {
            double[] point = center(rect("playerViewport"));
            point[0] += 16;
            point[1] += 12;
            return point;
        });
        context.runOnClient(client -> check(Math.abs((float) read(page(), "previewYaw") - yaw + 16 * 2.2F) < 4,
                "horizontal dragging uses the requested inverted direction"));
        context.runOnClient(client -> check(Math.abs((float) read(page(), "previewPitch") - pitch + 12 * 2.2F) < 4,
                "vertical dragging uses the inverted direction without a jump"));
        context.runOnClient(client -> check(!(boolean) read(page(), "draggingPreview"),
                "releasing the pointer ends the preview drag"));
        screenshot(context, "cosmetics-redesign-wings-rotated");
        for (int i = 0; i < 4; i++) {
            drag(context, () -> center(rect("playerViewport")), () -> {
                double[] point = center(rect("playerViewport"));
                point[1] += 48;
                return point;
            });
            int turns = i + 1;
            context.runOnClient(client -> {
                float expected = (pitch - 12 * 2.2F - turns * 48 * 2.2F) % 360;
                check(Math.abs((float) read(page(), "previewPitch") - expected) < 4,
                        "pitch continues past both poles and wraps through a full turn: " + turns
                                + " actual=" + read(page(), "previewPitch") + " expected=" + expected);
            });
            if (i == 0) screenshot(context, "cosmetics-redesign-upside-down");
        }
        context.runOnClient(client -> {
            write(page(), "previewYaw", yaw);
            write(page(), "previewPitch", pitch);
        });
        clickCategory(context, "HATS");
        exerciseSelection(context, 0);
        screenshot(context, "cosmetics-redesign-hats");
        java.util.Map<?, ?> idleBefore = context.computeOnClient(client ->
                java.util.Map.copyOf((java.util.Map<?, ?>) read(page(), "catalogPreviewCaptureTimes")));
        context.waitTicks(12);
        context.runOnClient(client -> {
            java.util.Map<?, ?> idleAfter = (java.util.Map<?, ?>) read(page(), "catalogPreviewCaptureTimes");
            check(idleBefore.entrySet().stream().anyMatch(entry -> idleAfter.get(entry.getKey()) instanceof Long next
                            && next > (long) entry.getValue()),
                    "visible mannequin poses keep refreshing while the pointer is idle");
        });
        double[] hover = cursor(context, () -> visibleCardPoint(0));
        context.getInput().setCursorPos(hover[0], hover[1]);
        context.waitTicks(5);
        System.out.println("Cosmetics page screenshot: " + context.takeScreenshot("cosmetics-redesign-card-hover"));
        double[] point = cursor(context, () -> center(rect("catalog")));
        context.getInput().setCursorPos(point[0], point[1]);
        context.getInput().scroll(0, -1);
        context.waitTicks(10);
        context.runOnClient(client -> check((double) read(page(), "catalogScroll") < 0,
                "wheel scroll reaches catalog items"));
        double[] scrollHandle = cursor(context, () -> {
            Object track = call(layout(), "catalogScrollTrack");
            return new double[]{number(track, "centerX"), number(track, "y") + 4};
        });
        context.getInput().setCursorPos(scrollHandle[0], scrollHandle[1]);
        context.waitTicks(1);
        context.getInput().holdMouse(0);
        context.waitTicks(2);
        java.util.Map<?, ?> scrollBefore = context.computeOnClient(client -> {
            check((boolean) read(page(), "draggingCatalogScrollbar"), "native scrollbar press enters scrolling mode");
            return java.util.Map.copyOf((java.util.Map<?, ?>) read(page(), "catalogPreviewCaptureTimes"));
        });
        context.waitTicks(6);
        context.runOnClient(client -> {
            java.util.Map<?, ?> scrollAfter = (java.util.Map<?, ?>) read(page(), "catalogPreviewCaptureTimes");
            check(scrollBefore.entrySet().stream().anyMatch(entry -> scrollAfter.get(entry.getKey()) instanceof Long next
                            && next > (long) entry.getValue()),
                    "already cached cosmetic animations continue while the scrollbar is held");
        });
        context.getInput().releaseMouse(0);
        drag(context, () -> {
            Object track = call(layout(), "catalogScrollTrack");
            return new double[]{number(track, "centerX"), number(track, "y") + 4};
        }, () -> {
            Object track = call(layout(), "catalogScrollTrack");
            return new double[]{number(track, "centerX"), number(track, "bottom") - 4};
        });
        context.runOnClient(client -> {
            check((double) read(page(), "catalogScroll") < -100,
                    "dragging the catalog scrollbar reaches lower rows");
            check(!(boolean) read(page(), "draggingCatalogScrollbar"), "releasing ends the catalog scrollbar drag");
        });
        // Return to the second row for the clipped-card pointer check below.
        clickCategory(context, "HATS");
        point = cursor(context, () -> center(rect("catalog")));
        context.getInput().setCursorPos(point[0], point[1]);
        context.getInput().scroll(0, -1);
        context.waitTicks(10);
        click(context, () -> visibleCardPoint(1));
        String preview = context.computeOnClient(client -> (String) read(page(), "previewSelection"));
        click(context, () -> {
            Object card = card(0);
            return new double[]{number(card, "centerX"), number(rect("catalog"), "y") - 4};
        });
        context.runOnClient(client -> check(preview.equals(read(page(), "previewSelection")),
                "clipped part of a card cannot receive clicks above the catalog"));
        screenshot(context, "cosmetics-redesign-scrolled");
        clickCategory(context, "ACCESSORIES");
        exerciseSelection(context, 0);
        screenshot(context, "cosmetics-redesign-accessories");
        for (String category : List.of("HALOS", "BACK_WINGS", "PETS", "TAILS", "GLOVES", "HAND_EFFECTS", "BOOTS", "JACKETS", "AURAS", "TRAILS")) {
            clickCategory(context, category);
        }
        clickCategory(context, "ALL");
        selectCard(context, 0);
        exercisePreviewControls(context);
    }

    private static void exerciseSettings(ClientGameTestContext context) {
        openSettingsForTest(context);
        context.runOnClient(client -> {
            check((boolean) call(settingsPanel(), "isOpen"), "existing cosmetic settings still render independently of the removed gear");
            checkSettingsLayout();
        });
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        captureSettings(context, "cosmetics-redesign-settings-top");
        String category = context.computeOnClient(client -> (String) read(page(), "category"));
        click(context, () -> center(call(layout(), "categoryRect", new Class<?>[]{int.class}, 0)));
        context.runOnClient(client -> check(category.equals(read(page(), "category")),
                "settings modal prevents clicks from changing the underlying category"));
        boolean hidden = context.computeOnClient(client -> CosmeticsState.getInstance().isHideElytra());
        float motion = context.computeOnClient(client -> CosmeticsState.getInstance().getWingMotion());
        List<String> equipped = context.computeOnClient(client -> equipment());
        click(context, () -> center(settingsRect("toggle")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isHideElytra() != hidden,
                "hide-elytra switch receives the pointer"));
        click(context, () -> center(settingsRect("toggle")));
        drag(context, () -> sliderPoint(0.1), () -> sliderPoint(0.75));
        context.runOnClient(client -> {
            float updated = CosmeticsState.getInstance().getWingMotion();
            check(Math.abs(updated - 12.0F) < 0.6F && updated * 2 == Math.round(updated * 2),
                    "settings wing motion slider follows dragging and keeps half-degree steps");
            check(equipped.equals(equipment()), "adjusting settings preserves equipped cosmetics");
            check((int) read(settingsPanel(), "draggingSlider") == -1, "releasing the pointer ends the settings slider drag");
        });
        float draggedMotion = context.computeOnClient(client -> CosmeticsState.getInstance().getWingMotion());
        CosmeticsState.Visibility visibility = context.computeOnClient(client -> CosmeticsState.getInstance().getVisibility());
        for (int i = 0; i < CosmeticsState.Visibility.values().length; i++) {
            int option = i;
            revealSettingsControl(context, () -> call(call(settingsPanel(), "layout"), "visibilityRect", new Class<?>[]{int.class}, option));
            click(context, () -> center(call(call(settingsPanel(), "layout"), "visibilityRect", new Class<?>[]{int.class}, option)));
            context.runOnClient(client -> check(CosmeticsState.getInstance().getVisibility() == CosmeticsState.Visibility.values()[option],
                    "visibility option receives the pointer: " + CosmeticsState.Visibility.values()[option]));
        }
        for (int i = 0; i < 4; i++) {
            int index = i;
            revealSettingsControl(context, () -> call(call(settingsPanel(), "layout"), "extraSliderRect", new Class<?>[]{int.class}, index));
            drag(context, () -> extraSliderPoint(index, 0.15), () -> extraSliderPoint(index, 0.8));
            context.runOnClient(client -> {
                float value = ((Number) call(settingsPanel(), "getExtraSliderValue", new Class<?>[]{int.class}, index)).floatValue();
                check(Math.abs(value - 0.8F) < 0.04F, "additional slider follows pointer dragging: " + index);
                check(CosmeticsState.getInstance().getWingMotion() == draggedMotion && equipped.equals(equipment()),
                        "additional slider preserves motion and equipped cosmetics: " + index);
            });
        }
        context.runOnClient(client -> CosmeticsState.getInstance().setVisibility(visibility));
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        captureSettings(context, "cosmetics-redesign-settings");
        click(context, () -> center(settingsRect("close")));
        context.runOnClient(client -> {
            check(!(boolean) call(settingsPanel(), "isOpen"), "settings close button dismisses the panel");
            CosmeticsState.getInstance().setWingMotion(motion);
        });
        context.waitTicks(5);
    }

    private static void revealSettingsControl(ClientGameTestContext context, Supplier<Object> control) {
        for (int attempt = 0; attempt < 20; attempt++) {
            int direction = context.computeOnClient(client -> {
                Object bounds = control.get();
                Object viewport = settingsRect("viewport");
                if (number(bounds, "y") < number(viewport, "y")) return 1;
                if (number(bounds, "bottom") > number(viewport, "bottom")) return -1;
                return 0;
            });
            if (direction == 0) return;
            double[] point = cursor(context, () -> center(settingsRect("viewport")));
            context.getInput().setCursorPos(point[0], point[1]);
            context.getInput().scroll(0, direction);
            context.waitTicks(2);
        }
        throw new AssertionError("Settings scrolling did not reveal the requested control");
    }

    private static void screenshotSettings(ClientGameTestContext context, String name) {
        openSettingsForTest(context);
        context.runOnClient(client -> {
            check((boolean) call(settingsPanel(), "isOpen"), "settings render at the current size and GUI scale");
            checkSettingsLayout();
        });
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(6);
        captureSettings(context, name);
        click(context, () -> center(settingsRect("close")));
        context.runOnClient(client -> check(!(boolean) call(settingsPanel(), "isOpen"),
                "settings close receives clicks at the current size and GUI scale"));
        context.waitTicks(5);
    }

    private static void openSettingsForTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            call(page(), "positionSettingsPanel");
            call(settingsPanel(), "open");
        });
    }

    private static void captureSettings(ClientGameTestContext context, String name) {
        Path capture = context.takeScreenshot(name);
        System.out.println("Cosmetics settings screenshot: " + capture);
        double[] point = cursor(context, () -> {
            Object panel = settingsRect("panel");
            return new double[]{number(panel, "x") + 4, number(panel, "y") + 36};
        });
        int expected = context.computeOnClient(client -> MenuStyle.PANEL_CONTENT | 0xFF000000);
        double[] heldIcon = name.endsWith("with-held-item")
                ? cursor(context, () -> center(rect("itemPicker"))) : null;
        try {
            var image = ImageIO.read(capture.toFile());
            int actual = image.getRGB((int) Math.round(point[0]), (int) Math.round(point[1]));
            for (int shift : new int[]{0, 8, 16}) {
                check(Math.abs(((actual >> shift) & 255) - ((expected >> shift) & 255)) <= 10,
                        "settings background covers the underlying catalog: " + name);
                if (heldIcon != null) {
                    int coveredIcon = image.getRGB((int) Math.round(heldIcon[0]), (int) Math.round(heldIcon[1]));
                    check(Math.abs(((coveredIcon >> shift) & 255) - ((expected >> shift) & 255)) <= 10,
                            "settings cover the vanilla held-item icon at its positive GUI depth");
                }
            }
        } catch (java.io.IOException failure) {
            throw new AssertionError("Cannot inspect settings screenshot " + capture, failure);
        }
    }

    private static void exerciseCatalogControls(ClientGameTestContext context) {
        clickCategory(context, "ALL");
        exerciseCardEdges(context);
        List<String> before = context.computeOnClient(client -> equipment());
        click(context, () -> center(rect("search")));
        context.runOnClient(client -> {
            for (char character : "DRAGON".toCharArray()) {
                check(MenuScreen.INSTANCE.charTyped(character, 0), "focused search accepts typed characters");
            }
            check("DRAGON".equals(read(page(), "searchQuery")), "search stores the entered query");
            List<?> matches = (List<?>) call(page(), "allCatalogItems");
            check(!matches.isEmpty(), "case-insensitive search finds bundled dragon cosmetics");
            check(matches.stream().allMatch(item -> ((String) call(item, "label")).toLowerCase(Locale.ROOT).contains("dragon")
                            || ((String) call(item, "id")).toLowerCase(Locale.ROOT).contains("dragon")),
                    "search removes cosmetics whose name and id do not match");
        });
        context.runOnClient(client -> {
            for (int i = 0; i < "DRAGON".length(); i++) {
                check(MenuScreen.INSTANCE.keyPressed(GLFW.GLFW_KEY_BACKSPACE, 0, 0), "focused search handles backspace");
            }
            check("".equals(read(page(), "searchQuery")), "backspace clears the typed search query");
            write(page(), "searchQuery", "no-cosmetic-matches-this-query");
            check(((List<?>) call(page(), "allCatalogItems")).isEmpty(), "unmatched search produces an empty catalog");
            write(page(), "searchQuery", "");
            check(((List<?>) call(page(), "allCatalogItems")).size() == CosmeticsCatalog.entries().size(), "clearing search restores the complete collection");
        });
        click(context, () -> center(rect("sort")));
        context.runOnClient(client -> check((boolean) read(page(), "sortOpen"), "sort button opens its choices"));
        context.waitTicks(6);
        context.runOnClient(client -> check(((vorga.phazeclient.api.system.animation.Animation)
                        read(page(), "sortAnimation")).isFinished(Direction.FORWARDS),
                "sort popup fully finishes its fade and slide within 0.3 seconds"));
        screenshot(context, "cosmetics-redesign-sort-menu");
        context.runOnClient(client -> {
            Object menu = call(layout(), "sortMenu");
            check(Math.abs(number(menu, "x") - number(rect("sort"), "x")) < 0.01,
                    "sort popup aligns with the left edge of the sort button");
        });
        chooseSort(context, true);
        List<String> descending = context.computeOnClient(client -> catalogIds());
        context.runOnClient(client -> {
            check((boolean) read(page(), "sortDescending"), "descending sort choice updates the direction");
            check(!(boolean) read(page(), "sortOpen"), "choosing a sort direction closes its menu");
            checkCatalogOrder(true);
        });
        click(context, () -> center(rect("sort")));
        chooseSort(context, false);
        context.runOnClient(client -> {
            check(!(boolean) read(page(), "sortDescending"), "ascending sort choice restores the direction");
            checkCatalogOrder(false);
            List<String> reversed = new ArrayList<>(catalogIds());
            java.util.Collections.reverse(reversed);
            check(reversed.equals(descending), "opposite sort directions reverse the complete catalog");
        });
        context.runOnClient(client -> check(before.equals(equipment()), "search and sort preserve the original equipment"));
    }

    private static void exerciseCardEdges(ClientGameTestContext context) {
        String previous = context.computeOnClient(client -> (String) read(page(), "previewSelection"));
        String id = context.computeOnClient(client -> catalogIds().getFirst());
        context.runOnClient(client -> write(page(), "previewSelection", CosmeticsState.NONE));
        click(context, () -> {
            Object bounds = card(0);
            return new double[]{number(bounds, "right") - 3, number(bounds, "bottom") - 3};
        });
        context.runOnClient(client -> check(id.equals(read(page(), "previewSelection")),
                "the bottom corner of the visible card receives its own click"));
        click(context, () -> {
            Object bounds = card(0);
            return new double[]{number(bounds, "centerX"), number(bounds, "bottom") + 3};
        });
        context.runOnClient(client -> check(id.equals(read(page(), "previewSelection")),
                "caption space below the card cannot toggle the selected cosmetic"));
        click(context, () -> {
            Object left = card(0), right = card(1);
            return new double[]{(number(left, "right") + number(right, "x")) / 2, number(left, "centerY")};
        });
        context.runOnClient(client -> {
            check(id.equals(read(page(), "previewSelection")),
                    "the gap between card columns cannot select either cosmetic");
            write(page(), "previewSelection", previous);
        });
    }

    private static void checkCatalogOrder(boolean descending) {
        List<?> items = (List<?>) call(page(), "allCatalogItems");
        Collator collator = Collator.getInstance(Lang.EN.equals(Lang.getActive()) ? Locale.ENGLISH : Locale.of("ru"));
        for (int i = 1; i < items.size(); i++) {
            int order = collator.compare(call(items.get(i - 1), "label"), call(items.get(i), "label"));
            check(descending ? order >= 0 : order <= 0, "catalog sorts displayed names in the chosen direction");
        }
    }

    private static List<String> catalogIds() {
        return ((List<?>) call(page(), "allCatalogItems")).stream().map(item -> (String) call(item, "id")).toList();
    }

    private static void chooseSort(ClientGameTestContext context, boolean descending) {
        click(context, () -> center(call(layout(), "sortOption", new Class<?>[]{int.class}, descending ? 1 : 0)));
    }

    private static void choosePreviewItem(ClientGameTestContext context) {
        context.waitTicks(6);
        checkItemHover(context, "itemTypeRect", 0, "tool");
        click(context, () -> center(call(layout(), "itemTypeRect", new Class<?>[]{int.class}, 0)));
        context.runOnClient(client -> check((boolean) read(page(), "materialPickerOpen"),
                "choosing an item type expands its material choices"));
        context.waitTicks(6);
        checkItemHover(context, "materialRect", 2, "material");
        click(context, () -> center(call(layout(), "materialRect", new Class<?>[]{int.class}, 2)));
        context.runOnClient(client -> check(((ItemStack) read(page(), "selectedPreviewItem")).isOf(Items.IRON_SWORD),
                "item material choice puts the selected sword in the preview hand"));
        screenshot(context, "cosmetics-redesign-item-picker");
        context.runOnClient(client -> check(MenuScreen.INSTANCE.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0),
                "Escape reaches the open item picker"));
        context.runOnClient(client -> check(!(boolean) read(page(), "itemPickerOpen"),
                "Escape collapses the preview item picker"));
        context.waitTicks(6);
    }

    private static void checkItemHover(ClientGameTestContext context, String rectMethod, int index, String name) {
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        Path idle = context.takeScreenshot("cosmetics-picker-" + name + "-muted");
        double[] point = cursor(context, () -> center(call(layout(), rectMethod, new Class<?>[]{int.class}, index)));
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(5);
        Path hover = context.takeScreenshot("cosmetics-picker-" + name + "-hover");
        System.out.println("Cosmetics page screenshot: " + idle);
        System.out.println("Cosmetics page screenshot: " + hover);
        double[] topLeft = cursor(context, () -> {
            Object slot = call(layout(), rectMethod, new Class<?>[]{int.class}, index);
            return new double[]{number(slot, "x") + 2, number(slot, "y") + 2};
        });
        double[] bottomRight = cursor(context, () -> {
            Object slot = call(layout(), rectMethod, new Class<?>[]{int.class}, index);
            return new double[]{number(slot, "right") - 2, number(slot, "bottom") - 2};
        });
        try {
            var idleImage = ImageIO.read(idle.toFile());
            var hoverImage = ImageIO.read(hover.toFile());
            int idlePeak = 0, hoverPeak = 0;
            int idleChroma = 0, hoverChroma = 0;
            for (int py = (int) Math.ceil(topLeft[1]); py < (int) bottomRight[1]; py++) {
                for (int px = (int) Math.ceil(topLeft[0]); px < (int) bottomRight[0]; px++) {
                    int idleRgb = idleImage.getRGB(px, py), hoverRgb = hoverImage.getRGB(px, py);
                    idlePeak = Math.max(idlePeak, Math.max((idleRgb >> 16) & 255,
                            Math.max((idleRgb >> 8) & 255, idleRgb & 255)));
                    hoverPeak = Math.max(hoverPeak, Math.max((hoverRgb >> 16) & 255,
                            Math.max((hoverRgb >> 8) & 255, hoverRgb & 255)));
                    int idleMin = Math.min((idleRgb >> 16) & 255, Math.min((idleRgb >> 8) & 255, idleRgb & 255));
                    int hoverMin = Math.min((hoverRgb >> 16) & 255, Math.min((hoverRgb >> 8) & 255, hoverRgb & 255));
                    idleChroma += Math.max((idleRgb >> 16) & 255, Math.max((idleRgb >> 8) & 255, idleRgb & 255)) - idleMin;
                    hoverChroma += Math.max((hoverRgb >> 16) & 255, Math.max((hoverRgb >> 8) & 255, hoverRgb & 255)) - hoverMin;
                }
            }
            check(hoverPeak > idlePeak + 20, "native " + name + " icon restores its full color on hover: idle="
                    + idlePeak + " hover=" + hoverPeak);
            if (name.equals("tool")) check(hoverChroma > idleChroma * 1.5,
                    "idle tools are desaturated grey instead of being darkened to black");
        } catch (java.io.IOException failure) {
            throw new AssertionError("Cannot inspect picker hover screenshots", failure);
        }
    }

    private static void exercisePreviewControls(ClientGameTestContext context) {
        List<String> equipped = context.computeOnClient(client -> equipment());
        ItemStack heldItem = context.computeOnClient(client -> client.player.getMainHandStack().copy());
        String preview = context.computeOnClient(client -> (String) read(page(), "previewSelection"));
        boolean hidden = context.computeOnClient(client -> (boolean) read(page(), "hideEquippedCosmetics"));
        List<String> catalog = context.computeOnClient(client -> catalogIds());
        click(context, () -> center(rect("hideEquipped")));
        context.runOnClient(client -> {
            check((boolean) read(page(), "hideEquippedCosmetics") != hidden,
                    "hide-equipped control toggles equipped cosmetics in the player preview");
            check(preview.equals(read(page(), "previewSelection")) && equipped.equals(equipment()),
                    "hiding equipped cosmetics preserves selection and equipment");
            check(catalog.equals(catalogIds()), "preview visibility preserves the available catalog");
        });
        click(context, () -> center(rect("hideEquipped")));
        context.waitTicks(5);
        System.out.println("Cosmetics page screenshot: " + context.takeScreenshot("cosmetics-redesign-visibility-tooltip"));
        click(context, () -> center(rect("itemPicker")));
        context.runOnClient(client -> check((boolean) read(page(), "itemPickerOpen"), "item button expands the preview item picker"));
        click(context, () -> center(rect("itemPicker")));
        context.runOnClient(client -> check(!(boolean) read(page(), "itemPickerOpen"),
                "separate item button collapses its picker without rotating the player"));
        click(context, () -> center(rect("itemPicker")));
        choosePreviewItem(context);
        context.runOnClient(client -> {
            check(!((ItemStack) read(page(), "selectedPreviewItem")).isEmpty(), "choosing an item equips the preview hand");
            check(equipped.equals(equipment()), "preview item choice preserves cosmetic equipment");
            check(ItemStack.areEqual(heldItem, client.player.getMainHandStack()),
                    "rendering a preview item restores the actual player's held item");
        });
        screenshot(context, "cosmetics-redesign-held-item");
        openSettingsForTest(context);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(6);
        captureSettings(context, "cosmetics-redesign-settings-with-held-item");
        click(context, () -> center(settingsRect("close")));
        context.waitTicks(5);
        click(context, () -> visibleCardPoint(0));
        context.runOnClient(client -> {
            String cleared = (String) read(page(), "previewSelection");
            check(CosmeticsState.NONE.equalsIgnoreCase(cleared), "clicking the selected catalog card clears the cosmetic preview selection");
            check(equipped.equals(equipment()), "clearing the fitting-room preview preserves equipped cosmetics");
        });
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(equipped.equals(equipment()), "empty-preview action leaves equipment unchanged"));
        screenshot(context, "cosmetics-redesign-preview-cleared");
        selectCard(context, 0);
        context.runOnClient(client -> {
            check(CosmeticsState.getInstance().isAvailable((String) read(page(), "previewSelection")),
                    "a catalog card restores the preview after clearing");
        });
        click(context, () -> center(rect("itemPicker")));
        context.waitTicks(6);
        double[] clearHover = cursor(context, () -> center(call(layout(), "itemClear")));
        context.getInput().setCursorPos(clearHover[0], clearHover[1]);
        context.waitTicks(5);
        System.out.println("Cosmetics page screenshot: " + context.takeScreenshot("cosmetics-picker-clear-tooltip"));
        click(context, () -> center(call(layout(), "itemClear")));
        context.runOnClient(client -> {
            check(((ItemStack) read(page(), "selectedPreviewItem")).isEmpty(), "item-picker clear removes the preview held item");
            check(!(boolean) read(page(), "itemPickerOpen") && !(boolean) read(page(), "materialPickerOpen"),
                    "clearing the preview item closes both picker rails");
            check(equipped.equals(equipment()), "clearing the held item preserves cosmetic equipment");
        });
        context.waitTicks(6);
    }

    private static String exerciseSelection(ClientGameTestContext context, int index) {
        List<?> items = context.computeOnClient(client -> (List<?>) call(page(), "allCatalogItems"));
        check(items.size() > index, "bundled category contains an available cosmetic");
        String id = (String) call(items.get(index), "id");
        List<String> before = context.computeOnClient(client -> equipment());
        selectCard(context, index);
        context.runOnClient(client -> {
            check(id.equals(read(page(), "previewSelection")), "card click selects the cosmetic preview");
            check(before.equals(equipment()), "previewing a card preserves every equipped cosmetic");
        });
        boolean equipped = context.computeOnClient(client -> CosmeticsState.getInstance().isEquipped(id));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) != equipped,
                "action button equips or removes the previewed cosmetic"));
        if (!equipped) screenshot(context, "cosmetics-equipped-" + id);
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) == equipped,
                "action button reverses equipping or removal"));
        return id;
    }

    private static void selectCard(ClientGameTestContext context, int index) {
        String id = context.computeOnClient(client -> catalogIds().get(index));
        boolean selected = context.computeOnClient(client -> id.equals(read(page(), "previewSelection")));
        click(context, () -> visibleCardPoint(index));
        if (selected) {
            context.runOnClient(client -> check(CosmeticsState.NONE.equals(read(page(), "previewSelection")),
                    "clicking the selected card toggles its preview off"));
            click(context, () -> visibleCardPoint(index));
        }
    }

    private static void checkActionToggle(ClientGameTestContext context) {
        String id = context.computeOnClient(client -> (String) read(page(), "previewSelection"));
        boolean equipped = context.computeOnClient(client -> CosmeticsState.getInstance().isEquipped(id));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) != equipped,
                "scaled action button receives clicks at its rendered position"));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) == equipped,
                "scaled action button restores the original equipment state"));
    }

    /** Exercises every model on the actual local player and samples its FPS/CPU cost. */
    private static void benchmarkOnPlayer(ClientGameTestContext context) {
        boolean profile = Boolean.getBoolean("phaze.cosmetics.performance");
        List<CosmeticsState.CosmeticEntry> catalog = context.computeOnClient(client ->
                List.copyOf(CosmeticsState.getInstance().getCatalog()));
        List<String> equipped = context.computeOnClient(client -> catalog.stream().map(CosmeticsState.CosmeticEntry::name)
                .filter(CosmeticsState.getInstance()::isEquipped).toList());
        boolean hudHidden = context.computeOnClient(client -> client.options.hudHidden);
        int fov = context.computeOnClient(client -> client.options.getFov().getValue());
        try {
            captureOnPlayer(context, profile, catalog, equipped);
        } finally {
            context.runOnClient(client -> {
                client.options.hudHidden = hudHidden;
                client.options.getFov().setValue(fov);
                client.options.sneakKey.setPressed(false);
                client.options.forwardKey.setPressed(false);
                CosmeticsState state = CosmeticsState.getInstance();
                for (var item : catalog) if (state.isEquipped(item.name())) state.setEquipped(item.name(), false);
                for (String id : equipped) {
                    state.setSelected(id);
                    state.setEquipped(id, true);
                }
            });
        }
    }

    private static void captureOnPlayer(ClientGameTestContext context, boolean profile,
                                         List<CosmeticsState.CosmeticEntry> catalog, List<String> equipped) {
        context.runOnClient(client -> {
            MenuScreen.INSTANCE.closeCosmeticsView();
            client.setScreen(null);
            client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            if (!profile) client.options.hudHidden = true;
            client.player.setYaw(0.0F);
            client.player.setHeadYaw(0.0F);
            client.player.setBodyYaw(0.0F);
            // Uncap the run-loop for this benchmark instead of flattening the
            // per-model differences at a fixed refresh rate. Restore both
            // options in runTest's finally block after all per-model samples.
            client.options.getEnableVsync().setValue(false);
            client.options.getMaxFps().setValue(260);
            client.getInactivityFpsLimiter().setMaxFps(10_000);
            CosmeticsState state = CosmeticsState.getInstance();
            for (String id : equipped) state.setEquipped(id, false);
            CosmeticsRenderer.resetRenderCosts();
        });
        context.waitTicks(profile ? 80 : 5);
        int baselineFps = profile ? averageFps(context) : 0;
        if (profile) System.out.println("Cosmetics world FPS baseline (no cosmetic): " + baselineFps);

        for (CosmeticsState.CosmeticEntry entry : catalog) {
            context.runOnClient(client -> {
                CosmeticsState state = CosmeticsState.getInstance();
                boolean rear = switch (entry.type()) { case WING, BACK, TAIL, TRAIL -> true; default -> false; };
                client.options.setPerspective(rear ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT);
                if (!profile) {
                    client.options.getFov().setValue(switch (entry.type()) {
                        case BOOTS -> 57;
                        case TAIL, HAND_EFFECT, AURA, PET -> 50;
                        case TRAIL -> 65;
                        case HALO -> 45;
                        default -> 40;
                    });
                    client.player.setPitch(entry.type() == CosmeticsState.CosmeticType.TRAIL ? 27 : rear ? 8 : -8);
                }
                state.setSelected(entry.name());
                state.setEquipped(entry.name(), true);
                check(state.isEquipped(entry.name()), "isolated cosmetic is equipped on the player: " + entry.name());
            });
            boolean trail = entry.type() == CosmeticsState.CosmeticType.TRAIL;
            if (trail) {
                context.runOnClient(client -> client.options.forwardKey.setPressed(true));
                context.waitTicks(10);
                context.runOnClient(client -> {
                    var stamps = (java.util.Deque<?>) rendererField("TRAIL_STAMPS");
                    check(!stamps.isEmpty(), "moving emits " + entry.name());
                    var origin = (net.minecraft.util.math.Vec3d) read(stamps.getLast(), "position");
                    var last = (net.minecraft.util.math.Vec3d) rendererField("lastTrailPosition");
                    check(Math.abs(origin.z - last.z + .18) < .01 && Math.abs(origin.x - last.x) <= .21,
                            "trail starts behind the player: " + entry.name());
                    if (entry.name().equals("glowing_arcane_runes_trail")) {
                        check(Math.abs(origin.y - last.y - .015) < .001, "runes rest on the ground");
                        check(stamps.stream().map(s -> ((Vec3d) read(s, "position")).x).distinct().count() == 2,
                                "runes alternate between feet");
                    } else check(origin.y - last.y >= .61 && origin.y - last.y <= .751, "trail starts near the waist: " + entry.name());
                });
            }
            if (!profile) {
                worldScreenshot(context, "cosmetics-world-" + entry.name());
                context.runOnClient(client -> check(((java.util.Map<?, ?>) rendererField("MODELS")).containsKey(entry.name()),
                        "rendered model is available on the player: " + entry.name()));
                if (entry.type() == CosmeticsState.CosmeticType.PET) {
                    context.runOnClient(client -> check(read(rendererField("LOCAL_PET"), "position") != null, "pet placed in world: " + entry.name()));
                }
                if (List.of("cute_arctic_penguin_pet", "gingerbread_cookie_pet", "glass_snowglobe_pet", "cute_watermelon_slice_pet").contains(entry.name())) {
                    context.runOnClient(client -> client.options.forwardKey.setPressed(true));
                    context.waitTicks(10);
                    context.runOnClient(client -> check((float) read(rendererField("LOCAL_PET"), "walkWeight") > .1F, "moving pet blends into walk: " + entry.name()));
                    worldScreenshot(context, "cosmetics-walk-" + entry.name());
                    context.runOnClient(client -> client.options.forwardKey.setPressed(false));
                    context.waitTicks(22);
                    context.runOnClient(client -> check((float) read(rendererField("LOCAL_PET"), "walkWeight") < .1F, "pet returns to idle: " + entry.name()));
                }
                if (trail) {
                    context.runOnClient(client -> client.options.forwardKey.setPressed(false));
                    context.waitTicks(32);
                    context.runOnClient(client -> check(((java.util.Collection<?>) rendererField("TRAIL_STAMPS")).isEmpty(),
                            "trail fades after stopping: " + entry.name()));
                }
                if (entry.type() == CosmeticsState.CosmeticType.WING && !List.of("amber_monarch_wings", "red_dragon_wings",
                        "clockwork_brass_wings", "origami_paper_wings", "abyssal_jellyfish_wings").contains(entry.name())) {
                    context.runOnClient(client -> client.options.sneakKey.setPressed(true));
                    context.waitTicks(18);
                    context.runOnClient(client -> check(client.player.isInSneakingPose(), "player crouched with " + entry.name()));
                    worldScreenshot(context, "cosmetics-fold-" + entry.name());
                    context.runOnClient(client -> client.options.sneakKey.setPressed(false));
                    context.waitTicks(16);
                }
                context.runOnClient(client -> CosmeticsState.getInstance().setEquipped(entry.name(), false));
                continue;
            }
            context.waitTicks(40); // Load/upload and settle before timing.
            context.runOnClient(client -> CosmeticsRenderer.resetRenderCosts());
            long sampleStarted = System.nanoTime();
            int averageFps = averageFps(context);
            long sampleNanos = Math.max(1L, System.nanoTime() - sampleStarted);
            WorldSample sample = context.computeOnClient(client -> {
                CosmeticsRenderer.RenderCost cost = CosmeticsRenderer.renderCostSnapshot().get(entry.name());
                return new WorldSample(averageFps, cost == null ? 0 : cost.calls(),
                        cost == null ? 0 : cost.totalNanos());
            });
            check(sample.renderCalls() > 0,
                    "equipped cosmetic is rendered on the real player: " + entry.name());
            double averageMicros = sample.totalRenderNanos() / (double) sample.renderCalls() / 1_000.0D;
            double cpuPercent = sample.totalRenderNanos() * 100.0D / sampleNanos;
            System.out.printf(java.util.Locale.ROOT,
                    "COSMETIC_PERF id=%s fps=%d delta=%+d render_us=%.2f cpu_percent=%.2f calls=%d%n",
                    entry.name(), sample.fps(), sample.fps() - baselineFps,
                    averageMicros, cpuPercent, sample.renderCalls());
            worldScreenshot(context, "cosmetics-world-" + entry.name());
            if (trail) context.runOnClient(client -> client.options.forwardKey.setPressed(false));
            context.runOnClient(client -> CosmeticsState.getInstance().setEquipped(entry.name(), false));
        }
        context.runOnClient(client -> check(((java.util.Set<?>) rendererField("FAILED_MODELS")).isEmpty(),
                "all equipped models decoded and uploaded in the real client"));
    }

    private static int averageFps(ClientGameTestContext context) {
        int total = 0;
        for (int sample = 0; sample < 3; sample++) {
            // Keep vanilla's inactivity limiter out of its 30/10 FPS AFK modes.
            context.runOnClient(client -> client.getInactivityFpsLimiter().onInput());
            context.waitTicks(20);
            total += context.computeOnClient(client -> client.getCurrentFps());
        }
        return total / 3;
    }

    private static void capturePastelFit(ClientGameTestContext context) {
        for (String effect : List.of("spectral_mist", "void_rings")) {
            context.runOnClient(client -> {
                var state = CosmeticsState.getInstance();
                state.setEquipped(effect, true);
                check(state.isEquipped(effect), effect + " on both hands");
            });
            context.waitTicks(12);
            worldScreenshot(context, "pastel-fit-" + effect);
        }
        for (String color : List.of("pink", "blue")) {
            String prefix = "pastel_" + color + "_";
            boolean pink = color.equals("pink");
            context.runOnClient(client -> {
                var state = CosmeticsState.getInstance();
                state.setEquipped("void_rings", false);
                client.options.getFov().setValue(46);
                client.player.setPitch(6);
                var outfit = List.of(pink ? "cat_ears" : "bunny_ears", pink ? "knit_mitts" : "goth_mitts",
                        pink ? "lace_stockings" : "platform_stockings", "heart_choker", "pleated_hoodie",
                        "cat_tail", "plush_pet", "heart_aura");
                for (String item : outfit) {
                    state.setSelected(prefix + item);
                    state.setEquipped(prefix + item, true);
                }
                for (String item : outfit) check(state.isEquipped(prefix + item), prefix + item + " in outfit");
            });
            for (var view : List.of(Perspective.THIRD_PERSON_FRONT, Perspective.THIRD_PERSON_BACK)) {
                context.runOnClient(client -> client.options.setPerspective(view));
                context.waitTicks(18);
                worldScreenshot(context, "pastel-fit-" + color + "-" + view);
            }
            context.runOnClient(client -> {
                client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                var state = CosmeticsState.getInstance();
                state.setEquipped(prefix + "garters", true);
                check(state.isEquipped(prefix + "garters"), "independent garters");
            });
            worldScreenshot(context, "pastel-fit-" + color + "-garters");
        }
    }

    private static void worldScreenshot(ClientGameTestContext context, String name) {
        context.waitTicks(2);
        Path screenshot = context.takeScreenshot(name);
        System.out.println("Cosmetic rendered on player: " + screenshot);
    }

    /** Dedicated front/profile views: a rear-only capture cannot validate chest straps. */
    private static void captureRedDragonFit(ClientGameTestContext context) {
        resize(context, 1280, 720);
        context.runOnClient(client -> {
            CosmeticsState state = CosmeticsState.getInstance();
            var dragon = state.resolveEntry("red_dragon_wings");
            check(dragon != null && dragon.attachmentDepthAdjustment() == 0.0F,
                    "Red Dragon sits flush on the back without a harness depth offset");
            check(state.getCatalog().stream()
                            .allMatch(entry -> entry.attachmentDepthAdjustment() == 0.0F),
                    "All cosmetic attachment depths are zero");
            state.setEquipped(state.getSelectedWing(), false);
            state.setEquipped(state.getSelectedHat(), false);
            state.setSelected(dragon.name());
            state.setEquipped(dragon.name(), true);
            write(page(), "previewSelection", dragon.name());
        });
        for (int yaw : new int[]{0, 45, 90, 180}) {
            context.runOnClient(client -> write(page(), "previewYaw", (float) yaw));
            context.waitTicks(10);
            screenshot(context, "red-dragon-fit-menu-" + yaw);
        }
        context.runOnClient(client -> {
            MenuScreen.INSTANCE.closeCosmeticsView();
            client.setScreen(null);
            client.player.setYaw(0.0F);
            client.player.setHeadYaw(0.0F);
            client.player.setBodyYaw(0.0F);
            client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        context.waitTicks(20);
        worldScreenshot(context, "red-dragon-fit-world-front");
        context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        context.waitTicks(5);
        worldScreenshot(context, "red-dragon-fit-world-back");
        System.out.println("Red Dragon fitting client checks passed: " + checks);
    }

    private static List<String> equipment() {
        CosmeticsState state = CosmeticsState.getInstance();
        return List.of(state.getSelectedWing(), state.getSelectedCape(), state.getSelectedHat(), state.getSelectedPet(),
                Boolean.toString(state.isWingEquipped()), Boolean.toString(state.isCapeEquipped()),
                Boolean.toString(state.isHatEquipped()), Boolean.toString(state.isPetEquipped()));
    }

    private static void clickCategory(ClientGameTestContext context, String category) {
        int index = context.computeOnClient(client -> List.of((String[]) read(page(), "CATEGORIES")).indexOf(category));
        check(index >= 0, "category available: " + category);
        click(context, () -> center(call(layout(), "categoryRect", new Class<?>[]{int.class}, index)));
        context.runOnClient(client -> {
            check(category.equals(read(page(), "category")), "category navigation receives the pointer: " + category);
            check((double) read(page(), "catalogScroll") == 0 && (double) read(page(), "smoothedCatalogScroll") == 0,
                    "category change resets both catalog scroll positions");
            List<String> expected = CosmeticsCatalog.entries().stream()
                    .filter(entry -> "ALL".equals(category) || entry.category().name().equals(category))
                    .map(CosmeticsCatalog.Definition::id).sorted().toList();
            check(!expected.isEmpty() && catalogIds().stream().sorted().toList().equals(expected),
                    "category shows the curated Blockbench models: " + category);
        });
    }

    private static void checkLayout() {
        Object panel = rect("previewPanel");
        Object stage = rect("playerViewport");
        Object action = rect("action");
        Object categories = rect("categories");
        Object catalog = rect("catalog");
        check(number(categories, "right") < number(catalog, "x"), "category rail stays left of the collection");
        check(number(catalog, "right") < number(panel, "x"), "collection stays left of the fitting room");
        for (int i = 0; i < ((String[]) read(page(), "CATEGORIES")).length; i++) {
            Object category = call(layout(), "categoryRect", new Class<?>[]{int.class}, i);
            check(number(category, "y") >= number(categories, "y")
                            && number(category, "bottom") <= number(categories, "bottom"),
                    "category remains inside the rail at every window size: " + i);
        }
        check(number(stage, "height") > 0, "player stage has usable height");
        check(number(stage, "bottom") <= number(action, "y"), "player stays above the action button");
        check(number(action, "y") > number(panel, "bottom"), "action sits below the fitting room with a visible gap");
        check(number(action, "bottom") <= number(catalog, "bottom"), "action fits within the cosmetics page height");
        check((int) call(layout(), "columns") == 2, "collection keeps two wide cards per row at every window size");
        Object firstCard = card(0), secondCard = card(1);
        Object firstCell = call(layout(), "cardRect", new Class<?>[]{int.class, double.class},
                0, read(page(), "smoothedCatalogScroll"));
        Object thumbnail = call(layout(), "thumbnailRect", new Class<?>[]{firstCell.getClass()}, firstCell);
        check(Math.abs(number(thumbnail, "bottom") - number(firstCard, "bottom")) < 0.01,
                "headwear thumbnails reach the exact bottom edge of the card surface");
        check(Math.abs(number(secondCard, "x") - number(firstCard, "right") - 4) < 0.01,
                "card columns keep the requested compact four-unit gap");
        Object firstSortOption = call(layout(), "sortOption", new Class<?>[]{int.class}, 0);
        Object secondSortOption = call(layout(), "sortOption", new Class<?>[]{int.class}, 1);
        check(Math.abs(number(secondSortOption, "y") - number(firstSortOption, "bottom") - 2) < 0.01,
                "sort choices keep a two-unit gap between their backgrounds");
        Object itemRail = call(layout(), "itemRail");
        Object materialRail = call(layout(), "materialRail");
        check(number(itemRail, "x") >= number(rect("itemPicker"), "right") + 4
                        && Math.abs(number(itemRail, "y") - number(rect("itemPicker"), "y")) < 0.1,
                "tool choices open to the right of the trigger with a separate background and visible gap");
        check(number(materialRail, "y") >= number(rect("itemPicker"), "bottom") + 4,
                "material choices stay separate from the tool choices");
        for (String name : List.of("search", "sort", "hideEquipped", "itemPicker", "outfit")) {
            Object control = rect(name);
            check(number(control, "width") > 0 && number(control, "height") > 0,
                    "toolbar control has a usable hit target at every window size: " + name);
        }
    }

    private static void checkSettingsLayout() {
        Object hide = settingsRect("hideRow");
        Object toggle = settingsRect("toggle");
        Object motion = settingsRect("motionRow");
        Object slider = settingsRect("slider");
        check(number(toggle, "x") >= number(hide, "x") && number(toggle, "right") <= number(hide, "right"),
                "hide-elytra toggle fits inside its settings row");
        check(number(slider, "width") > 0 && number(slider, "y") >= number(motion, "y")
                        && number(slider, "bottom") <= number(motion, "bottom"),
                "wing motion slider fits inside its settings row");
        for (int i = 0; i < 4; i++) {
            Object extra = call(call(settingsPanel(), "layout"), "extraSliderRect", new Class<?>[]{int.class}, i);
            check(number(extra, "width") > 0 && number(extra, "height") > 0,
                    "extra motion slider has a usable hit target: " + i);
        }
        for (int i = 0; i < CosmeticsState.Visibility.values().length; i++) {
            Object visibility = call(call(settingsPanel(), "layout"), "visibilityRect", new Class<?>[]{int.class}, i);
            check(number(visibility, "width") > 0 && number(visibility, "height") > 0,
                    "visibility option has a usable hit target: " + i);
        }
    }

    private static Object layout() { return call(page(), "layout"); }
    private static Object rect(String name) { return call(layout(), name); }
    private static Object settingsPanel() { return read(page(), "settingsPanel"); }
    private static Object settingsRect(String name) { return call(call(settingsPanel(), "layout"), name); }
    private static double number(Object owner, String accessor) { return ((Number) call(owner, accessor)).doubleValue(); }
    private static double[] center(Object rectangle) { return new double[]{number(rectangle, "centerX"), number(rectangle, "centerY")}; }
    private static Object card(int index) {
        return call(layout(), "cardVisualRect", new Class<?>[]{int.class, double.class}, index, read(page(), "smoothedCatalogScroll"));
    }
    private static double[] visibleCardPoint(int index) {
        Object card = card(index);
        Object viewport = rect("catalog");
        return new double[]{number(card, "centerX"),
                (Math.max(number(card, "y"), number(viewport, "y"))
                        + Math.min(number(card, "bottom"), number(viewport, "bottom"))) / 2};
    }
    private static double[] sliderPoint(double progress) {
        Object slider = settingsRect("slider");
        return new double[]{number(slider, "x") + number(slider, "width") * progress, number(slider, "centerY")};
    }
    private static double[] extraSliderPoint(int index, double progress) {
        Object slider = call(call(settingsPanel(), "layout"), "extraSliderRect", new Class<?>[]{int.class}, index);
        return new double[]{number(slider, "x") + number(slider, "width") * progress, number(slider, "centerY")};
    }

    private static CosmeticsViewComponent page() {
        try {
            Field field = MenuScreen.class.getDeclaredField("cosmeticsView");
            field.setAccessible(true);
            return (CosmeticsViewComponent) field.get(MenuScreen.INSTANCE);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect the active cosmetics page", failure);
        }
    }

    private static Object read(Object owner, String name) {
        try {
            Field field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect cosmetics " + name, failure);
        }
    }

    private static Object call(Object owner, String name) {
        return call(owner, name, new Class<?>[0]);
    }

    private static Object call(Object owner, String name, Class<?>[] parameters, Object... arguments) {
        try {
            Method method = owner.getClass().getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method.invoke(owner, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect cosmetics layout " + name, failure);
        }
    }

    private static void write(Object owner, String name, Object value) {
        try {
            Field field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(owner, value);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot exercise cosmetics " + name, failure);
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static double[] cursor(ClientGameTestContext context, Supplier<double[]> logicalPoint) {
        return context.computeOnClient(client -> {
            double[] point = logicalPoint.get();
            MenuScreen menu = MenuScreen.INSTANCE;
            double centerX = menu.x + menu.width / 2.0;
            double centerY = menu.y + menu.height / 2.0;
            double physicalScale = menu.getOverlayRenderScale() * client.getWindow().getScaleFactor();
            double scale = MenuUiSettings.getInstance().getGuiScale();
            return new double[]{(centerX + (point[0] - centerX) * scale) * physicalScale,
                    (centerY + (point[1] - centerY) * scale) * physicalScale};
        });
    }

    private static void click(ClientGameTestContext context, Supplier<double[]> point) {
        double[] position = cursor(context, point);
        context.getInput().setCursorPos(position[0], position[1]);
        context.getInput().pressMouse(0);
        context.getInput().releaseMouse(0);
        context.waitTicks(2);
    }

    private static void drag(ClientGameTestContext context, Supplier<double[]> from, Supplier<double[]> to) {
        double[] start = cursor(context, from);
        double[] end = cursor(context, to);
        context.getInput().setCursorPos(start[0], start[1]);
        // GLFW cursor events settle on the next frame; press inside the new target,
        // not at the end of the preceding drag (which may be outside the viewport).
        context.waitTicks(1);
        context.getInput().holdMouse(0);
        context.getInput().setCursorPos(end[0], end[1]);
        context.waitTicks(2);
        context.getInput().releaseMouse(0);
    }

    private record WorldSample(int fps, long renderCalls, long totalRenderNanos) { }
    private record Saved(String language, String theme, float scale, int width, int height,
                         Perspective perspective, boolean vsync, int maxFps,
                         String selectedWing, String selectedHat,
                         boolean wingEquipped, boolean hatEquipped, boolean hideElytra,
                         float wingMotion, CosmeticsState.Visibility visibility) { }
}
