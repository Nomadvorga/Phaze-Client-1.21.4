package vorga.phazeclient.api.system.discord;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import vorga.phazeclient.api.system.discord.utils.DiscordRichPresence;
import vorga.phazeclient.api.system.discord.utils.RPCButton;
import vorga.phazeclient.implement.features.modules.other.DiscordRpc;

import java.util.Locale;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Rich Presence over Discord's local IPC pipe; no native RPC library. */
public class DiscordManager {
    private final DiscordDaemonThread discordDaemonThread = new DiscordDaemonThread();
    private final Object refreshLock = new Object();
    private final DiscordIpcClient ipc = new DiscordIpcClient("1500846872087105639", this::ready);
    private volatile boolean running;
    private volatile DiscordInfo info = new DiscordInfo("Unknown", "", "");
    private final long startTimestamp = System.currentTimeMillis() / 1000;
    private volatile long worldJoinTimestamp = startTimestamp;
    private boolean refreshRequested;

    public synchronized void init() {
        if (discordDaemonThread.getState() != Thread.State.NEW) return;
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) return;
        running = true;
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> onWorldJoin());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> requestPresenceRefresh());
        discordDaemonThread.setDaemon(true);
        discordDaemonThread.start();
    }

    /** Does not wait for a blocked pipe or disk operation on the client thread. */
    public void stopRPC() {
        running = false;
        discordDaemonThread.interrupt();
        requestPresenceRefresh();
        ipc.close();
    }

    public void requestPresenceRefresh() {
        synchronized (refreshLock) {
            refreshRequested = true;
            refreshLock.notifyAll();
        }
    }

    private void ready(DiscordIpcClient.User user) {
        String avatar = user.avatar().isEmpty() ? ""
                : "https://cdn.discordapp.com/avatars/" + user.id() + "/" + user.avatar() + ".png";
        info = new DiscordInfo(user.username(), avatar, user.id());
    }

    /** Minecraft state and settings are read only on Minecraft's client thread. */
    private DiscordRichPresence createPresence() {
        DiscordRpc rpc = DiscordRpc.getInstance();
        if (rpc == null || !rpc.isEnabled()) return null;
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean inWorld = mc != null && mc.world != null && mc.player != null;
        if (rpc.hideInMenus.isValue() && !inWorld) return null;

        String server = "Singleplayer";
        if (mc != null && mc.getCurrentServerEntry() != null) {
            String address = mc.getCurrentServerEntry().address;
            server = rpc.showServerName.isValue() && address != null ? address : "Multiplayer";
        }
        String dimension = inWorld ? mc.world.getRegistryKey().getValue().getPath() : "menu";
        String player = inWorld ? mc.player.getGameProfile().getName() : "";
        String gamemode = "?";
        if (inWorld && mc.interactionManager != null && mc.interactionManager.getCurrentGameMode() != null) {
            gamemode = mc.interactionManager.getCurrentGameMode().getName();
        }
        String health = inWorld ? String.valueOf((int) mc.player.getHealth()) : "0";
        DiscordRichPresence.Builder builder = new DiscordRichPresence.Builder()
                .setLargeImage("https://i.imgur.com/wJLeuBG.gif", "Phaze Client");
        String details = applyTokens(rpc.detailsTemplate.getText(), server, dimension, player, gamemode, health);
        String state = applyTokens(rpc.stateTemplate.getText(), server, dimension, player, gamemode, health);
        if (!details.isEmpty()) builder.setDetails(details);
        if (!state.isEmpty()) builder.setState(state);
        switch (rpc.elapsedMode.getSelected()) {
            case "World" -> builder.setStartTimestamp(worldJoinTimestamp);
            case "Off" -> { }
            default -> builder.setStartTimestamp(startTimestamp);
        }
        return builder.setButtons(new RPCButton("Telegram Channel", "https://t.me/PhazeClient")).build();
    }

    private static String applyTokens(String template, String server, String dimension,
                                      String player, String gamemode, String health) {
        if (template == null || template.isEmpty()) return "";
        return template.replace("{server}", server).replace("{dimension}", dimension)
                .replace("{player}", player).replace("{gamemode}", gamemode).replace("{health}", health);
    }

    public void onWorldJoin() {
        worldJoinTimestamp = System.currentTimeMillis() / 1000;
        requestPresenceRefresh();
    }

    private class DiscordDaemonThread extends Thread {
        @Override
        public void run() {
            setName("Discord-RPC");
            try {
                while (running) {
                    synchronized (refreshLock) { refreshRequested = false; }
                    try {
                        if (ipc.isConnected() || ipc.connect()) {
                            MinecraftClient client = MinecraftClient.getInstance();
                            if (client != null && running) {
                                Future<DiscordRichPresence> snapshot = client.submit(DiscordManager.this::createPresence);
                                try {
                                    DiscordRichPresence presence = snapshot.get(5, TimeUnit.SECONDS);
                                    if (running) ipc.setActivity(presence);
                                } finally {
                                    if (!snapshot.isDone()) snapshot.cancel(false);
                                }
                            }
                        }
                    } catch (InterruptedException interrupted) {
                        throw interrupted;
                    } catch (Exception exception) {
                        ipc.disconnect();
                        System.err.println("[Phaze] Discord IPC update failed: " + exception);
                    }
                    synchronized (refreshLock) {
                        if (running && !refreshRequested) refreshLock.wait(15_000L);
                    }
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                running = false;
                ipc.close();
            }
        }
    }

    public boolean isRunning() { return running; }
    public DiscordInfo getInfo() { return info; }
    public void setInfo(DiscordInfo info) { this.info = info; }
    public record DiscordInfo(String userName, String avatarUrl, String userId) { }
}
