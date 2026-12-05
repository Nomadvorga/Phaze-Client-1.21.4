package vorga.phazeclient.implement.cosmetics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import vorga.phazeclient.base.util.Lang;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Persistent state and curated local catalog for the standalone cosmetics page. */
public final class CosmeticsState {
    public static final String NONE = "None";

    /** Retained as source-compatible identifiers for older renderer/UI call sites. */
    @Deprecated public static final String WIMGS = "wimgs";
    @Deprecated public static final String FLUFFY_WINGS = "fluffy_wings";
    @Deprecated public static final String GOLDFISH_PET = "goldfish_pet";
    @Deprecated public static final String BIRB_COMPANION = "birb";
    @Deprecated public static final String TURTLE_HAT = "turtle_hat";

    public static final String DEFAULT_WING = "amber_monarch_wings";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long FILE_EXISTS_RECHECK_MS = 1_000L;

    private static final CosmeticsState INSTANCE = new CosmeticsState();

    private String selectedWing = DEFAULT_WING;
    private String selectedCape = NONE;
    private String selectedHat = NONE;
    private String selectedPet = NONE;
    private boolean wingEquipped = true;
    private boolean capeEquipped;
    private boolean hatEquipped;
    private boolean petEquipped;
    private boolean hideElytra = true;
    private float wingMotion = 5.5F;
    private float petFollowIntensity = 0.75F;
    private List<CosmeticEntry> catalog = List.of();
    private final java.util.Map<Path, Boolean> fileExists = new java.util.HashMap<>();
    private long fileExistsCheckedMs = Long.MIN_VALUE / 2;

    private CosmeticsState() {
        installBundledModels();
        refreshCatalog();
        load();
    }

    public static CosmeticsState getInstance() {
        return INSTANCE;
    }

    public synchronized String getSelected() {
        return selectedWing;
    }

    /** Selects a curated wing/hat id, or clears the selected wing with {@link #NONE}. */
    public synchronized void setSelected(String selected) {
        if (selected == null || selected.isBlank()) return;
        if (NONE.equalsIgnoreCase(selected)) {
            setSelectedWing(NONE);
            return;
        }
        CosmeticEntry entry = resolveEntry(selected);
        if (entry == null) return;
        if (entry.type() == CosmeticType.WING) {
            setSelectedWing(entry.name());
        } else {
            setSelectedHat(entry.name());
        }
    }

    /** Selects a curated head cosmetic or clears that slot with {@link #NONE}. */
    public synchronized void setSelectedHat(String selected) {
        if (selected == null || selected.isBlank()) return;
        String canonical = NONE;
        if (!NONE.equalsIgnoreCase(selected)) {
            CosmeticEntry entry = resolveEntry(selected);
            if (entry == null || entry.type() != CosmeticType.HAT) return;
            canonical = entry.name();
        }
        if (selectedHat.equalsIgnoreCase(canonical)) return;
        selectedHat = canonical;
        if (NONE.equalsIgnoreCase(selectedHat)) hatEquipped = false;
        save();
        CosmeticsSyncService.getInstance().publishLocalState();
    }

    private void setSelectedWing(String selected) {
        if (selectedWing.equalsIgnoreCase(selected)) return;
        selectedWing = selected;
        save();
        CosmeticsSyncService.getInstance().publishLocalState();
    }

    public synchronized boolean isEquipped() {
        return isWingEquipped() || isHatEquipped();
    }

    public synchronized void setEquipped(boolean equipped) {
        setEquipped(selectedWing, equipped);
    }

    public synchronized String getSelectedWing() {
        return selectedWing;
    }

    /** Deprecated wire slot retained for the unchanged cosmetics sync payload. */
    @Deprecated
    public synchronized String getSelectedCape() {
        return NONE;
    }

    public synchronized String getSelectedHat() {
        return selectedHat;
    }

    /** Deprecated wire slot retained for the unchanged cosmetics sync payload. */
    @Deprecated
    public synchronized String getSelectedPet() {
        return NONE;
    }

    public synchronized boolean isWingEquipped() {
        return wingEquipped && !NONE.equalsIgnoreCase(selectedWing);
    }

    /** Deprecated compatibility method; the curated catalog has no capes. */
    @Deprecated
    public synchronized boolean isCapeEquipped() {
        return false;
    }

    public synchronized boolean isHatEquipped() {
        return hatEquipped && !NONE.equalsIgnoreCase(selectedHat);
    }

    /** Deprecated compatibility method; the curated catalog has no pets. */
    @Deprecated
    public synchronized boolean isPetEquipped() {
        return false;
    }

    public synchronized boolean isEquipped(String cosmetic) {
        if (cosmetic == null) return false;
        CosmeticEntry entry = resolveEntry(cosmetic);
        if (entry == null) return false;
        return entry.type() == CosmeticType.WING
                ? isWingEquipped() && selectedWing.equalsIgnoreCase(entry.name())
                : isHatEquipped() && selectedHat.equalsIgnoreCase(entry.name());
    }

    public synchronized void setEquipped(String cosmetic, boolean equipped) {
        if (cosmetic == null || NONE.equalsIgnoreCase(cosmetic)) return;
        CosmeticEntry entry = resolveEntry(cosmetic);
        if (entry == null) return;
        if (entry.type() == CosmeticType.WING) {
            if (wingEquipped == equipped) return;
            wingEquipped = equipped;
        } else {
            if (hatEquipped == equipped) return;
            hatEquipped = equipped;
        }
        save();
        CosmeticsSyncService.getInstance().publishLocalState();
    }

    public synchronized boolean isHideElytra() {
        return hideElytra;
    }

    public synchronized void setHideElytra(boolean hideElytra) {
        this.hideElytra = hideElytra;
        save();
    }

    public synchronized float getWingMotion() {
        return wingMotion;
    }

    public synchronized void setWingMotion(float wingMotion) {
        this.wingMotion = Math.max(0.0F, Math.min(16.0F, wingMotion));
        save();
    }

    /** Retained for compatibility; no pet entry is part of the catalog. */
    @Deprecated
    public synchronized float getPetFollowIntensity() {
        return petFollowIntensity;
    }

    /** Retained for compatibility; no pet entry is part of the catalog. */
    @Deprecated
    public synchronized void setPetFollowIntensity(float intensity) {
        petFollowIntensity = Math.max(0.0F, Math.min(1.0F, intensity));
        save();
    }

    public synchronized boolean isAvailable(String cosmetic) {
        return resolveEntry(cosmetic) != null;
    }

    public synchronized List<CosmeticEntry> getCatalog() {
        return catalog;
    }

    /** Rebuilds from the curated metadata only; unrelated local files are ignored. */
    public synchronized void refreshCatalog() {
        List<CosmeticEntry> entries = new ArrayList<>();
        Path directory = cosmeticsDirectory();
        try {
            Files.createDirectories(directory);
            for (CosmeticsCatalog.Definition definition : CosmeticsCatalog.entries()) {
                Path model = directory.resolve(definition.fileName());
                if (Files.isRegularFile(model)) {
                    entries.add(new CosmeticEntry(
                            definition.id(), model, "", definition.type(),
                            definition.category(), definition.attachmentGroup(),
                            definition.attachmentDepthAdjustment()
                    ));
                }
            }
        } catch (Throwable ignored) {
            // An unavailable local directory produces an empty catalog.
        }
        entries.sort(Comparator.comparing(CosmeticEntry::category)
                .thenComparing(CosmeticEntry::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(CosmeticEntry::name));
        catalog = List.copyOf(entries);
        fileExists.clear();
        fileExistsCheckedMs = Long.MIN_VALUE / 2;
    }

    public synchronized Path resolveModelPath(String cosmetic) {
        CosmeticEntry entry = resolveEntry(cosmetic);
        return entry == null ? null : entry.file();
    }

    public synchronized CosmeticEntry resolveEntry(String cosmetic) {
        if (cosmetic == null) return null;
        for (CosmeticEntry entry : catalog) {
            if (entry.name().equalsIgnoreCase(cosmetic) && fileExists(entry.file())) {
                return entry;
            }
        }
        return null;
    }

    /** Rendering asks per card and frame; limit file-stat checks to once per second. */
    private boolean fileExists(Path file) {
        long now = Util.getMeasuringTimeMs();
        if (now - fileExistsCheckedMs >= FILE_EXISTS_RECHECK_MS) {
            fileExists.clear();
            fileExistsCheckedMs = now;
        }
        return fileExists.computeIfAbsent(file, Files::isRegularFile);
    }

    public Path cosmeticsDirectory() {
        MinecraftClient client = MinecraftClient.getInstance();
        Path runDirectory = client != null && client.runDirectory != null
                ? client.runDirectory.toPath()
                : Path.of(".");
        return runDirectory.resolve("Phaze").resolve("cosmetics");
    }

    /** Installs the 24 bundled models without replacing user-provided same-name files. */
    private void installBundledModels() {
        Path directory = cosmeticsDirectory();
        // The curated catalog ignores legacy files. Do not delete files from
        // the player's directory: a same-name model might be their own work.
        for (CosmeticsCatalog.Definition definition : CosmeticsCatalog.entries()) {
            Path target = directory.resolve(definition.fileName());
            if (Files.isRegularFile(target)) continue;
            String resource = "/assets/phaze/cosmetics/models/" + definition.fileName();
            try (InputStream input = CosmeticsState.class.getResourceAsStream(resource)) {
                if (input == null) continue;
                Files.createDirectories(directory);
                Files.copy(input, target);
            } catch (Throwable ignored) {
                // Preserve usability when resources are missing or the directory is read-only.
            }
        }
    }

    private Path settingsFile() {
        return cosmeticsDirectory().resolve("settings.json");
    }

    private synchronized void load() {
        try {
            Path file = settingsFile();
            if (!Files.isRegularFile(file)) return;

            JsonObject object = JsonParser.parseString(
                    Files.readString(file, StandardCharsets.UTF_8)
            ).getAsJsonObject();
            if (object.has("selectedWing") || object.has("selectedCape")
                    || object.has("selectedHat") || object.has("selectedPet")) {
                String storedWing = stringValue(object, "selectedWing", DEFAULT_WING);
                selectedWing = NONE.equalsIgnoreCase(storedWing) ? NONE
                        : validSelection(storedWing, CosmeticType.WING) ? canonicalId(storedWing) : DEFAULT_WING;
                selectedHat = validSelection(stringValue(object, "selectedHat", NONE), CosmeticType.HAT)
                        ? canonicalId(stringValue(object, "selectedHat", NONE)) : NONE;
                wingEquipped = booleanValue(object, "wingEquipped", true);
                hatEquipped = validSelection(stringValue(object, "selectedHat", NONE), CosmeticType.HAT)
                        && booleanValue(object, "hatEquipped", false);
            } else {
                String legacy = stringValue(object, "selected", DEFAULT_WING);
                boolean equipped = booleanValue(object, "equipped", true);
                CosmeticEntry legacyEntry = resolveEntry(legacy);
                if (NONE.equalsIgnoreCase(legacy)) {
                    selectedWing = NONE;
                    wingEquipped = false;
                } else if (legacyEntry != null && legacyEntry.type() == CosmeticType.HAT) {
                    selectedHat = legacyEntry.name();
                    hatEquipped = equipped;
                    wingEquipped = false;
                } else if (legacyEntry != null && legacyEntry.type() == CosmeticType.WING) {
                    selectedWing = legacyEntry.name();
                    wingEquipped = equipped;
                } else {
                    selectedWing = DEFAULT_WING;
                    wingEquipped = equipped;
                }
            }

            selectedCape = NONE;
            selectedPet = NONE;
            capeEquipped = false;
            petEquipped = false;
            hideElytra = booleanValue(object, "hideElytra", true);
            wingMotion = Math.max(0.0F, Math.min(16.0F, floatValue(object, "wingMotion", 5.5F)));
            petFollowIntensity = Math.max(0.0F, Math.min(1.0F,
                    floatValue(object, "petFollowIntensity", 0.75F)));
        } catch (Throwable ignored) {
            // A malformed local preference file must never prevent startup.
        }
    }

    private boolean validSelection(String id, CosmeticType type) {
        if (id == null || id.isBlank() || NONE.equalsIgnoreCase(id)) return false;
        CosmeticEntry entry = resolveEntry(id);
        return entry != null && entry.type() == type;
    }

    private String canonicalId(String id) {
        CosmeticEntry entry = resolveEntry(id);
        return entry == null ? id : entry.name();
    }

    private static String stringValue(JsonObject object, String key, String fallback) {
        try {
            return object.has(key) && !object.get(key).isJsonNull()
                    ? object.get(key).getAsString() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static boolean booleanValue(JsonObject object, String key, boolean fallback) {
        try {
            return object.has(key) && !object.get(key).isJsonNull()
                    ? object.get(key).getAsBoolean() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static float floatValue(JsonObject object, String key, float fallback) {
        try {
            return object.has(key) && !object.get(key).isJsonNull()
                    ? object.get(key).getAsFloat() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private synchronized void save() {
        try {
            Path file = settingsFile();
            Files.createDirectories(file.getParent());
            JsonObject object = new JsonObject();
            object.addProperty("selectedWing", selectedWing);
            object.addProperty("selectedCape", NONE);
            object.addProperty("selectedHat", selectedHat);
            object.addProperty("selectedPet", NONE);
            object.addProperty("wingEquipped", wingEquipped);
            object.addProperty("capeEquipped", false);
            object.addProperty("hatEquipped", hatEquipped);
            object.addProperty("petEquipped", false);
            object.addProperty("hideElytra", hideElytra);
            object.addProperty("wingMotion", wingMotion);
            object.addProperty("petFollowIntensity", petFollowIntensity);
            Files.writeString(file, GSON.toJson(object), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            // Cosmetic preferences are non-critical; rendering can continue.
        }
    }

    public static boolean isCape(String cosmetic) {
        return false;
    }

    public static boolean isWing(String cosmetic) {
        return typeOf(cosmetic) == CosmeticType.WING;
    }

    public static boolean isHat(String cosmetic) {
        return typeOf(cosmetic) == CosmeticType.HAT;
    }

    public static boolean isPet(String cosmetic) {
        return false;
    }

    /** Unknown and unavailable ids safely retain the historical wing fallback. */
    public static CosmeticType typeOf(String cosmetic) {
        CosmeticsState state = INSTANCE;
        CosmeticEntry entry = state == null ? null : state.resolveEntry(cosmetic);
        return entry == null ? CosmeticType.WING : entry.type();
    }

    /** Returns the curated English or Russian label for a stable catalog id. */
    public static String displayNameFor(String cosmetic) {
        if (cosmetic == null) return "";
        String id = cosmetic.toLowerCase(Locale.ROOT);
        String key = "cosmetics.name." + id;
        String localized = Lang.t(key);
        return localized != null && !localized.equals(key) ? localized : titleCaseId(id);
    }

    private static String titleCaseId(String id) {
        String[] parts = id.replace('-', '_').split("_+");
        StringBuilder title = new StringBuilder(id.length());
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (title.length() > 0) title.append(' ');
            title.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) title.append(part.substring(1));
        }
        return title.toString();
    }

    public record CosmeticEntry(
            String name,
            Path file,
            String textureVariant,
            CosmeticType type,
            CosmeticsCatalog.Category category,
            String attachmentGroup,
            float attachmentDepthAdjustment
    ) {
        /** Legacy constructor defaults to wing metadata; catalog entries use explicit metadata. */
        public CosmeticEntry(String name, Path file, String textureVariant) {
            this(name, file, textureVariant, CosmeticType.WING, CosmeticsCatalog.Category.WINGS, "", 0.0F);
        }
    }

    public enum CosmeticType {
        WING,
        HAT
    }

}
