package vorga.phazeclient.implement.cosmetics;

import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Standalone checks without a live game, profile directory or HTTP server. */
public final class CosmeticsSyncChecks {
    public static void main(String[] args) throws ReflectiveOperationException {
        JsonObject profile = new JsonObject();
        profile.addProperty("selectedPet", "glass_snowglobe_pet");
        profile.addProperty("petEquipped", true);
        CosmeticsState.PetProfile.migrate(profile);
        check(profile.get("selected_pet").equals(profile.get("selectedPet"))
                && profile.get("equipped_pet").getAsBoolean(), "legacy pet lost");
        profile.addProperty("selected_pet", "gingerbread_cookie_pet");
        profile.addProperty("equipped_pet", false);
        CosmeticsState.PetProfile.migrate(profile);
        check(profile.get("selected_pet").getAsString().equals("gingerbread_cookie_pet")
                && !profile.get("equipped_pet").getAsBoolean(), "modern slot overwritten");

        CosmeticsSyncService sync = CosmeticsSyncService.getInstance();
        UUID id = UUID.randomUUID();
        JsonObject event = new JsonObject();
        event.addProperty("playerUuid", id.toString());
        var outfit = new java.util.EnumMap<CosmeticsState.CosmeticType, String>(CosmeticsState.CosmeticType.class);
        for (var item : CosmeticsCatalog.entries()) {
            outfit.put(item.type(), item.id());
            String encoded = CosmeticIds.encode(outfit::get);
            check(CosmeticIds.decode(encoded, true).equals(outfit), "round trip " + item.id());
        }
        String full = CosmeticIds.encode(outfit::get);
        check(full.equals("p211722131340f51560f70f811911a0eb10c11d11"), "server slot ranges changed");
        check(CosmeticIds.decode("none|none|none|glass_snowglobe_pet", true).isEmpty(), "legacy ID accepted");
        check(CosmeticIds.decode("p2101102", true).isEmpty(), "duplicate slot accepted");
        event.addProperty("cosmetic", full);
        event.addProperty("equipped", true);
        event.addProperty("updatedAt", 1L);
        event.addProperty("source", "other");
        sync.acceptEvent(event);
        Map<?, ?> states = (Map<?, ?>) field(sync, "states");
        Map<?, ?> confirmed = (Map<?, ?>) field(sync, "confirmedAt");
        check(states.isEmpty() && confirmed.isEmpty(), "foreign event accepted");
        event.remove("source");
        sync.acceptEvent(event);
        check(states.containsKey(id) && confirmed.containsKey(id), "legacy event ignored");
        outfit.forEach((type, name) -> check(name.equals(sync.selectionFor(id, type)), "missing " + type));
        event.addProperty("source", "phaze");
        event.addProperty("cosmetic", CosmeticIds.encode(type -> null));
        event.addProperty("equipped", false);
        event.addProperty("updatedAt", 2L);
        sync.acceptEvent(event);
        outfit.forEach((type, name) -> check(sync.selectionFor(id, type) == null, "not cleared " + type));

        int epoch = (int) field(sync, "cacheEpoch");
        sync.requestRefresh();
        var apply = CosmeticsSyncService.class.getDeclaredMethod("applyRoster",
                int.class, long.class, List.class, Map.class);
        apply.setAccessible(true);
        UUID extra = UUID.randomUUID();
        apply.invoke(sync, epoch, Long.MAX_VALUE, List.of(id, extra), Map.of(extra, states.get(id)));
        check(states.containsKey(id) && !states.containsKey(extra) && confirmed.isEmpty(), "stale roster applied");
        var failed = CosmeticsSyncService.class.getDeclaredMethod("queryFailed", int.class, List.class, int.class);
        failed.setAccessible(true);
        failed.invoke(sync, epoch, List.of(id), 403);
        check(confirmed.isEmpty(), "stale rejection confirmed a player");
        apply.invoke(sync, epoch + 1, Long.MAX_VALUE, List.of(id), Map.of());
        check(states.isEmpty() && confirmed.containsKey(id), "fresh negative response ignored");

        var retry = CosmeticsSyncService.class.getDeclaredMethod("retryPublish", int.class);
        retry.setAccessible(true);
        for (int status : new int[]{429, 503, 0}) {
            long before = System.currentTimeMillis();
            retry.invoke(sync, status);
            long delay = status == 429 ? 65_000L : 5_000L;
            long deadline = (long) field(sync, "nextPublishAllowedMs");
            check(deadline >= before + delay && deadline <= System.currentTimeMillis() + delay
                    && (long) field(sync, "publishAfterMs") < Long.MAX_VALUE, "incorrect retry for " + status);
        }
    }

    private static Object field(CosmeticsSyncService sync, String name) throws ReflectiveOperationException {
        var field = CosmeticsSyncService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(sync);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
