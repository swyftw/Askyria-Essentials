package com.askyria.essentials;

import io.papermc.paper.event.player.AsyncChatEvent;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.status.server.WrapperStatusServerResponse;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Color;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Statistic;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scoreboard.Objective;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import org.bukkit.scoreboard.DisplaySlot;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AskyriaEssentials extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private final Map<UUID, Long> protectedUntil = new HashMap<>();
    private final Map<UUID, Long> craftCooldowns = new HashMap<>();
    // CORE ROLL is manually started by staff; entries and claims are handled from chat.
    private volatile long coreRollEntryUntil = 0L;
    private final Set<UUID> coreRollEntered = ConcurrentHashMap.newKeySet();
    private final Set<UUID> coreRollAnimating = ConcurrentHashMap.newKeySet();
    private final Map<UUID, List<ItemStack>> coreRollPending = new ConcurrentHashMap<>();
    private final Map<UUID, Long> coreRollClaimUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> ownedRanks = new HashMap<>();
    private final Map<UUID, String> selectedRanks = new HashMap<>();
    private static final List<String> PLAYER_RANKS = List.of("VIP", "VIP+", "MVP", "BOOSTER", "BOOSTER+", "CORE", "MEDIA", "MEDIA+", "CREATOR");
    private static final List<String> STAFF_RANKS = List.of("OWNER", "CO OWNER", "HEAD MANAGEMENT", "MANAGEMENT", "HEAD ADMIN", "TRIAL ADMIN", "SR ADMIN", "ADMIN", "HEAD MOD", "SR MOD", "MODERATOR", "TRIAL MOD", "JR MOD", "JR DEVELOPER", "DEVELOPER");
    private static final List<String> KIT_ORDER = List.of("VIP", "VIP+", "BOOSTER", "CORE");
    private final Map<UUID, Component> tags = new HashMap<>();
    private final Map<UUID, String> rawTags = new HashMap<>();
    private final Map<UUID, String> rawIgnColors = new HashMap<>(); // username colour: TAB + overhead (solid overhead; gradients in TAB)
    private final Map<UUID, String> rawChatColors = new HashMap<>();
    private final Map<UUID, Long> combatUntil = new HashMap<>();
    private final Map<UUID, Long> timedOutUntil = new ConcurrentHashMap<>();
    private final Map<UUID, String> timeoutReasons = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> combatFriends = new HashMap<>();
    private final Map<UUID, Set<UUID>> pendingCombatFriendRequests = new HashMap<>();
    private final Map<UUID, BukkitTask> spawnTeleportTasks = new HashMap<>();
    private final Map<UUID, Long> spawnCooldowns = new HashMap<>();
    private final Map<UUID, Scoreboard> cooldownOriginalBoards = new HashMap<>();
    private final Map<UUID, Scoreboard> cooldownBoards = new HashMap<>();
    private final Map<UUID, Set<String>> cooldownSidebarEntries = new HashMap<>();
    private final Map<UUID, Scoreboard> sidebarBoards = new HashMap<>();
    private final Map<UUID, Scoreboard> previousScoreboards = new HashMap<>();
    private BukkitTask sidebarTicker;
    private BukkitTask combatTicker;
    private BukkitTask zonesTicker;
    private BukkitTask tabTicker;
    private BukkitTask simulatedPlayersTicker;
    private boolean simulatedPlayersEnabled = false;
    private final List<String> simulatedPlayerNames = new ArrayList<>();
    private final Map<UUID, Set<UUID>> sentFakeEntries = new HashMap<>();
    private final Map<String, List<TextureProperty>> simulatedPlayerSkins = new HashMap<>();
    private volatile List<List<TextureProperty>> randomSkinPool = List.of();
    private PacketListenerAbstract fakePlayerPacketListener;
    private boolean packetEventsReady = false;
    private volatile List<String> statusPlayerNames = List.of();
    private volatile int statusOnlineCount = 0;
    // Skins used by simulated TAB player entries.
    private static final List<String> SKIN_SOURCE_ACCOUNTS = List.of(
        "Dream", "Technoblade", "Grian", "MumboJumbo", "GoodTimesWithScar",
        "CaptainSparklez", "DanTDM", "Stampy", "Aphmau", "LDShadowLady",
        "PrestonPlayz", "jeb_", "Notch", "Dinnerbone", "Grumm"
    );
    private static final List<String> SIMULATED_NAME_POOL = List.of(
        "lucass67", "DragonMoewww", "xXShadow418", "ItsNour23",
        "VoidCrafter", "M7mdPlays", "EnderWolf92", "CreeperToast",
        "LunarKite", "PixelNomad", "RavenBuilds", "ZaidCraft",
        "QuartzFox", "BlazeOrbit", "NoraPlaysMC", "CraftedByJay",
        "FrostByte77", "MangoMiner", "SilentBirch", "KokoBlocks"
    );
    private final MiniMessage mini = MiniMessage.miniMessage();
    @Override
    public void onEnable() {
        // Remove retired Askyria custom weapon recipes from the server recipe registry.
        Bukkit.removeRecipe(new org.bukkit.NamespacedKey(this, "god_mace"));
        Bukkit.removeRecipe(new org.bukkit.NamespacedKey(this, "god_spear_recipe"));
        registerEnderEyeRecipe();
        saveDefaultConfig();
        // Migrate the previous default red-zone sizes to the newly requested 75 x 75 area.
        int configuredRedWidth = getConfig().getInt("spawn-red-zone-width", 50);
        if (configuredRedWidth == 20 || configuredRedWidth == 50) {
            getConfig().set("spawn-red-zone-width", 75);
        }
        // Set the GREEN PvP ring to a slightly smaller 75-block buffer beyond RED.
        int configuredGreenBuffer = getConfig().getInt("spawn-green-zone-buffer", 50);
        if (configuredGreenBuffer == 50 || configuredGreenBuffer == 100) {
            getConfig().set("spawn-green-zone-buffer", 75);
        }
        saveConfig();
        long now = System.currentTimeMillis();
        if (getConfig().isConfigurationSection("protected-players")) {
            for (String key : getConfig().getConfigurationSection("protected-players").getKeys(false)) {
                try {
                    long expiry = getConfig().getLong("protected-players." + key);
                    if (expiry > now) protectedUntil.put(UUID.fromString(key), expiry);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        if (getConfig().isConfigurationSection("player-tags")) {
            for (String key : getConfig().getConfigurationSection("player-tags").getKeys(false)) {
                String raw = getConfig().getString("player-tags." + key);
                if (raw != null) {
                    try {
                        UUID id = UUID.fromString(key);
                        rawTags.put(id, raw);
                        applyTagToOnlinePlayer(id, raw);
                    } catch (IllegalArgumentException ignored) { }
                }
            }
        }
        if (getConfig().isConfigurationSection("ign-colors")) {
            for (String key : getConfig().getConfigurationSection("ign-colors").getKeys(false)) {
                String raw = getConfig().getString("ign-colors." + key);
                if (raw != null) { try { rawIgnColors.put(UUID.fromString(key), raw); } catch (IllegalArgumentException ignored) { } }
            }
        }
        if (getConfig().isConfigurationSection("chat-colors")) {
            for (String key : getConfig().getConfigurationSection("chat-colors").getKeys(false)) {
                String raw = getConfig().getString("chat-colors." + key);
                if (raw != null) { try { rawChatColors.put(UUID.fromString(key), raw); } catch (IllegalArgumentException ignored) { } }
            }
        }
        if (getConfig().isConfigurationSection("timeouts")) {
            for (String key : getConfig().getConfigurationSection("timeouts").getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    long expiry = getConfig().getLong("timeouts." + key + ".until");
                    if (expiry > now) {
                        timedOutUntil.put(id, expiry);
                        timeoutReasons.put(id, getConfig().getString("timeouts." + key + ".reason", "No reason provided"));
                    }
                } catch (IllegalArgumentException ignored) { }
            }
        }
        if (getConfig().isConfigurationSection("player-ranks")) {
            for (String key : getConfig().getConfigurationSection("player-ranks").getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    ownedRanks.put(id, new HashSet<>(getConfig().getStringList("player-ranks." + key)));
                    String selected = getConfig().getString("selected-ranks." + key);
                    if (selected != null && ownedRanks.get(id).contains(selected)) selectedRanks.put(id, selected);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        if (getConfig().isConfigurationSection("craft-cooldowns")) {
            for (String key : getConfig().getConfigurationSection("craft-cooldowns").getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    long expiry = getConfig().getLong("craft-cooldowns." + key);
                    if (expiry > now) craftCooldowns.put(id, expiry);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        loadCombatFriendData();
        Bukkit.getPluginManager().registerEvents(this, this);
        // JavaPlugin does not automatically route declared commands to onCommand
        // unless this class implements CommandExecutor. Register every declared
        // command explicitly so all CORE commands are executable and tab-completable.
        for (String commandName : getDescription().getCommands().keySet()) {
            org.bukkit.command.PluginCommand registeredCommand = getCommand(commandName);
            if (registeredCommand != null) {
                registeredCommand.setExecutor(this);
                registeredCommand.setTabCompleter(this);
            }
        }
        Bukkit.getScheduler().runTask(this, this::cleanupRetiredFeatureData);
        // PacketEvents is used only for simulated player entries and the server-list sample.
        // Never let an optional packet integration failure prevent the entire essentials
        // plugin (including the real TAB list, ranks, zones and commands) from enabling.
        try {
            fakePlayerPacketListener = new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
                @Override
                public void onPacketSend(com.github.retrooper.packetevents.event.PacketSendEvent event) {
                    if (event.getPacketType() != PacketType.Status.Server.RESPONSE) return;
                    WrapperStatusServerResponse wrapper = new WrapperStatusServerResponse(event);
                    JsonObject response = wrapper.getComponent();
                    JsonObject players = response.has("players") && response.get("players").isJsonObject()
                        ? response.getAsJsonObject("players") : new JsonObject();
                    players.addProperty("max", Bukkit.getMaxPlayers());
                    players.addProperty("online", statusOnlineCount);
                    JsonArray sample = new JsonArray();
                    int added = 0;
                    for (String name : statusPlayerNames) {
                        if (added >= 12) break;
                        JsonObject profile = new JsonObject();
                        profile.addProperty("name", name);
                        profile.addProperty("id", fakeProfileId(name).toString());
                        sample.add(profile);
                        added++;
                    }
                    players.add("sample", sample);
                    response.add("players", players);
                    wrapper.setComponent(response);
                    event.setLastUsedWrapper(wrapper);
                }
            };
            PacketEvents.getAPI().getEventManager().registerListener(fakePlayerPacketListener);
            packetEventsReady = true;
        } catch (Throwable error) {
            fakePlayerPacketListener = null;
            packetEventsReady = false;
            getLogger().severe("PacketEvents integration unavailable; continuing with real player TAB entries only: " + error.getMessage());
        }
        loadRandomSkinPool();
        OrbitalManager orbitalManager = new OrbitalManager(this);
        Bukkit.getPluginManager().registerEvents(orbitalManager, this);
        getCommand("orbital").setExecutor(orbitalManager);
        combatTicker = Bukkit.getScheduler().runTaskTimer(this, () -> {
            long nowTick = System.currentTimeMillis();
            for (Player player : Bukkit.getOnlinePlayers()) {
                Component combatStatus = null;
                Long until = combatUntil.get(player.getUniqueId());
                if (until != null) {
                    long combatSeconds = Math.max(0L, (until - nowTick + 999L) / 1000L);
                    if (combatSeconds <= 0) {
                        combatUntil.remove(player.getUniqueId());
                        player.showTitle(net.kyori.adventure.title.Title.title(
                            Component.empty(),
                            mini.deserialize("<gradient:#14532D:#4ADE80><bold>NOT IN COMBAT</bold></gradient>"),
                            net.kyori.adventure.title.Title.Times.times(
                                java.time.Duration.ofMillis(150),
                                java.time.Duration.ofMillis(1200),
                                java.time.Duration.ofMillis(250)
                            )
                        ));
                    } else {
                        combatStatus = mini.deserialize(
                            "<gradient:#7F0000:#FF3333>IN COMBAT</gradient> <dark_gray>•</dark_gray> <red>" + combatSeconds + "s</red>"
                        ).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD);
                    }
                }

                List<Component> actionParts = new ArrayList<>();
                if (isProtected(player)) {
                    Long protectionExpiry = protectedUntil.get(player.getUniqueId());
                    long protectionSeconds = protectionExpiry == null ? 0L
                        : Math.max(0L, (protectionExpiry - nowTick + 999L) / 1000L);
                    actionParts.add(mini.deserialize("<green><bold>🛡 PROTECTED</bold></green> <white>"
                        + (protectionSeconds / 60L) + "m " + (protectionSeconds % 60L) + "s</white>"));
                }

                // One compact, persistent zone indicator; never send separate competing action bars.
                if (player.getWorld().getEnvironment() == World.Environment.NORMAL) {
                    if (isInSpawnProtection(player.getLocation())) {
                        actionParts.add(mini.deserialize("<red><bold>🔴 SAFE ZONE</bold></red> <dark_gray>•</dark_gray> <gray>PVP OFF</gray>"));
                    } else if (isInGreenZone(player.getLocation())) {
                        actionParts.add(mini.deserialize("<green><bold>🟢 PVP ZONE</bold></green> <dark_gray>•</dark_gray> <gray>BUILD OFF</gray>"));
                    }
                }

                if (combatStatus != null) actionParts.add(combatStatus);
                if (!actionParts.isEmpty()) {
                    Component actionBar = Component.empty();
                    for (int i = 0; i < actionParts.size(); i++) {
                        if (i > 0) actionBar = actionBar.append(Component.text("  |  ",
                            net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY));
                        actionBar = actionBar.append(actionParts.get(i));
                    }
                    player.sendActionBar(actionBar);
                }
            }
        }, 0L, 5L);
        // Continuous, low-overhead build guide: refresh twice per second.
        // Generate the permanent concrete borders once after worlds finish loading.
        zonesTicker = Bukkit.getScheduler().runTaskLater(this, this::drawZoneOutlines, 40L);
        tabTicker = Bukkit.getScheduler().runTaskTimer(this, this::updateTabLists, 20L, 100L);
        sidebarTicker = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player online : Bukkit.getOnlinePlayers()) updateSidebar(online);
        }, 20L, 20L);
        getLogger().info("Askyria Essentials enabled.");
    }

    @Override
    public void onDisable() {
        if (combatTicker != null) combatTicker.cancel();
        if (zonesTicker != null) zonesTicker.cancel();
        for (BukkitTask task : spawnTeleportTasks.values()) task.cancel();
        spawnTeleportTasks.clear();
        if (tabTicker != null) tabTicker.cancel();
        if (sidebarTicker != null) sidebarTicker.cancel();
        for (Player online : Bukkit.getOnlinePlayers()) {
            Scoreboard previous = previousScoreboards.get(online.getUniqueId());
            if (previous != null) online.setScoreboard(previous);
        }
        sidebarBoards.clear();
        previousScoreboards.clear();
        if (simulatedPlayersTicker != null) simulatedPlayersTicker.cancel();
        if (fakePlayerPacketListener != null && packetEventsReady) {
            try {
                PacketEvents.getAPI().getEventManager().unregisterListener(fakePlayerPacketListener);
            } catch (Throwable error) {
                getLogger().warning("Could not unregister PacketEvents listener cleanly: " + error.getMessage());
            }
        }
        saveProtectionData();
        saveCombatFriendData();
        saveTimeoutData();
    }

    private void saveTimeoutData() {
        getConfig().set("timeouts", null);
        for (Map.Entry<UUID, Long> entry : timedOutUntil.entrySet()) {
            String base = "timeouts." + entry.getKey();
            getConfig().set(base + ".until", entry.getValue());
            getConfig().set(base + ".reason", timeoutReasons.getOrDefault(entry.getKey(), "No reason provided"));
        }
        saveConfig();
    }

    private int staffLevel(UUID id) {
        Set<String> ranks = ownedRanks.getOrDefault(id, Set.of());
        for (int i = 0; i < STAFF_RANKS.size(); i++) if (ranks.contains(STAFF_RANKS.get(i))) return i;
        return -1;
    }

    private boolean hasStaffRank(Player player) {
        if (player.isOp() || player.hasPermission("askyria.timeout")) return true;
        Set<String> ranks = ownedRanks.getOrDefault(player.getUniqueId(), Set.of());
        return STAFF_RANKS.stream().anyMatch(ranks::contains);
    }

    private boolean hasStaffRank(UUID id) {
        return ownedRanks.getOrDefault(id, Set.of()).stream().anyMatch(STAFF_RANKS::contains);
    }

    private boolean hasStaffLevel(Player player, String minimumRank) {
        if (player.isOp()) return true;
        int level = staffLevel(player.getUniqueId());
        int minimum = STAFF_RANKS.indexOf(minimumRank);
        return level >= 0 && minimum >= 0 && level <= minimum;
    }

    private boolean canTempBan(Player player) {
        return hasStaffLevel(player, "SR MOD");
    }

    private boolean canKick(Player player) {
        return hasStaffLevel(player, "MODERATOR");
    }

    private boolean canMute(Player player) {
        return hasStaffLevel(player, "JR MOD");
    }

    @EventHandler
    public void onTimedOutChat(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Long expiry = timedOutUntil.get(id);
        if (expiry == null) return;
        if (expiry <= System.currentTimeMillis()) {
            timedOutUntil.remove(id);
            timeoutReasons.remove(id);
            Bukkit.getScheduler().runTask(this, this::saveTimeoutData);
            return;
        }
        event.setCancelled(true);
        long seconds = Math.max(1L, (expiry - System.currentTimeMillis() + 999L) / 1000L);
        Bukkit.getScheduler().runTask(this, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) player.sendMessage(Component.text(
                "You are timed out for " + seconds + "s. Reason: " +
                timeoutReasons.getOrDefault(id, "No reason provided"),
                net.kyori.adventure.text.format.NamedTextColor.RED));
        });
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCoreRollChat(AsyncChatEvent event) {
        String message = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(event.message()).trim();
        UUID id = event.getPlayer().getUniqueId();
        long now = System.currentTimeMillis();
        boolean enteringMessage = message.equalsIgnoreCase("W");
        boolean claimingMessage = message.equalsIgnoreCase("CORE");
        boolean entering = enteringMessage && now < coreRollEntryUntil && !coreRollEntered.contains(id);
        boolean claiming = claimingMessage && coreRollPending.containsKey(id) && coreRollClaimUntil.getOrDefault(id, 0L) >= now;
        if (!entering && !claiming) return;
        event.setCancelled(true);
        Bukkit.getScheduler().runTask(this, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) return;
            if (now < coreRollEntryUntil && coreRollEntered.add(id)) {
                player.sendMessage(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>CORE ROLL</bold></gradient> <gray>Entry confirmed! Your roll is coming...</gray>"));
                return;
            }
            List<ItemStack> reward = coreRollPending.remove(id);
            Long expiry = coreRollClaimUntil.remove(id);
            if (reward == null || expiry == null || expiry < System.currentTimeMillis()) {
                player.sendMessage(mini.deserialize("<red>Your CORE ROLL claim expired.</red>"));
                return;
            }
            for (ItemStack item : reward) {
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
                overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            }
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
            player.sendMessage(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>CORE ROLL</bold></gradient> <green>Reward claimed!</green>"));
        });
    }

    private void beginCoreRollAnimation(Player player) {
        if (!player.isOnline() || !coreRollAnimating.add(player.getUniqueId())) return;
        List<ItemStack> reward = chooseCoreRollReward();
        String rarity = coreRollRarity(reward);
        final int[] ticks = {0};
        BukkitTask animation = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!player.isOnline()) return;
            ticks[0] += 2;
            String[] spin = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "EPIC", "RARE"};
            String shown = spin[(ticks[0] / 2) % spin.length];
            player.showTitle(net.kyori.adventure.title.Title.title(
                mini.deserialize("<gradient:#FACC15:#3B82F6><bold>CORE ROLL</bold></gradient>"),
                mini.deserialize("<gray>Rolling...</gray> <yellow><bold>" + shown + "</bold></yellow>"),
                net.kyori.adventure.title.Title.Times.times(java.time.Duration.ZERO,
                    java.time.Duration.ofMillis(250), java.time.Duration.ZERO)));
            player.playSound(player.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.35f, 0.8f + (ticks[0] * 0.025f));
            if (ticks[0] >= 60) {
                coreRollAnimating.remove(player.getUniqueId());
                coreRollPending.put(player.getUniqueId(), reward);
                long expires = System.currentTimeMillis() + 10_000L;
                coreRollClaimUntil.put(player.getUniqueId(), expires);
                player.showTitle(net.kyori.adventure.title.Title.title(
                    mini.deserialize("<gradient:#FACC15:#3B82F6><bold>" + rarity + "</bold></gradient>"),
                    mini.deserialize("<yellow><bold>TYPE CORE TO CLAIM!</bold></yellow>"),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(100),
                        java.time.Duration.ofSeconds(2), java.time.Duration.ofMillis(200))));
                player.sendMessage(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>CORE ROLL</bold></gradient> <white>You rolled <bold>" + rarity + "</bold>! Type <yellow>CORE</yellow> within 10 seconds to claim."));
                if (rarity.equals("LEGENDARY")) {
                    Bukkit.broadcast(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>✦ LEGENDARY CORE ROLL! ✦</bold></gradient> <yellow>" + player.getName() + "</yellow> <white>rolled the jackpot!</white>"));
                }
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    if (coreRollPending.remove(player.getUniqueId()) != null) {
                        coreRollClaimUntil.remove(player.getUniqueId());
                        if (player.isOnline()) player.sendMessage(mini.deserialize("<red>CORE ROLL expired. You didn't claim in time.</red>"));
                    }
                }, 200L);
            }
        }, 0L, 2L);
        Bukkit.getScheduler().runTaskLater(this, () -> { if (!animation.isCancelled()) animation.cancel(); }, 61L);
    }

    private List<ItemStack> chooseCoreRollReward() {
        int roll = java.util.concurrent.ThreadLocalRandom.current().nextInt(100);
        Material material;
        int amount = 1;
        if (roll < 55) {
            Material[] pool = {Material.GOLDEN_CARROT, Material.EXPERIENCE_BOTTLE, Material.GOLDEN_APPLE,
                Material.ARROW, Material.COOKED_BEEF, Material.COBWEB,
                Material.BLAZE_ROD, Material.COOKED_PORKCHOP};
            material = pool[java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.length)];
            amount = switch (material) {
                case GOLDEN_CARROT -> 16; case EXPERIENCE_BOTTLE, ARROW -> 12;
                case GOLDEN_APPLE -> 3; case COOKED_BEEF, COOKED_PORKCHOP -> 16;
                case COBWEB -> 4; default -> 4;
            };
        } else if (roll < 80) {
            Material[] pool = {Material.DIAMOND, Material.EXPERIENCE_BOTTLE,
                Material.GOLDEN_APPLE, Material.BREEZE_ROD, Material.GOLDEN_CARROT};
            material = pool[java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.length)];
            amount = switch (material) {
                case DIAMOND -> 8; case EXPERIENCE_BOTTLE -> 24;
                case GOLDEN_APPLE -> 5; case BREEZE_ROD -> 8; default -> 32;
            };
        } else if (roll < 93) {
            Material[] pool = {Material.DIAMOND, Material.NETHERITE_INGOT, Material.ENCHANTED_GOLDEN_APPLE,
                Material.TOTEM_OF_UNDYING, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_SWORD,
                Material.DIAMOND_PICKAXE, Material.GOLDEN_APPLE};
            material = pool[java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.length)];
            amount = material == Material.DIAMOND ? 12 : material == Material.GOLDEN_APPLE ? 12 : 1;
        } else if (roll < 99) {
            Material[] pool = {Material.NETHERITE_INGOT, Material.TOTEM_OF_UNDYING, Material.DIAMOND,
                Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Material.ENCHANTED_GOLDEN_APPLE,
                Material.DIAMOND_BLOCK};
            material = pool[java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.length)];
            amount = material == Material.NETHERITE_INGOT ? 2 : material == Material.DIAMOND ? 16
                : material == Material.DIAMOND_BLOCK ? 2 : material == Material.TOTEM_OF_UNDYING ? 2 : 1;
        } else {
            Material[] pool = {Material.NETHERITE_INGOT, Material.TOTEM_OF_UNDYING, Material.DIAMOND,
                Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Material.ENCHANTED_GOLDEN_APPLE};
            material = pool[java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.length)];
            amount = material == Material.NETHERITE_INGOT ? 4 : material == Material.TOTEM_OF_UNDYING ? 3
                : material == Material.DIAMOND ? 32 : material == Material.ENCHANTED_GOLDEN_APPLE ? 8 : 1;
        }
        return List.of(new ItemStack(material, amount));
    }

    private String coreRollRarity(List<ItemStack> reward) {
        // The chosen reward's rarity is derived from the same weighted tier roll encoded in its reward table.
        Material type = reward.get(0).getType();
        if (type == Material.NETHERITE_INGOT && reward.get(0).getAmount() >= 4
                || type == Material.TOTEM_OF_UNDYING && reward.get(0).getAmount() >= 3
                || type == Material.DIAMOND && reward.get(0).getAmount() >= 32) return "LEGENDARY";
        if (type == Material.NETHERITE_INGOT && reward.get(0).getAmount() == 2
                || type == Material.DIAMOND_BLOCK
                || type == Material.TOTEM_OF_UNDYING && reward.get(0).getAmount() == 2
                || type == Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE && reward.get(0).getAmount() == 1) return "EPIC";
        if (type == Material.ENCHANTED_GOLDEN_APPLE || type == Material.DIAMOND_CHESTPLATE
                || type == Material.DIAMOND_SWORD || type == Material.DIAMOND_PICKAXE
                || type == Material.TOTEM_OF_UNDYING || type == Material.NETHERITE_INGOT
                || type == Material.DIAMOND && reward.get(0).getAmount() == 12
                || type == Material.GOLDEN_APPLE && reward.get(0).getAmount() == 12) return "RARE";
        if (type == Material.DIAMOND || type == Material.EXPERIENCE_BOTTLE) return "UNCOMMON";
        return "COMMON";
    }

    private void loadCombatFriendData() {
        loadUuidRelations("combat-friends", combatFriends);
        loadUuidRelations("combat-friend-requests", pendingCombatFriendRequests);
    }

    private void loadUuidRelations(String path, Map<UUID, Set<UUID>> destination) {
        var section = getConfig().getConfigurationSection(path);
        if (section == null) return;
        for (String ownerKey : section.getKeys(false)) {
            try {
                UUID owner = UUID.fromString(ownerKey);
                Set<UUID> related = new HashSet<>();
                for (String relatedKey : getConfig().getStringList(path + "." + ownerKey)) {
                    try { related.add(UUID.fromString(relatedKey)); }
                    catch (IllegalArgumentException ignored) { }
                }
                if (!related.isEmpty()) destination.put(owner, related);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void saveCombatFriendData() {
        getConfig().set("combat-friends", null);
        for (Map.Entry<UUID, Set<UUID>> entry : combatFriends.entrySet()) {
            List<String> ids = entry.getValue().stream().map(UUID::toString).toList();
            getConfig().set("combat-friends." + entry.getKey(), ids);
        }
        getConfig().set("combat-friend-requests", null);
        for (Map.Entry<UUID, Set<UUID>> entry : pendingCombatFriendRequests.entrySet()) {
            List<String> ids = entry.getValue().stream().map(UUID::toString).toList();
            getConfig().set("combat-friend-requests." + entry.getKey(), ids);
        }
        saveConfig();
    }

    private boolean areCombatFriends(Player first, Player second) {
        UUID a = first.getUniqueId();
        UUID b = second.getUniqueId();
        return combatFriends.getOrDefault(a, Set.of()).contains(b)
            && combatFriends.getOrDefault(b, Set.of()).contains(a);
    }

    private void cleanupRetiredFeatureData() {
        // Remove persisted data belonging only to the retired features.
        getConfig().set("chat-filter", null);
        getConfig().set("death-restores", null);
        getConfig().set("shop-layout", null);
        getConfig().set("shop-npcs", null);
        saveConfig();

        // Clean already-loaded worlds now. The chunk-load listener below catches
        // retired shop entities in chunks that are loaded later.
        for (World world : Bukkit.getWorlds()) {
            removeRetiredShopEntities(world.getEntities());
        }
    }

    private void removeRetiredShopEntities(Iterable<Entity> entities) {
        org.bukkit.NamespacedKey shopVillagerKey =
            new org.bukkit.NamespacedKey(this, "core_shop_villager");
        org.bukkit.NamespacedKey shopNpcHologramKey =
            new org.bukkit.NamespacedKey(this, "core_shop_npc_hologram");
        for (Entity entity : entities) {
            var data = entity.getPersistentDataContainer();
            if (data.has(shopVillagerKey, PersistentDataType.BYTE)
                    || data.has(shopNpcHologramKey, PersistentDataType.BYTE)) {
                entity.remove();
            }
        }
    }

    @EventHandler
    public void onChunkLoadCleanupRetiredShopEntities(ChunkLoadEvent event) {
        removeRetiredShopEntities(java.util.Arrays.asList(event.getChunk().getEntities()));
    }

    private static final String CRAFT_MENU_TITLE = "CORE SMP • CRAFT";

    private int craftTier(UUID id) {
        Set<String> ranks = ownedRanks.getOrDefault(id, Set.of());
        int tier = 0;
        if (ranks.contains("VIP") || ranks.contains("BOOSTER")) tier = Math.max(tier, 1);
        if (ranks.contains("VIP+") || ranks.contains("BOOSTER+")) tier = Math.max(tier, 2);
        if (ranks.contains("MVP") || ranks.contains("CORE")) tier = Math.max(tier, 3);
        return tier;
    }

    private long craftCooldownFor(UUID id) {
        return switch (craftTier(id)) {
            case 1 -> java.time.Duration.ofMinutes(30).toMillis();
            case 2 -> java.time.Duration.ofMinutes(25).toMillis();
            case 3 -> java.time.Duration.ofMinutes(15).toMillis();
            default -> -1L;
        };
    }

    private void openCraftMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, CRAFT_MENU_TITLE);
        addCraftStation(menu, 10, Material.ENCHANTING_TABLE, "Enchanting Table", 1, player);
        addCraftStation(menu, 11, Material.GRINDSTONE, "Grindstone", 2, player);
        addCraftStation(menu, 12, Material.ANVIL, "Anvil", 3, player);
        addCraftStation(menu, 13, Material.SMITHING_TABLE, "Smithing Table", 3, player);
        addCraftStation(menu, 14, Material.STONECUTTER, "Stonecutter", 1, player);
        addCraftStation(menu, 15, Material.LOOM, "Loom", 1, player);
        player.openInventory(menu);
    }

    private void addCraftStation(Inventory menu, int slot, Material material, String name, int requiredTier, Player player) {
        ItemStack item = new ItemStack(material);
        var meta = item.getItemMeta();
        meta.displayName(Component.text(name, net.kyori.adventure.text.format.NamedTextColor.YELLOW));
        boolean unlocked = craftTier(player.getUniqueId()) >= requiredTier;
        meta.lore(List.of(Component.text(unlocked ? "ACCESS GRANTED" : "LOCKED • Requires " +
            (requiredTier == 2 ? "VIP+ / BOOSTER+" : requiredTier == 3 ? "MVP / CORE" : "VIP / BOOSTER"),
            unlocked ? net.kyori.adventure.text.format.NamedTextColor.GREEN : net.kyori.adventure.text.format.NamedTextColor.RED),
            Component.text("Click to receive this item", net.kyori.adventure.text.format.NamedTextColor.GRAY)));
        item.setItemMeta(meta);
        menu.setItem(slot, item);
    }

    @EventHandler
    public void onCraftMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !event.getView().getTitle().equals(CRAFT_MENU_TITLE)) return;
        event.setCancelled(true);
        if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        int slot = event.getRawSlot();
        int requiredTier;
        Material stationItem;
        String stationName;
        switch (slot) {
            case 10 -> { requiredTier = 1; stationItem = Material.ENCHANTING_TABLE; stationName = "Enchanting Table"; }
            case 11 -> { requiredTier = 2; stationItem = Material.GRINDSTONE; stationName = "Grindstone"; }
            case 12 -> { requiredTier = 3; stationItem = Material.ANVIL; stationName = "Anvil"; }
            case 13 -> { requiredTier = 3; stationItem = Material.SMITHING_TABLE; stationName = "Smithing Table"; }
            case 14 -> { requiredTier = 1; stationItem = Material.STONECUTTER; stationName = "Stonecutter"; }
            case 15 -> { requiredTier = 1; stationItem = Material.LOOM; stationName = "Loom"; }
            default -> { return; }
        }
        if (craftTier(player.getUniqueId()) < requiredTier) {
            player.sendMessage(Component.text("That station is locked for your rank.", net.kyori.adventure.text.format.NamedTextColor.RED));
            return;
        }
        long now = System.currentTimeMillis();
        long expiry = craftCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (expiry > now) {
            long seconds = (expiry - now + 999L) / 1000L;
            player.sendMessage(Component.text("/craft cooldown: " + (seconds / 60L) + "m " + (seconds % 60L) + "s",
                net.kyori.adventure.text.format.NamedTextColor.YELLOW));
            return;
        }
        ItemStack reward = new ItemStack(stationItem);
        Map<Integer, ItemStack> leftovers;
        if (player.getInventory().getItemInMainHand().getType().isAir()) {
            player.getInventory().setItemInMainHand(reward);
            leftovers = Map.of();
        } else {
            leftovers = player.getInventory().addItem(reward);
        }
        leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        long cooldown = craftCooldownFor(player.getUniqueId());
        craftCooldowns.put(player.getUniqueId(), now + cooldown);
        saveCraftCooldowns();
        player.closeInventory();
        player.sendMessage(Component.text("You received a " + stationName + ". Your rank cooldown has started.",
            net.kyori.adventure.text.format.NamedTextColor.GREEN));
    }

    @EventHandler
    public void onCraftMenuDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        if (event.getView().getTitle().equals(CRAFT_MENU_TITLE)) event.setCancelled(true);
    }

    private void saveCraftCooldowns() {
        getConfig().set("craft-cooldowns", null);
        for (Map.Entry<UUID, Long> entry : craftCooldowns.entrySet()) {
            if (entry.getValue() > System.currentTimeMillis())
                getConfig().set("craft-cooldowns." + entry.getKey(), entry.getValue());
        }
        saveConfig();
    }

    private void saveProtectionData() {
        getConfig().set("protected-players", null);
        for (Map.Entry<UUID, Long> entry : protectedUntil.entrySet()) {
            getConfig().set("protected-players." + entry.getKey(), entry.getValue());
        }
        saveConfig();
    }

    private boolean isProtected(Player player) {
        Long expiry = protectedUntil.get(player.getUniqueId());
        if (expiry == null) return false;
        if (expiry <= System.currentTimeMillis()) {
            protectedUntil.remove(player.getUniqueId());
            saveProtectionData();
            return false;
        }
        return true;
    }

    private void saveRanks(UUID id) {
        getConfig().set("player-ranks." + id, new ArrayList<>(ownedRanks.getOrDefault(id, Set.of())));
        String selected = selectedRanks.get(id);
        getConfig().set("selected-ranks." + id, selected);
        saveConfig();
    }

    private String normalizeRank(String value) {
        String rank = value.toUpperCase(java.util.Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
        return switch (rank) {
            case "BOOSTER", "VIP", "BOOSTER+", "VIP+", "MVP", "CORE", "MEDIA", "MEDIA+", "CREATOR" -> rank;
            case "OWNER" -> "OWNER";
            case "COOWNER" -> "CO OWNER";
            case "HEADMANAGEMENT" -> "HEAD MANAGEMENT";
            case "MANAGEMENT" -> "MANAGEMENT";
            case "HEADADMIN" -> "HEAD ADMIN";
            case "TRIALADMIN" -> "TRIAL ADMIN";
            case "SRADMIN" -> "SR ADMIN";
            case "ADMIN" -> "ADMIN";
            case "HEADMOD" -> "HEAD MOD";
            case "SRMOD" -> "SR MOD";
            case "MODERATOR" -> "MODERATOR";
            case "TRIALMOD" -> "TRIAL MOD";
            case "JRMOD" -> "JR MOD";
            case "DEVELOPER" -> "DEVELOPER";
            case "JRDEVELOPER" -> "JR DEVELOPER";
            default -> null;
        };
    }

    private String rankTag(String rank) {
        return switch (rank) {
            case "OWNER" -> "<bold><gradient:#FFD700:#FFF176>OWNER</gradient></bold>";
            case "CO OWNER" -> "<bold><gradient:#7B1FA2:#E1BEE7>CO OWNER</gradient></bold>";
            case "HEAD MANAGEMENT" -> "<bold><gradient:#4A0000:#9B1C31>HEAD MANAGEMENT</gradient></bold>";
            case "MANAGEMENT" -> "<bold><gradient:#8E0000:#E53935>MANAGEMENT</gradient></bold>";
            case "DEVELOPER" -> "<bold><gradient:#311B92:#7E57C2>DEVELOPER</gradient></bold>";
            case "HEAD ADMIN" -> "<bold><gradient:#0D47A1:#42A5F5>HEAD ADMIN</gradient></bold>";
            case "SR ADMIN" -> "<bold><gradient:#1B5E20:#66BB6A>SR ADMIN</gradient></bold>";
            case "ADMIN" -> "<bold><gradient:#616161:#BDBDBD>ADMIN</gradient></bold>";
            case "TRIAL ADMIN" -> "<bold><gradient:#E65100:#FFB74D>TRIAL ADMIN</gradient></bold>";
            case "JR DEVELOPER" -> "<bold><gradient:#C2185B:#F48FB1>JR DEVELOPER</gradient></bold>";
            case "HEAD MOD" -> "<bold><gradient:#AD1457:#F06292>HEAD MOD</gradient></bold>";
            case "SR MOD" -> "<bold><gradient:#EF6C00:#FFB74D>SR MOD</gradient></bold>";
            case "MODERATOR" -> "<bold><gradient:#1565C0:#64B5F6>MODERATOR</gradient></bold>";
            case "JR MOD" -> "<bold><gradient:#5D4037:#A1887F>JR MOD</gradient></bold>";
            case "TRIAL MOD" -> "<bold><gradient:#0288D1:#81D4FA>TRIAL MOD</gradient></bold>";
            case "CREATOR" -> "<bold><gradient:#C62828:#FF8A80>CREATOR</gradient></bold>";
            case "MEDIA" -> "<bold><gradient:#0D47A1:#64B5F6>MEDIA</gradient></bold>";
            case "MEDIA+" -> "<bold><gradient:#006064:#4DD0E1>MEDIA+</gradient></bold>";
            case "CORE" -> "<bold><gradient:#FFD21F:#258BFF>CORE</gradient></bold>";
            case "VIP" -> "<bold><gradient:#D4A017:#FFF176>VIP</gradient></bold>";
            case "VIP+" -> "<bold><gradient:#FFB300:#FFE082>VIP+</gradient></bold>";
            case "MVP" -> "<bold><gradient:#212121:#FFD700>MVP</gradient></bold>";
            case "BOOSTER" -> "<bold><gradient:#512DA8:#9575CD>BOOSTER</gradient></bold>";
            case "BOOSTER+" -> "<bold><gradient:#311B92:#AB47BC>BOOSTER+</gradient></bold>";
            default -> null;
        };
    }

    private void applySelectedRank(Player player) { updatePlayerTabName(player); }

    private String displayedRank(Player player) {
        UUID id = player.getUniqueId();
        String selected = selectedRanks.get(id);
        if (selected != null && ownedRanks.getOrDefault(id, Set.of()).contains(selected)) return selected;
        int staffIndex = staffLevel(id);
        return staffIndex >= 0 ? STAFF_RANKS.get(staffIndex) : null;
    }

    private void updatePlayerTabName(Player player) {
        String rank = displayedRank(player);
        String manualTag = rawTags.get(player.getUniqueId());
        String ignRaw = rawIgnColors.get(player.getUniqueId());
        Component name = ignRaw == null ? Component.text(player.getName()) : mini.deserialize(ignRaw);
        Component result = Component.empty();
        String markup = rank == null ? null : rankTag(rank);
        if (markup != null) result = result.append(mini.deserialize(markup)).append(Component.space());
        result = result.append(name);
        if (manualTag != null && !manualTag.isBlank()) result = result.append(Component.space()).append(mini.deserialize(manualTag));
        player.playerListName(result);
        player.displayName(name);
        for (Player viewer : Bukkit.getOnlinePlayers()) updateOverheadNametag(viewer, player);
    }

    private void updateOverheadNametag(Player viewer, Player target) {
        Scoreboard board = sidebarBoards.get(viewer.getUniqueId());
        if (board == null) return;
        String teamName = "c" + target.getUniqueId().toString().replace("-", "").substring(0, 15);
        Team team = board.getTeam(teamName);
        if (team == null) team = board.registerNewTeam(teamName);
        String rank = displayedRank(target);
        String manualTag = rawTags.get(target.getUniqueId());
        Component prefix = Component.empty();
        if (rank != null && rankTag(rank) != null) {
            prefix = prefix.append(mini.deserialize(rankTag(rank))).append(Component.space());
        }
        team.prefix(prefix);
        String nameRaw = rawIgnColors.get(target.getUniqueId());
        if (nameRaw != null) {
            // Scoreboard nametag entries support solid team colours; gradients remain in TAB.
            String firstHex = nameRaw.matches("(?is).*#[0-9a-f]{6}.*")
                ? nameRaw.replaceAll("(?is).*?(#[0-9a-fA-F]{6}).*", "$1") : "";
            if (!firstHex.isEmpty()) team.color(NamedTextColor.nearestTo(TextColor.fromHexString(firstHex)));
            else team.color(NamedTextColor.WHITE);
        } else {
            team.color(NamedTextColor.WHITE);
        }
        Component suffix = Component.empty();
        if (manualTag != null && !manualTag.isBlank()) {
            suffix = Component.space().append(mini.deserialize(manualTag));
        }
        team.suffix(suffix);
        team.addEntry(target.getName());
    }

    private void updateAllOverheadNametags(Player viewer) {
        for (Player target : Bukkit.getOnlinePlayers()) updateOverheadNametag(viewer, target);
    }

    private static final String RANK_MENU_TITLE = "CORE Rank Selection";

    private void openRankMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, Component.text(RANK_MENU_TITLE));
        UUID id = player.getUniqueId();
        Set<String> owned = ownedRanks.getOrDefault(id, Set.of());
        String selected = displayedRank(player);
        int slot = 0;
        List<String> allRanks = new ArrayList<>();
        allRanks.addAll(PLAYER_RANKS);
        allRanks.addAll(STAFF_RANKS);
        for (String rank : allRanks) {
            if (!owned.contains(rank) || slot >= menu.getSize()) continue;
            Material icon = STAFF_RANKS.contains(rank) ? Material.NETHER_STAR
                : rank.equals("CORE") ? Material.NETHERITE_INGOT : Material.DIAMOND;
            ItemStack item = new ItemStack(icon);
            org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
            meta.displayName(mini.deserialize(rankTag(rank)));
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(rank.equals(selected) ? "CURRENTLY DISPLAYED" : "Click to display this rank",
                rank.equals(selected) ? net.kyori.adventure.text.format.NamedTextColor.GREEN
                    : net.kyori.adventure.text.format.NamedTextColor.YELLOW));
            if (STAFF_RANKS.contains(rank)) {
                lore.add(Component.text("Staff permissions remain based on your highest staff rank.",
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
            menu.setItem(slot++, item);
        }
        if (slot == 0) player.sendMessage(Component.text("You do not own any ranks yet."));
        else player.openInventory(menu);
    }

    @EventHandler
    public void onRankMenuClick(InventoryClickEvent event) {
        if (!event.getView().title().equals(Component.text(RANK_MENU_TITLE))) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        ItemStack item = event.getCurrentItem();
        if (item == null || !item.hasItemMeta() || item.getItemMeta().displayName() == null) return;
        String chosen = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(item.getItemMeta().displayName()).replace("[", "").replace("]", "").trim().toUpperCase(java.util.Locale.ROOT);
        String rank = normalizeRank(chosen);
        if (rank == null || !(PLAYER_RANKS.contains(rank) || STAFF_RANKS.contains(rank))
                || !ownedRanks.getOrDefault(player.getUniqueId(), Set.of()).contains(rank)) return;
        selectedRanks.put(player.getUniqueId(), rank);
        applySelectedRank(player);
        saveRanks(player.getUniqueId());
        player.closeInventory();
        player.sendMessage(Component.text("Your active rank is now " + rank + "."));
    }

    private static final String KIT_EDITOR_SELECT_TITLE = "CORE KIT EDITOR: SELECT";
    private static final String KIT_EDITOR_PREFIX = "CORE KIT EDITOR: ";

    private void openKitEditorSelect(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, Component.text(KIT_EDITOR_SELECT_TITLE));
        Material[] icons = {Material.IRON_CHESTPLATE, Material.DIAMOND_CHESTPLATE,
            Material.DIAMOND_SWORD, Material.NETHER_STAR, Material.NETHERITE_INGOT};
        List<String> editable = List.of("STARTER", "BOOSTER", "VIP", "VIP+", "CORE");
        int[] slots = {10, 12, 13, 14, 16};
        for (int i = 0; i < editable.size(); i++) {
            String rank = editable.get(i);
            ItemStack item = new ItemStack(icons[i]);
            var meta = item.getItemMeta();
            meta.displayName(mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>" + rank + "</gradient> <aqua>KIT</aqua></bold>"));
            meta.lore(List.of(mini.deserialize("<gray>Click to edit this loadout.</gray>"),
                mini.deserialize("<yellow>Changes save permanently.</yellow>")));
            item.setItemMeta(meta);
            menu.setItem(slots[i], item);
        }
        player.openInventory(menu);
    }

    private void openKitEditor(Player player, String rank) {
        Inventory editor = Bukkit.createInventory(null, 54, Component.text(KIT_EDITOR_PREFIX + rank));
        List<ItemStack> contents = buildRankKit(rank);
        for (int i = 0; i < Math.min(36, contents.size()); i++) {
            editor.setItem(i, contents.get(i).clone());
        }
        ItemStack save = new ItemStack(Material.LIME_CONCRETE);
        var saveMeta = save.getItemMeta();
        saveMeta.displayName(mini.deserialize("<bold><green>SAVE KIT</green></bold>"));
        saveMeta.lore(List.of(mini.deserialize("<gray>Save all items in the top 36 slots.</gray>")));
        save.setItemMeta(saveMeta);
        editor.setItem(45, save);
        ItemStack clear = new ItemStack(Material.BARRIER);
        var clearMeta = clear.getItemMeta();
        clearMeta.displayName(mini.deserialize("<red>CLEAR KIT</red>"));
        clearMeta.lore(List.of(mini.deserialize("<gray>Remove every item from this kit.</gray>")));
        clear.setItemMeta(clearMeta);
        editor.setItem(49, clear);
        ItemStack cancel = new ItemStack(Material.RED_CONCRETE);
        var cancelMeta = cancel.getItemMeta();
        cancelMeta.displayName(mini.deserialize("<red>CANCEL</red>"));
        cancelMeta.lore(List.of(mini.deserialize("<gray>Close without saving.</gray>")));
        cancel.setItemMeta(cancelMeta);
        editor.setItem(53, cancel);
        player.openInventory(editor);
    }

    private boolean isKitEditorTitle(String title) {
        return title.startsWith(KIT_EDITOR_PREFIX);
    }

    @EventHandler
    public void onKitEditorClick(InventoryClickEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(event.getView().title());
        if (title.equals(KIT_EDITOR_SELECT_TITLE)) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player) || !player.isOp()) return;
            int slot = event.getRawSlot();
            String[] ranks = {"STARTER", "BOOSTER", "VIP", "VIP+", "CORE"};
            int[] slots = {10, 12, 13, 14, 16};
            for (int i = 0; i < slots.length; i++) {
                if (slot == slots[i]) {
                    openKitEditor(player, ranks[i]);
                    return;
                }
            }
            return;
        }
        if (!isKitEditorTitle(title)) return;
        if (!(event.getWhoClicked() instanceof Player player) || !player.isOp()) {
            event.setCancelled(true);
            return;
        }
        String rank = title.substring(KIT_EDITOR_PREFIX.length());
        int rawSlot = event.getRawSlot();
        if (rawSlot == 45) {
            event.setCancelled(true);
            List<ItemStack> saved = new ArrayList<>();
            for (int i = 0; i < 36; i++) {
                ItemStack item = event.getView().getTopInventory().getItem(i);
                saved.add(item == null || item.getType().isAir() ? null : item.clone());
            }
            getConfig().set("kit-loadouts." + rank, saved);
            saveConfig();
            player.closeInventory();
            player.sendMessage(Component.text(rank + " kit saved. Claims and previews now use your edited loadout."));
            return;
        }
        if (rawSlot == 49) {
            event.setCancelled(true);
            for (int i = 0; i < 36; i++) event.getView().getTopInventory().setItem(i, null);
            return;
        }
        if (rawSlot == 53 || (rawSlot >= 36 && rawSlot < 54)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onKitEditorDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(event.getView().title());
        if (!isKitEditorTitle(title)) return;
        if (!(event.getWhoClicked() instanceof Player player) || !player.isOp()) {
            event.setCancelled(true);
            return;
        }
        for (int slot : event.getRawSlots()) {
            if (slot >= 36 && slot < 54) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private static final String TUTORIAL_TITLE = "CORE GUIDE";

    private void tutorialItem(Inventory menu, int slot, Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        var meta = item.getItemMeta();
        meta.displayName(mini.deserialize(name));
        meta.lore(lore.stream().map(mini::deserialize).toList());
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        menu.setItem(slot, item);
    }

    private static final String GUIDE_TITLE_PREFIX = "CORE GUIDE • PAGE ";
    private void openTutorial(Player player) { openTutorial(player, 1); }

    private void openTutorial(Player player, int page) {
        int current = Math.max(1, Math.min(7, page));
        Inventory menu = Bukkit.createInventory(null, 54, Component.text(GUIDE_TITLE_PREFIX + current + "/7"));
        for (int slot = 0; slot < 9; slot++) {
            menu.setItem(slot, cosmeticPane(slot % 2 == 0 ? Material.YELLOW_STAINED_GLASS_PANE : Material.BLUE_STAINED_GLASS_PANE));
            menu.setItem(45 + slot, cosmeticPane(slot % 2 == 0 ? Material.BLUE_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE));
        }
        for (int row = 1; row < 5; row++) {
            menu.setItem(row * 9, cosmeticPane(Material.BLUE_STAINED_GLASS_PANE));
            menu.setItem(row * 9 + 8, cosmeticPane(Material.YELLOW_STAINED_GLASS_PANE));
        }
        String[] tabs = {"START", "SURVIVAL", "KITS", "SETTINGS", "STRENGTH", "RECIPES", "COMMANDS"};
        Material[] icons = {Material.COMPASS, Material.GRASS_BLOCK, Material.CHEST, Material.COMPARATOR, Material.NETHER_STAR, Material.CRAFTING_TABLE, Material.BOOK};
        for (int i = 0; i < tabs.length; i++) {
            tutorialItem(menu, 10 + i, icons[i],
                current == i + 1 ? "<bold><gradient:#FFF200:#258BFF>" + tabs[i] + "</gradient></bold>" : "<white>" + tabs[i] + "</white>",
                List.of(current == i + 1 ? "<green>● OPEN</green>" : "<gray>Click to open</gray>"));
        }
        String[] titles = {"WELCOME TO CORE SMP", "SURVIVAL & SAFE ZONES", "KITS, RANKS & CRAFTING", "YOUR SETTINGS & COSMETICS", "STRENGTH SMP", "ALL CUSTOM RECIPES", "COMMANDS & HELP"};
        tutorialItem(menu, 4, Material.NETHER_STAR,
            "<bold><gradient:#FFF200:#FFD000>CORE</gradient> <gradient:#42E8FF:#1677FF>SMP</gradient> <white>GUIDE</white></bold>",
            List.of("<gray>" + titles[current - 1] + "</gray>", "<dark_gray>Simple guide • Section " + current + " of 7</dark_gray>"));

        switch (current) {
            case 1 -> {
                tutorialItem(menu, 20, Material.GRASS_BLOCK, "<green>1. PLAY SURVIVAL", List.of("<gray>Explore, gather resources, build</gray>", "<gray>and make your base.</gray>"));
                tutorialItem(menu, 22, Material.COMPASS, "<aqua>2. FIND YOUR WAY", List.of("<gray>Use the server spawn and read</gray>", "<gray>the zone indicators around spawn.</gray>"));
                tutorialItem(menu, 24, Material.BOOK, "<gold>3. LEARN THE SERVER", List.of("<gray>Open the tabs above for kits,</gray>", "<gray>settings, recipes and commands.</gray>"));
                tutorialItem(menu, 31, Material.PAPER, "<yellow>NEED HELP?", List.of("<gray>Use </gray><aqua>/tutorial</aqua><gray> any time to reopen</gray>", "<gray>this guide.</gray>"));
            }
            case 2 -> {
                tutorialItem(menu, 19, Material.RED_STAINED_GLASS, "<red>RED ZONE • SAFE", List.of("<gray>PvP is disabled.</gray>", "<gray>Building is restricted.</gray>"));
                tutorialItem(menu, 21, Material.LIME_STAINED_GLASS, "<green>GREEN ZONE • PvP", List.of("<gray>PvP is enabled.</gray>", "<gray>Building is restricted.</gray>"));
                tutorialItem(menu, 23, Material.IRON_SWORD, "<gold>OUTSIDE THE ZONES", List.of("<gray>Normal survival rules apply.</gray>", "<gray>Choose where you build carefully.</gray>"));
                tutorialItem(menu, 25, Material.SHIELD, "<aqua>COMBAT & PROTECTION", List.of("<gray>Combat and temporary protection</gray>", "<gray>can affect entering safe areas.</gray>"));
                tutorialItem(menu, 31, Material.MAP, "<white>ZONE DETAILS", List.of("<yellow>/zones info</yellow><gray> — View zone settings</gray>", "<yellow>/tutorial</yellow><gray> — Reopen this guide</gray>"));
            }
            case 3 -> {
                tutorialItem(menu, 19, Material.CHEST, "<gold>/KITS", List.of("<gray>Open the kit menu and check</gray>", "<gray>which kits your rank can claim.</gray>"));
                tutorialItem(menu, 21, Material.BUNDLE, "<green>STARTER KIT", List.of("<gray>Available to every player.</gray>", "<gray>Other kits require their rank.</gray>"));
                tutorialItem(menu, 23, Material.ANVIL, "<aqua>/CRAFT", List.of("<gray>Open rank-based virtual</gray>", "<gray>crafting stations when eligible.</gray>"));
                tutorialItem(menu, 25, Material.NAME_TAG, "<light_purple>RANKS", List.of("<gray>Your owned rank controls perks.</gray>", "<gray>Your selected tag is cosmetic.</gray>"));
                tutorialItem(menu, 31, Material.BOOK, "<white>REMEMBER", List.of("<gray>Read each kit's preview and</gray>", "<gray>cooldown before claiming.</gray>"));
            }
            case 4 -> {
                tutorialItem(menu, 19, Material.NAME_TAG, "<gold>/TAGS", List.of("<gray>Browse and equip unlocked</gray>", "<gray>player tags.</gray>"));
                tutorialItem(menu, 21, Material.LEATHER_CHESTPLATE, "<aqua>/NAMECOLORS", List.of("<gray>Choose your name colour.</gray>", "<gray>It appears in TAB and overhead.</gray>"));
                tutorialItem(menu, 23, Material.WRITABLE_BOOK, "<light_purple>/CHATCOLORS", List.of("<gray>Choose your chat message colour.</gray>", "<gray>Separate from name colours.</gray>"));
                tutorialItem(menu, 25, Material.COMPARATOR, "<green>UNEQUIP ANY TIME", List.of("<gray>Use the unequip option in each</gray>", "<gray>menu to return to default.</gray>"));
                tutorialItem(menu, 31, Material.PAINTING, "<white>KEEP IT SIMPLE", List.of("<gray>Open a menu, preview a style,</gray>", "<gray>then click to equip it.</gray>"));
            }
            case 5 -> {
                tutorialItem(menu, 19, Material.EXPERIENCE_BOTTLE, "<green>YOUR STRENGTH", List.of("<gray>New players start at 0.</gray>", "<gray>Default range: -3 to +5.</gray>"));
                tutorialItem(menu, 21, Material.NETHER_STAR, "<gold>GAIN & LOSE", List.of("<gray>Strength changes through the</gray>", "<gray>server's Strength system.</gray>"));
                tutorialItem(menu, 23, Material.EMERALD, "<aqua>STRENGTH TOKEN", List.of("<gray>Right-click a token to gain</gray>", "<gray>1 strength, up to the maximum.</gray>"));
                tutorialItem(menu, 25, Material.BOOK, "<light_purple>YOUR CLASS", List.of("<gray>Your assigned class has its</gray>", "<gray>own info in the Strength menu.</gray>"));
                tutorialItem(menu, 31, Material.PAPER, "<white>CHECK YOUR STATUS", List.of("<yellow>/strength</yellow><gray> — View your strength</gray>", "<yellow>/withdraw <amount></yellow><gray> — Make tokens</gray>"));
            }
            case 6 -> {
                tutorialItem(menu, 19, Material.GOLDEN_APPLE, "<gold>GOLDEN APPLE", List.of("<gray>Click to view the server recipe.</gray>"));
                tutorialItem(menu, 20, Material.COBWEB, "<white>COBWEB", List.of("<gray>Click to view the server recipe.</gray>"));
                tutorialItem(menu, 21, Material.ANVIL, "<gray>ANVIL", List.of("<gray>Click to view the server recipe.</gray>"));
                tutorialItem(menu, 22, Material.ENDER_EYE, "<aqua>ENDER EYE", List.of("<gray>Click to view the custom recipe.</gray>"));
                tutorialItem(menu, 23, Material.EMERALD, "<green>STRENGTH TOKEN", List.of("<gray>Click to view its recipe.</gray>"));
                tutorialItem(menu, 24, Material.ENCHANTED_BOOK, "<light_purple>REROLL BOOK", List.of("<gray>Click to view its recipe.</gray>"));
                tutorialItem(menu, 31, Material.CRAFTING_TABLE, "<yellow>RECIPE PREVIEW", List.of("<gray>Click any recipe above to see</gray>", "<gray>the 3×3 crafting layout.</gray>"));
            }
            case 7 -> {
                tutorialItem(menu, 19, Material.COMPASS, "<gold>SERVER BASICS", List.of("<yellow>/tutorial</yellow><gray> — Open this guide</gray>", "<yellow>/discord</yellow><gray> — Get the Discord invite</gray>", "<yellow>/zones info</yellow><gray> — Zone information</gray>"));
                tutorialItem(menu, 21, Material.CHEST, "<green>ITEMS & PERKS", List.of("<yellow>/kits</yellow><gray> — View kits</gray>", "<yellow>/craft</yellow><gray> — Rank crafting menu</gray>", "<yellow>/rank choose</yellow><gray> — Select an owned tag</gray>"));
                tutorialItem(menu, 23, Material.PAINTING, "<aqua>CUSTOMIZATION", List.of("<yellow>/tags</yellow><gray> — Tags menu</gray>", "<yellow>/namecolors</yellow><gray> — Name colours</gray>", "<yellow>/chatcolors</yellow><gray> — Chat colours</gray>"));
                tutorialItem(menu, 25, Material.NETHER_STAR, "<light_purple>STRENGTH", List.of("<yellow>/strength</yellow><gray> — Your status</gray>", "<yellow>/strengthsmp:recipes</yellow><gray> — Strength recipes</gray>", "<yellow>/strengthsmp controls</yellow><gray> — Keybind toggle</gray>"));
                tutorialItem(menu, 31, Material.PAPER, "<white>COMMUNITY & SUPPORT", List.of("<gray>Click to get the official Discord link.</gray>", "<aqua>discord.gg/znxwKpH2S9</aqua>"));
            }
        }
        tutorialItem(menu, 48, Material.ARROW, "<white>← PREVIOUS", List.of("<gray>Go to the previous section.</gray>"));
        tutorialItem(menu, 49, Material.BARRIER, "<red>CLOSE", List.of("<gray>Close the guide.</gray>"));
        tutorialItem(menu, 50, current == 7 ? Material.LIME_DYE : Material.SPECTRAL_ARROW,
            current == 7 ? "<green>FINISH</green>" : "<aqua>NEXT →</aqua>",
            List.of("<gray>" + (current == 7 ? "Finish the guide" : "Next section") + "</gray>"));
        player.openInventory(menu);
    }

    private static final String RECIPE_PREVIEW_PREFIX = "CORE RECIPE • ";

    private void openRecipePreview(Player player, String recipe) {
        Inventory menu = Bukkit.createInventory(null, 45, Component.text(RECIPE_PREVIEW_PREFIX + recipe));
        Material glass = Material.GRAY_STAINED_GLASS_PANE;
        for (int i = 0; i < 45; i++) {
            ItemStack filler = new ItemStack(glass);
            var fm = filler.getItemMeta();
            fm.displayName(Component.text(" "));
            filler.setItemMeta(fm);
            menu.setItem(i, filler);
        }
        // Clear the 3x3 crafting area.
        int[] grid = {10,11,12,19,20,21,28,29,30};
        for (int slot : grid) menu.setItem(slot, null);

        switch (recipe) {
            case "GOLDEN APPLE" -> {
                menu.setItem(11, new ItemStack(Material.GOLD_INGOT));
                menu.setItem(19, new ItemStack(Material.GOLD_INGOT));
                menu.setItem(20, new ItemStack(Material.APPLE));
                menu.setItem(21, new ItemStack(Material.GOLD_INGOT));
                menu.setItem(29, new ItemStack(Material.GOLD_INGOT));
                menu.setItem(25, new ItemStack(Material.GOLDEN_APPLE));
            }
            case "COBWEB" -> {
                for (int slot : new int[]{10,12,20,28,30}) menu.setItem(slot, new ItemStack(Material.STRING));
                menu.setItem(25, new ItemStack(Material.COBWEB));
            }
            case "ANVIL" -> {
                for (int slot : new int[]{10,11,12,28,29,30}) menu.setItem(slot, new ItemStack(Material.IRON_INGOT));
                menu.setItem(20, new ItemStack(Material.IRON_BLOCK));
                menu.setItem(25, new ItemStack(Material.ANVIL));
            }
            case "ENDER EYE" -> {
                menu.setItem(11, new ItemStack(Material.BLAZE_POWDER));
                menu.setItem(20, new ItemStack(Material.EMERALD));
                menu.setItem(29, new ItemStack(Material.BLAZE_POWDER));
                menu.setItem(25, new ItemStack(Material.ENDER_EYE));
            }
            case "STRENGTH TOKEN" -> {
                Material[] ingredients = {
                    Material.ENCHANTED_GOLDEN_APPLE, Material.NETHERITE_INGOT, Material.ENCHANTED_GOLDEN_APPLE,
                    Material.NETHERITE_INGOT, Material.NETHER_STAR, Material.NETHERITE_INGOT,
                    Material.ENCHANTED_GOLDEN_APPLE, Material.NETHERITE_INGOT, Material.ENCHANTED_GOLDEN_APPLE
                };
                for (int i = 0; i < grid.length; i++) menu.setItem(grid[i], new ItemStack(ingredients[i]));
                menu.setItem(25, new ItemStack(Material.EMERALD));
            }
            case "REROLL BOOK" -> {
                Material[] ingredients = {
                    Material.DIAMOND_BLOCK, Material.NETHERITE_HOE, Material.DIAMOND_BLOCK,
                    Material.ECHO_SHARD, Material.WITHER_SKELETON_SKULL, Material.ECHO_SHARD,
                    Material.DIAMOND_BLOCK, Material.TRIDENT, Material.DIAMOND_BLOCK
                };
                for (int i = 0; i < grid.length; i++) menu.setItem(grid[i], new ItemStack(ingredients[i]));
                menu.setItem(25, new ItemStack(Material.ENCHANTED_BOOK));
            }
        }
        ItemStack arrow = new ItemStack(Material.ARROW);
        var am = arrow.getItemMeta();
        am.displayName(mini.deserialize("<yellow>← Back to recipes</yellow>"));
        arrow.setItemMeta(am);
        menu.setItem(40, arrow);
        player.openInventory(menu);
    }

    @EventHandler
    public void onRecipePreviewClick(InventoryClickEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(event.getView().title());
        if (!title.startsWith(RECIPE_PREVIEW_PREFIX)) return;
        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player && event.getRawSlot() == 40) {
            openTutorial(player, 6);
        }
    }

    @EventHandler
    public void onTutorialClick(InventoryClickEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        if (!title.startsWith(GUIDE_TITLE_PREFIX)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int page;
        try { page = Integer.parseInt(title.substring(GUIDE_TITLE_PREFIX.length()).split("/")[0]); }
        catch (RuntimeException ignored) { return; }
        int slot = event.getRawSlot();
        if (slot >= 10 && slot <= 16) { openTutorial(player, slot - 9); return; }
        if (slot == 48 && page > 1) { openTutorial(player, page - 1); return; }
        if (slot == 50) { if (page < 7) openTutorial(player, page + 1); else player.closeInventory(); return; }
        if (slot == 49) { player.closeInventory(); return; }
        if (page == 6) {
            switch (slot) {
                case 19 -> openRecipePreview(player, "GOLDEN APPLE");
                case 20 -> openRecipePreview(player, "COBWEB");
                case 21 -> openRecipePreview(player, "ANVIL");
                case 22 -> openRecipePreview(player, "ENDER EYE");
                case 23 -> openRecipePreview(player, "STRENGTH TOKEN");
                case 24 -> openRecipePreview(player, "REROLL BOOK");
            }
        } else if (page == 7 && slot == 31) {
            player.closeInventory();
            player.sendMessage(mini.deserialize("<gray>Join CORE SMP: <click:open_url:'https://discord.gg/znxwKpH2S9'><underlined><aqua>discord.gg/znxwKpH2S9</aqua></underlined></click></gray>"));
        }
    }

    private static final String KIT_MENU_TITLE = "CORE SMP KITS";

    private void openKitsMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 54, Component.text(KIT_MENU_TITLE));
        int[] slots = {19, 21, 23, 25};
        Material[] icons = {
            Material.DIAMOND_CHESTPLATE,
            Material.DIAMOND_SWORD,
            Material.FIREWORK_ROCKET,
            Material.NETHER_STAR
        };
        int[] rarity = {3, 5, 6, 9};

        // Full CORE navy-and-gold frame with blue accents.
        for (int slot = 0; slot < 9; slot++) {
            menu.setItem(slot, zonePane(slot % 2 == 0 ? Material.YELLOW_STAINED_GLASS_PANE : Material.BLUE_STAINED_GLASS_PANE));
            menu.setItem(36 + slot, zonePane(slot % 2 == 0 ? Material.BLUE_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE));
        }
        for (int row = 1; row <= 3; row++) {
            menu.setItem(row * 9, zonePane(Material.BLUE_STAINED_GLASS_PANE));
            menu.setItem(row * 9 + 8, zonePane(Material.YELLOW_STAINED_GLASS_PANE));
        }

        ItemStack header = new ItemStack(Material.NETHER_STAR);
        var headerMeta = header.getItemMeta();
        headerMeta.displayName(mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>✦ CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient> KITS ✦</bold>"));
        headerMeta.lore(List.of(
            mini.deserialize("<gray>Choose the kit unlocked by your rank.</gray>"),
            mini.deserialize("<yellow>Left-click</yellow><gray> to claim</gray> <dark_gray>•</dark_gray> <aqua>Right-click</aqua><gray> to preview</gray>")
        ));
        headerMeta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        header.setItemMeta(headerMeta);
        menu.setItem(4, header);

        for (int i = 0; i < KIT_ORDER.size(); i++) {
            String rank = KIT_ORDER.get(i);
            Set<String> ranks = ownedRanks.getOrDefault(player.getUniqueId(), Set.of());
            boolean allowed = player.isOp()
                || ranks.contains(rank)
                || (rank.equals("VIP+") && ranks.contains("MVP"))
                || (rank.equals("BOOSTER") && ranks.contains("BOOSTER+"));
            long readyAt = getConfig().getLong("kit-cooldowns." + player.getUniqueId() + "." + rank, 0L);
            boolean cooling = readyAt > System.currentTimeMillis();

            ItemStack icon = new ItemStack(icons[i]);
            var meta = icon.getItemMeta();
            String rankName = rankTag(rank) == null ? "<bold><white>" + rank + "</white></bold>" : rankTag(rank);
            meta.displayName(mini.deserialize("<bold>" + rankName + " <gradient:#FFD21F:#258BFF>KIT</gradient></bold>"));

            List<Component> lore = new ArrayList<>();
            lore.add(mini.deserialize("<dark_gray>━━━━━━━━━━━━━━━━━━━━"));
            lore.add(mini.deserialize("<gold><bold>LOADOUT DETAILS</bold></gold>"));
            lore.add(mini.deserialize("<white>Exclusive gear and supplies</white>"));
            lore.add(mini.deserialize("<white>for the <yellow>" + rank + "</yellow> rank.</white>"));
            lore.add(Component.empty());
            lore.add(mini.deserialize("<gold>RARITY</gold> <yellow>" + "★".repeat(rarity[i])
                + "</yellow><dark_gray>" + "☆".repeat(10 - rarity[i]) + "</dark_gray>"));
            lore.add(Component.empty());
            lore.add(mini.deserialize("<gold>ACCESS</gold>"));
            if (!allowed) {
                lore.add(mini.deserialize("<red><bold>✖ NO PERMISSION</bold></red>"));
                lore.add(mini.deserialize("<gray>Requires " + (rank.equals("VIP+") ? "VIP+ or MVP" : rank) + "</gray>"));
            } else if (cooling) {
                lore.add(mini.deserialize("<yellow><bold>◷ " + formatRemaining(readyAt - System.currentTimeMillis()) + "</bold></yellow>"));
                lore.add(mini.deserialize("<gray>Until your next claim</gray>"));
            } else {
                lore.add(mini.deserialize("<green><bold>✔ AVAILABLE TO CLAIM</bold></green>"));
            }
            lore.add(Component.empty());
            lore.add(mini.deserialize("<yellow><bold>LEFT CLICK</bold></yellow> <gray>— Claim kit</gray>"));
            lore.add(mini.deserialize("<aqua><bold>RIGHT CLICK</bold></aqua> <gray>— Preview items</gray>"));
            lore.add(mini.deserialize("<dark_gray>Cooldown: " + kitCooldownHours(rank) + " hours"));
            lore.add(mini.deserialize("<dark_gray>━━━━━━━━━━━━━━━━━━━━"));
            meta.lore(lore);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
            icon.setItemMeta(meta);
            if (allowed) {
                icon.addUnsafeEnchantment(Enchantment.UNBREAKING, 1);
                var glintMeta = icon.getItemMeta();
                glintMeta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
                icon.setItemMeta(glintMeta);
            }
            menu.setItem(slots[i], icon);
            menu.setItem(slots[i] - 9, zonePane(i % 2 == 0 ? Material.LIGHT_BLUE_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE));
        }

        // Dedicated bottom guide row keeps the four kit cards uncluttered.
        for (int slot = 45; slot < 54; slot++) {
            menu.setItem(slot, zonePane(slot % 2 == 0
                ? Material.BLUE_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE));
        }

        ItemStack cooldownInfo = new ItemStack(Material.CLOCK);
        var cooldownMeta = cooldownInfo.getItemMeta();
        cooldownMeta.displayName(mini.deserialize("<bold><yellow>⏳ KIT COOLDOWNS</yellow></bold>"));
        cooldownMeta.lore(List.of(
            mini.deserialize("<gray>VIP / BOOSTER: <white>24 hours</white></gray>"),
            mini.deserialize("<gray>VIP+ / CORE: <white>42 hours</white></gray>"),
            mini.deserialize("<dark_gray>Each kit has its own timer.</dark_gray>")
        ));
        cooldownInfo.setItemMeta(cooldownMeta);
        menu.setItem(47, cooldownInfo);

        ItemStack info = new ItemStack(Material.WRITABLE_BOOK);
        var infoMeta = info.getItemMeta();
        infoMeta.displayName(mini.deserialize("<bold><gradient:#FFD21F:#258BFF>✦ KIT GUIDE ✦</gradient></bold>"));
        infoMeta.lore(List.of(
            mini.deserialize("<gold>RANK EQUIVALENTS</gold>"),
            mini.deserialize("<yellow>MVP</yellow><gray> → VIP+ kit</gray>"),
            mini.deserialize("<yellow>BOOSTER+</yellow><gray> → BOOSTER kit</gray>"),
            Component.empty(),
            mini.deserialize("<yellow>LEFT CLICK</yellow><gray> Claim your kit</gray>"),
            mini.deserialize("<aqua>RIGHT CLICK</aqua><gray> Preview every item</gray>"),
            mini.deserialize("<dark_gray>Starter supplies are separate.</dark_gray>")
        ));
        info.setItemMeta(infoMeta);
        menu.setItem(49, info);

        ItemStack footer = new ItemStack(Material.GOLD_INGOT);
        var footerMeta = footer.getItemMeta();
        footerMeta.displayName(mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient></bold>"));
        footerMeta.lore(List.of(
            mini.deserialize("<gray>Survival-ready loadouts.</gray>"),
            mini.deserialize("<gray>Choose carefully. Fight smart.</gray>")
        ));
        footer.setItemMeta(footerMeta);
        menu.setItem(51, footer);
        player.openInventory(menu);
    }

    private ItemStack zonePane(Material material) {
        ItemStack pane = new ItemStack(material);
        var meta = pane.getItemMeta();
        meta.displayName(Component.text(" "));
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        pane.setItemMeta(meta);
        return pane;
    }

    private static final String KIT_PREVIEW_PREFIX = "CORE KIT PREVIEW: ";

    private void openKitPreview(Player player, String rank) {
        Inventory preview = Bukkit.createInventory(null, 54,
            Component.text(KIT_PREVIEW_PREFIX + rank));
        List<ItemStack> contents = buildRankKit(rank);
        for (int slot = 0; slot < 9; slot++) preview.setItem(slot, zonePane(
            slot % 2 == 0 ? Material.YELLOW_STAINED_GLASS_PANE : Material.BLUE_STAINED_GLASS_PANE));
        ItemStack heading = new ItemStack(Material.CHEST);
        var headingMeta = heading.getItemMeta();
        headingMeta.displayName(mini.deserialize("<bold><gradient:#FFD21F:#258BFF>" + rank + " LOADOUT</gradient></bold>"));
        headingMeta.lore(List.of(mini.deserialize("<gray>Items are arranged in a clean grid.</gray>"),
            mini.deserialize("<yellow>" + contents.size() + " loadout items</yellow>")));
        heading.setItemMeta(headingMeta);
        preview.setItem(4, heading);
        for (int slot = 45; slot < 54; slot++) preview.setItem(slot, zonePane(
            slot % 2 == 0 ? Material.BLUE_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE));
        int[] displaySlots = {
            9,10,11,12,13,14,15,16,17,
            18,19,20,21,22,23,24,25,26,
            27,28,29,30,31,32,33,34,35,
            36,37,38,39,40,41,42,43,44
        };
        for (int i = 0; i < contents.size() && i < displaySlots.length; i++) {
            preview.setItem(displaySlots[i], contents.get(i).clone());
        }
        player.openInventory(preview);
    }

    @EventHandler
    public void onKitPreviewClick(InventoryClickEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(event.getView().title());
        if (!title.startsWith(KIT_PREVIEW_PREFIX)) return;
        event.setCancelled(true);
    }

    private void registerEnderEyeRecipe() {
        org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(this, "custom_ender_eye");
        Bukkit.removeRecipe(key);
        org.bukkit.inventory.ShapedRecipe recipe = new org.bukkit.inventory.ShapedRecipe(key,
            new ItemStack(Material.ENDER_EYE));
        recipe.shape("B", "E", "B");
        recipe.setIngredient('B', Material.BLAZE_POWDER);
        recipe.setIngredient('E', Material.EMERALD);
        Bukkit.addRecipe(recipe);
    }

    private int kitCooldownHours(String rank) {
        return switch (rank) {
            case "VIP+", "CORE" -> 42;
            default -> 24;
        };
    }

    private long kitCooldownMillis(String rank) {
        return java.util.concurrent.TimeUnit.HOURS.toMillis(kitCooldownHours(rank));
    }

    private String formatRemaining(long millis) {
        long seconds = Math.max(0L, (millis + 999L) / 1000L);
        return (seconds / 3600) + "h " + ((seconds % 3600) / 60) + "m";
    }

    private ItemStack kitIcon(Material material, String name, String description) {
        ItemStack item = new ItemStack(material);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        meta.lore(List.of(Component.text(description), Component.text("Click to receive")));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack potion(PotionType type) {
        ItemStack item = new ItemStack(Material.SPLASH_POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionType(type);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack enchanted(Material material, Enchantment enchantment, int level) {
        ItemStack item = new ItemStack(material);
        item.addUnsafeEnchantment(enchantment, level);
        return item;
    }

    private ItemStack gear(Material material, Enchantment main, int mainLevel, boolean mending) {
        ItemStack item = new ItemStack(material);
        if (main != null) item.addUnsafeEnchantment(main, mainLevel);
        item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2);
        if (mending) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private ItemStack rankArmor(Material material, int protection, boolean mending) {
        ItemStack item = new ItemStack(material);
        item.addUnsafeEnchantment(Enchantment.PROTECTION, protection);
        item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2);
        if (mending) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private void addDiamondArmor(List<ItemStack> items, int protection, boolean mending) {
        items.add(rankArmor(Material.DIAMOND_HELMET, protection, mending));
        items.add(rankArmor(Material.DIAMOND_CHESTPLATE, protection, mending));
        items.add(rankArmor(Material.DIAMOND_LEGGINGS, protection, mending));
        items.add(rankArmor(Material.DIAMOND_BOOTS, protection, mending));
    }

    private void addMaxDiamondArmor(List<ItemStack> items) {
        ItemStack helmet = rankArmor(Material.DIAMOND_HELMET, 4, true);
        helmet.addUnsafeEnchantment(Enchantment.RESPIRATION, 3);
        helmet.addUnsafeEnchantment(Enchantment.AQUA_AFFINITY, 1);
        items.add(helmet);

        items.add(rankArmor(Material.DIAMOND_CHESTPLATE, 4, true));

        ItemStack leggings = rankArmor(Material.DIAMOND_LEGGINGS, 4, true);
        leggings.addUnsafeEnchantment(Enchantment.SWIFT_SNEAK, 3);
        items.add(leggings);

        ItemStack boots = rankArmor(Material.DIAMOND_BOOTS, 4, true);
        boots.addUnsafeEnchantment(Enchantment.FEATHER_FALLING, 4);
        boots.addUnsafeEnchantment(Enchantment.DEPTH_STRIDER, 3);
        boots.addUnsafeEnchantment(Enchantment.SOUL_SPEED, 3);
        items.add(boots);
    }

    private ItemStack maxSword(Material material) {
        ItemStack sword = gear(material, Enchantment.SHARPNESS, 5, true);
        sword.addUnsafeEnchantment(Enchantment.LOOTING, 3);
        sword.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 2);
        sword.addUnsafeEnchantment(Enchantment.SWEEPING_EDGE, 3);
        return sword;
    }

    private ItemStack maxPickaxe(Material material) {
        ItemStack pickaxe = gear(material, Enchantment.EFFICIENCY, 5, true);
        pickaxe.addUnsafeEnchantment(Enchantment.FORTUNE, 3);
        return pickaxe;
    }

    private ItemStack maxTool(Material material) {
        return gear(material, Enchantment.EFFICIENCY, 5, true);
    }

    private ItemStack rankBow(int power) {
        ItemStack bow = new ItemStack(Material.BOW);
        bow.addUnsafeEnchantment(Enchantment.POWER, power);
        bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
        if (power >= 5) {
            bow.addUnsafeEnchantment(Enchantment.MENDING, 1);
            bow.addUnsafeEnchantment(Enchantment.FLAME, 1);
            bow.addUnsafeEnchantment(Enchantment.PUNCH, 2);
        }
        return bow;
    }

    private void addCombatPotions(List<ItemStack> items, int healing, int strength, int speed, int weaving) {
        // Splash potions so they can be used quickly during fights.
        for (int i = 0; i < healing; i++) items.add(potion(PotionType.STRONG_HEALING));
        for (int i = 0; i < strength; i++) items.add(potion(PotionType.STRONG_STRENGTH));
        for (int i = 0; i < speed; i++) items.add(potion(PotionType.STRONG_SWIFTNESS));
        for (int i = 0; i < weaving; i++) items.add(potion(PotionType.WEAVING));
    }

    private void addTopTierSupplies(List<ItemStack> items) {
        items.add(new ItemStack(Material.COBWEB, 16));
        items.add(new ItemStack(Material.BREEZE_ROD, 8));
        items.add(new ItemStack(Material.WATER_BUCKET));
        items.add(new ItemStack(Material.COOKED_BEEF, 32));
        items.add(new ItemStack(Material.GOLDEN_CARROT, 16));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 8));
        items.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 16));
        items.add(new ItemStack(Material.ARROW, 32));
        items.add(potion(PotionType.FIRE_RESISTANCE));
        addCombatPotions(items, 2, 0, 1, 1);
    }

    private List<ItemStack> buildRankKit(String rank) {
        String customPath = "kit-loadouts." + rank;
        if (getConfig().isList(customPath)) {
            List<ItemStack> custom = new ArrayList<>();
            for (Object value : getConfig().getList(customPath, List.of())) {
                if (value instanceof ItemStack item && !item.getType().isAir()) custom.add(item.clone());
            }
            return custom;
        }
        List<ItemStack> items = new ArrayList<>();
        switch (rank) {
            case "STARTER" -> {
                // Basic stone tools plus food for every player.
                items.add(new ItemStack(Material.STONE_SWORD));
                items.add(new ItemStack(Material.STONE_PICKAXE));
                items.add(new ItemStack(Material.STONE_AXE));
                items.add(new ItemStack(Material.STONE_SHOVEL));
                items.add(new ItemStack(Material.STONE_HOE));
                items.add(new ItemStack(Material.SHIELD));
                items.add(new ItemStack(Material.TORCH, 32));
                items.add(new ItemStack(Material.COBBLESTONE, 64));
                items.add(new ItemStack(Material.COOKED_BEEF, 32));
                items.add(new ItemStack(Material.GOLDEN_CARROT, 16));
            }
            case "BOOSTER" -> {
                items.add(rankArmor(Material.IRON_HELMET, 1, false));
                items.add(rankArmor(Material.IRON_CHESTPLATE, 1, false));
                items.add(rankArmor(Material.IRON_LEGGINGS, 1, false));
                items.add(rankArmor(Material.IRON_BOOTS, 1, false));
                items.add(gear(Material.IRON_SWORD, Enchantment.SHARPNESS, 2, false));
                items.add(gear(Material.IRON_PICKAXE, Enchantment.EFFICIENCY, 2, false));
                items.add(gear(Material.IRON_AXE, Enchantment.EFFICIENCY, 1, false));
                items.add(gear(Material.IRON_SHOVEL, Enchantment.EFFICIENCY, 1, false));
                items.add(rankBow(2));
                items.add(new ItemStack(Material.ARROW, 32));
                items.add(new ItemStack(Material.COBWEB, 16));
                items.add(new ItemStack(Material.BREEZE_ROD, 16));
                items.add(new ItemStack(Material.WATER_BUCKET));
                items.add(new ItemStack(Material.COOKED_BEEF, 32));
                items.add(new ItemStack(Material.GOLDEN_CARROT, 16));
                items.add(new ItemStack(Material.GOLDEN_APPLE, 3));
                items.add(potion(PotionType.FIRE_RESISTANCE));
                addCombatPotions(items, 1, 0, 1, 0);
            }
            case "VIP" -> {
                addDiamondArmor(items, 2, false);
                items.add(gear(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 3, false));
                items.add(gear(Material.DIAMOND_PICKAXE, Enchantment.EFFICIENCY, 3, false));
                items.add(gear(Material.DIAMOND_AXE, Enchantment.EFFICIENCY, 2, false));
                items.add(gear(Material.DIAMOND_SHOVEL, Enchantment.EFFICIENCY, 2, false));
                items.add(rankBow(3));
                items.add(new ItemStack(Material.ARROW, 64));
                items.add(new ItemStack(Material.COBWEB, 24));
                items.add(new ItemStack(Material.BREEZE_ROD, 24));
                items.add(new ItemStack(Material.WATER_BUCKET, 2));
                items.add(new ItemStack(Material.COOKED_BEEF, 64));
                items.add(new ItemStack(Material.GOLDEN_CARROT, 32));
                items.add(new ItemStack(Material.GOLDEN_APPLE, 5));
                items.add(potion(PotionType.FIRE_RESISTANCE));
                addCombatPotions(items, 2, 0, 1, 1);
            }
            case "VIP+" -> {
                addDiamondArmor(items, 3, false);
                items.add(gear(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 3, false));
                items.add(gear(Material.DIAMOND_PICKAXE, Enchantment.EFFICIENCY, 3, false));
                items.add(gear(Material.DIAMOND_AXE, Enchantment.EFFICIENCY, 2, false));
                items.add(gear(Material.DIAMOND_SHOVEL, Enchantment.EFFICIENCY, 2, false));
                items.add(rankBow(3));
                addTopTierSupplies(items);
            }
            case "CORE" -> {
                addDiamondArmor(items, 3, false);
                items.add(gear(Material.NETHERITE_SWORD, Enchantment.SHARPNESS, 4, false));
                items.add(gear(Material.NETHERITE_PICKAXE, Enchantment.EFFICIENCY, 4, false));
                items.add(gear(Material.NETHERITE_AXE, Enchantment.EFFICIENCY, 3, false));
                items.add(gear(Material.NETHERITE_SHOVEL, Enchantment.EFFICIENCY, 3, false));
                items.add(rankBow(4));
                items.add(new ItemStack(Material.SHIELD));
                items.add(new ItemStack(Material.OBSIDIAN, 16));
                items.add(new ItemStack(Material.GOLDEN_APPLE, 8));
                addTopTierSupplies(items);
            }
        }
        // Temporary Season 1 launch balance: keep useful progression without filling
        // every slot with combat supplies. These values can be restored after week one.
        fillKitSlots(items, rank);
        return items;
    }

    private void fillKitSlots(List<ItemStack> items, String rank) {
        List<ItemStack> extras = new ArrayList<>();
        switch (rank) {
            case "STARTER" -> {
                extras.add(new ItemStack(Material.COOKED_BEEF, 16));
                extras.add(new ItemStack(Material.TORCH, 32));
                extras.add(new ItemStack(Material.COBBLESTONE, 64));
                extras.add(new ItemStack(Material.OAK_LOG, 32));
                extras.add(new ItemStack(Material.ARROW, 16));
                extras.add(new ItemStack(Material.BREAD, 16));
            }
            case "BOOSTER" -> {
                extras.add(new ItemStack(Material.GOLDEN_APPLE, 3));
                extras.add(new ItemStack(Material.COOKED_BEEF, 16));
                extras.add(new ItemStack(Material.COBWEB, 4));
                extras.add(new ItemStack(Material.BREEZE_ROD, 4));
                extras.add(new ItemStack(Material.ARROW, 16));
                extras.add(new ItemStack(Material.GOLDEN_CARROT, 12));
            }
            case "VIP" -> {
                extras.add(new ItemStack(Material.GOLDEN_APPLE, 5));
                extras.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 8));
                extras.add(new ItemStack(Material.COBWEB, 8));
                extras.add(new ItemStack(Material.BREEZE_ROD, 8));
                extras.add(new ItemStack(Material.ARROW, 32));
                extras.add(new ItemStack(Material.GOLDEN_CARROT, 16));
            }
            default -> {
                extras.add(new ItemStack(Material.GOLDEN_APPLE, 8));
                extras.add(new ItemStack(Material.OBSIDIAN, 16));
                extras.add(new ItemStack(Material.COBWEB, 12));
                extras.add(new ItemStack(Material.BREEZE_ROD, 8));
                extras.add(new ItemStack(Material.ARROW, 32));
                extras.add(new ItemStack(Material.GOLDEN_CARROT, 24));
                extras.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 16));
            }
        }
        int index = 0;
        while (items.size() < 27 && !extras.isEmpty()) {
            items.add(extras.get(index % extras.size()).clone());
            index++;
        }
    }

    @EventHandler
    public void onKitsMenuClick(InventoryClickEvent event) {
        if (!event.getView().title().equals(Component.text(KIT_MENU_TITLE))) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;

        int[] slots = {19, 21, 23, 25};
        int index = -1;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == event.getSlot()) { index = i; break; }
        }
        if (index < 0) return;

        String rank = KIT_ORDER.get(index);
        if (event.getClick().isRightClick()) {
            openKitPreview(player, rank);
            return;
        }
        if (!event.getClick().isLeftClick()) return;
        Set<String> ranks = ownedRanks.getOrDefault(player.getUniqueId(), Set.of());
        boolean allowed = player.isOp()
            || ranks.contains(rank)
            || (rank.equals("VIP+") && ranks.contains("MVP"))
            || (rank.equals("BOOSTER") && ranks.contains("BOOSTER+"));
        if (!allowed) {
            player.sendMessage(Component.text("You need the " + (rank.equals("VIP+") ? "VIP+ or MVP" : rank) + " rank to claim this kit.",
                net.kyori.adventure.text.format.NamedTextColor.RED));
            return;
        }

        String path = "kit-cooldowns." + player.getUniqueId() + "." + rank;
        long readyAt = getConfig().getLong(path, 0L);
        if (readyAt > System.currentTimeMillis()) {
            player.sendMessage(Component.text("That kit is on cooldown for "
                + formatRemaining(readyAt - System.currentTimeMillis()) + "."));
            return;
        }

        List<ItemStack> items = buildRankKit(rank);
        for (ItemStack item : items) {
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
            leftovers.values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        }
        getConfig().set(path, System.currentTimeMillis() + kitCooldownMillis(rank));
        saveConfig();
        player.closeInventory();
        player.sendMessage(Component.text(rank + " kit claimed. Cooldown: " + kitCooldownHours(rank) + " hours."));
    }

    @EventHandler
    public void onKitsMenuDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
            .serialize(event.getView().title());
        if (event.getView().title().equals(Component.text(KIT_MENU_TITLE))
                || title.startsWith(KIT_PREVIEW_PREFIX)) {
            event.setCancelled(true);
        }
    }

    private void cancelSpawnTeleport(Player player, String reason) {
        BukkitTask task = spawnTeleportTasks.remove(player.getUniqueId());
        if (task != null) task.cancel();
        if (reason != null) player.sendMessage(Component.text(reason));
    }

    private void beginSpawnTeleport(Player player) {
        UUID id = player.getUniqueId();
        if (spawnTeleportTasks.containsKey(id)) {
            player.sendMessage(Component.text("Your spawn teleport is already counting down."));
            return;
        }
        long now = System.currentTimeMillis();
        Long combatExpiry = combatUntil.get(id);
        if (combatExpiry != null && combatExpiry > now) {
            player.sendMessage(Component.text("You cannot teleport to spawn while in combat."));
            return;
        }
        Long cooldownExpiry = spawnCooldowns.get(id);
        if (!player.isOp() && cooldownExpiry != null && cooldownExpiry > now) {
            long seconds = Math.max(1L, (cooldownExpiry - now + 999L) / 1000L);
            player.sendMessage(Component.text("Wait " + seconds + "s before using /spawn again."));
            return;
        }

        Location startingLocation = player.getLocation().clone();
        player.sendMessage(Component.text("Teleporting to spawn in 5 seconds. Don't move or take damage."));
        final int[] secondsLeft = {5};
        final BukkitTask[] taskRef = new BukkitTask[1];
        taskRef[0] = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!player.isOnline()) {
                spawnTeleportTasks.remove(id);
                taskRef[0].cancel();
                return;
            }
            if (secondsLeft[0] <= 1) {
                spawnTeleportTasks.remove(id);
                taskRef[0].cancel();
                Location target = player.getWorld().getSpawnLocation();
                target.setYaw(player.getLocation().getYaw());
                target.setPitch(player.getLocation().getPitch());
                player.teleport(target);
                if (!player.isOp()) spawnCooldowns.put(id, System.currentTimeMillis() + 10_000L);
                player.sendMessage(Component.text("Teleported to spawn."));
                return;
            }
            secondsLeft[0]--;
            player.sendActionBar(Component.text("SPAWN IN " + secondsLeft[0] + "..."));
        }, 20L, 20L);
        spawnTeleportTasks.put(id, taskRef[0]);
    }

    @EventHandler
    public void onCombatTaggedTeleportIntoSpawn(PlayerTeleportEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        Long combatExpiry = combatUntil.get(player.getUniqueId());
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to != null && combatExpiry != null && combatExpiry > System.currentTimeMillis()
                && !isInSpawnProtection(from) && isInSpawnProtection(to)) {
            event.setCancelled(true);
            player.sendMessage(Component.text("You cannot enter spawn while in combat.",
                net.kyori.adventure.text.format.NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onSpawnTeleportMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();

        // Combat-tagged players cannot cross into the protected spawn area.
        // Players already inside can still leave normally.
        Long combatExpiry = combatUntil.get(player.getUniqueId());
        if (to != null && combatExpiry != null && combatExpiry > System.currentTimeMillis()
                && !isInSpawnProtection(from) && isInSpawnProtection(to)) {
            event.setCancelled(true);
            player.sendMessage(Component.text("You cannot enter spawn while in combat.",
                net.kyori.adventure.text.format.NamedTextColor.RED));
            return;
        }

        if (!spawnTeleportTasks.containsKey(player.getUniqueId())) return;
        if (to != null && (from.getWorld() != to.getWorld()
                || from.getX() != to.getX()
                || from.getY() != to.getY()
                || from.getZ() != to.getZ())) {
            cancelSpawnTeleport(player, "Spawn teleport cancelled because you moved.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.joinMessage(null);
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!getConfig().getBoolean("seen-player." + id, false)) {
            long expiry = System.currentTimeMillis() + 600_000L;
            protectedUntil.put(id, expiry);
            getConfig().set("seen-player." + id, true);
            getConfig().set("protected-players." + id, expiry);

            // One-time CORE SMP starter kit: food only.
            List<ItemStack> starterItems = List.of(
                new ItemStack(Material.COOKED_BEEF, 32),
                new ItemStack(Material.BREAD, 16)
            );
            Map<Integer, ItemStack> starterLeftovers =
                player.getInventory().addItem(starterItems.toArray(new ItemStack[0]));
            starterLeftovers.values().forEach(item ->
                player.getWorld().dropItemNaturally(player.getLocation(), item));

            player.sendActionBar(Component.text("NEW PLAYER PROTECTION • 10:00"));
            saveConfig();
        } else if (isProtected(player)) {
            player.sendActionBar(Component.text("NEW PLAYER PROTECTION IS ACTIVE"));
        }
        updatePlayerTabName(player);
        String raw = rawTags.get(id);
        if (raw != null) applyTagToOnlinePlayer(id, raw);
        sentFakeEntries.put(id, Set.of());
        updateTabLists();
        updateSidebar(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        event.quitMessage(null);
        Player player = event.getPlayer();
        cancelSpawnTeleport(player, null);
        sentFakeEntries.remove(player.getUniqueId());
        cooldownOriginalBoards.remove(player.getUniqueId());
        cooldownBoards.remove(player.getUniqueId());
        cooldownSidebarEntries.remove(player.getUniqueId());
        sidebarBoards.remove(player.getUniqueId());
        previousScoreboards.remove(player.getUniqueId());
        Bukkit.getScheduler().runTask(this, this::updateTabLists);
        Long until = combatUntil.remove(player.getUniqueId());
        if (until != null && until > System.currentTimeMillis()) {
            player.setHealth(0.0);
            Bukkit.broadcast(Component.text(player.getName() + " logged out during combat and was slain."));
        }
    }

    private void rotateSimulatedPlayers() {
        List<String> shuffled = new ArrayList<>(SIMULATED_NAME_POOL);
        java.util.Collections.shuffle(shuffled);
        int amount = 8 + java.util.concurrent.ThreadLocalRandom.current().nextInt(5);
        simulatedPlayerNames.clear();
        simulatedPlayerNames.addAll(shuffled.subList(0, amount));
        assignRandomSkins();
        updateTabLists();
    }

    private void startSimulatedPlayers() {
        simulatedPlayersEnabled = true;
        if (simulatedPlayersTicker != null) simulatedPlayersTicker.cancel();
        rotateSimulatedPlayers();
        simulatedPlayersTicker = Bukkit.getScheduler().runTaskTimer(
            this, this::rotateSimulatedPlayers, 216000L, 216000L
        );
    }

    private void stopSimulatedPlayers() {
        simulatedPlayersEnabled = false;
        if (simulatedPlayersTicker != null) {
            simulatedPlayersTicker.cancel();
            simulatedPlayersTicker = null;
        }
        simulatedPlayerNames.clear();
        updateTabLists();
    }

    private void loadRandomSkinPool() {
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            List<List<TextureProperty>> loaded = new ArrayList<>();
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            for (String account : SKIN_SOURCE_ACCOUNTS) {
                try {
                    HttpRequest lookup = HttpRequest.newBuilder(URI.create(
                        "https://api.mojang.com/users/profiles/minecraft/" + account
                    )).timeout(Duration.ofSeconds(8)).header("User-Agent", "AskyriaEssentials/1.0").GET().build();
                    HttpResponse<String> lookupResponse = client.send(lookup, HttpResponse.BodyHandlers.ofString());
                    if (lookupResponse.statusCode() != 200) continue;
                    String uuid = JsonParser.parseString(lookupResponse.body()).getAsJsonObject().get("id").getAsString();
                    HttpRequest profile = HttpRequest.newBuilder(URI.create(
                        "https://sessionserver.mojang.com/session/minecraft/profile/" + uuid + "?unsigned=false"
                    )).timeout(Duration.ofSeconds(8)).header("User-Agent", "AskyriaEssentials/1.0").GET().build();
                    HttpResponse<String> profileResponse = client.send(profile, HttpResponse.BodyHandlers.ofString());
                    if (profileResponse.statusCode() != 200) continue;
                    JsonArray properties = JsonParser.parseString(profileResponse.body()).getAsJsonObject().getAsJsonArray("properties");
                    List<TextureProperty> textures = new ArrayList<>();
                    for (int i = 0; i < properties.size(); i++) {
                        JsonObject property = properties.get(i).getAsJsonObject();
                        if (!"textures".equals(property.get("name").getAsString())) continue;
                        String signature = property.has("signature") ? property.get("signature").getAsString() : null;
                        textures.add(new TextureProperty("textures", property.get("value").getAsString(), signature));
                    }
                    if (!textures.isEmpty()) loaded.add(List.copyOf(textures));
                } catch (Exception ex) {
                    getLogger().fine("Could not load a display skin from " + account + ": " + ex.getMessage());
                }
            }
            // Deduplicate by the actual signed skin texture so two source accounts
            // that share a default skin cannot produce duplicate-looking entries.
            java.util.LinkedHashMap<String, List<TextureProperty>> unique = new java.util.LinkedHashMap<>();
            for (List<TextureProperty> skin : loaded) {
                String textureKey = skin.stream()
                    .filter(property -> "textures".equals(property.getName()))
                    .map(TextureProperty::getValue)
                    .findFirst().orElse("");
                if (!textureKey.isEmpty()) unique.putIfAbsent(textureKey, skin);
            }
            Bukkit.getScheduler().runTask(this, () -> {
                randomSkinPool = List.copyOf(unique.values());
                assignRandomSkins();
                // Re-send profile entries so clients receive the skin textures after loading.
                sentFakeEntries.clear();
                updateTabLists();
                getLogger().info("Loaded " + randomSkinPool.size() + " random display skins.");
            });
        });
    }

    private void assignRandomSkins() {
        simulatedPlayerSkins.clear();
        if (randomSkinPool.isEmpty()) return;
        List<List<TextureProperty>> shuffledSkins = new ArrayList<>(randomSkinPool);
        java.util.Collections.shuffle(shuffledSkins);
        int skinCount = Math.min(simulatedPlayerNames.size(), shuffledSkins.size());
        for (int i = 0; i < skinCount; i++) {
            simulatedPlayerSkins.put(simulatedPlayerNames.get(i), shuffledSkins.get(i));
        }
        if (skinCount < simulatedPlayerNames.size()) {
            getLogger().warning("Only " + skinCount + " unique skins loaded for "
                + simulatedPlayerNames.size() + " display names; remaining names will use the default skin.");
        }
    }

    private UUID fakeProfileId(String name) {
        return UUID.nameUUIDFromBytes(("askyria-display-player:" + name.toLowerCase()).getBytes(StandardCharsets.UTF_8));
    }

    private void sendFakeEntries(Player viewer, List<String> names) {
        if (!packetEventsReady) return;
        Set<UUID> previous = sentFakeEntries.getOrDefault(viewer.getUniqueId(), Set.of());
        Set<UUID> current = new HashSet<>();
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> additions = new ArrayList<>();
        for (String name : names) {
            UUID id = fakeProfileId(name);
            current.add(id);
            {
                UserProfile profile = new UserProfile(id, name,
                    simulatedPlayerSkins.getOrDefault(name, List.of()));
                additions.add(new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                    profile, true, 0, GameMode.SURVIVAL, Component.text(name), null, 0, true
                ));
            }
        }
        List<UUID> removals = previous.stream().filter(id -> !current.contains(id)).toList();
        if (!removals.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, new WrapperPlayServerPlayerInfoRemove(removals));
        }
        if (!additions.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, new WrapperPlayServerPlayerInfoUpdate(
                EnumSet.of(
                    WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                    WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE,
                    WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED,
                    WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LATENCY,
                    WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME,
                    WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LIST_ORDER,
                    WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_HAT
                ), additions
            ));
        }
        sentFakeEntries.put(viewer.getUniqueId(), current);
    }

    private void updateTabLists() {
        List<String> fakeNames = simulatedPlayersEnabled ? List.copyOf(simulatedPlayerNames) : List.of();
        List<String> allNames = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) allNames.add(online.getName());
        allNames.addAll(fakeNames);
        statusPlayerNames = List.copyOf(allNames);
        statusOnlineCount = allNames.size();

        int realOnlineCount = Bukkit.getOnlinePlayers().size();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Component header = mini.deserialize(
                "<bold><gradient:#FFF200:#FFD000:#F4B400>CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient></bold>\n" +
                "\n" +
                " <gray>Players</gray> <bold><gradient:#42E8FF:#00B7FF:#1677FF>" + realOnlineCount + "</gradient></bold> <gray>[</gray><gradient:#42E8FF:#00B7FF:#1677FF>" + Math.max(0, player.getPing()) + "ms</gradient><gray>]</gray>\n"
            );
            Component footer = mini.deserialize(
                "\n" +
                "<gradient:#42E8FF:#00B7FF:#1677FF>/discord</gradient> <gray>|</gray> <gradient:#FFF200:#FFD000:#F4B400>/store</gradient> <gray>|</gray> <gradient:#42E8FF:#00B7FF:#1677FF>/tutorial</gradient>\n" +
                "<gradient:#FFF200:#FFD000:#F4B400>core</gradient><gradient:#42E8FF:#00B7FF:#1677FF>.playsmp.org</gradient>"
            );
            player.sendPlayerListHeaderAndFooter(header, footer);
            sendFakeEntries(player, fakeNames);
        }
    }

    private void updateSidebar(Player player) {
        UUID id = player.getUniqueId();
        Scoreboard board = sidebarBoards.get(id);
        if (board == null) {
            Scoreboard previous = player.getScoreboard();
            previousScoreboards.put(id, previous);
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective objective = board.registerNewObjective(
                "core_sidebar", "dummy",
                mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient></bold>")
            );
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            for (int i = 0; i < 11; i++) {
                String entry = ChatColor.values()[i].toString();
                Team team = board.registerNewTeam("core_line_" + i);
                team.addEntry(entry);
                objective.getScore(entry).setScore(11 - i);
                objective.getScore(entry).numberFormat(NumberFormat.blank());
            }
            sidebarBoards.put(id, board);
            player.setScoreboard(board);
        } else if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }

        int kills = player.getStatistic(Statistic.PLAYER_KILLS);
        int deaths = player.getStatistic(Statistic.DEATHS);
        long playSeconds = player.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20L;
        String playtime = playSeconds >= 3600L
            ? (playSeconds / 3600L) + "h"
            : Math.max(1L, playSeconds / 60L) + "m";
        int ping = Math.max(0, player.getPing());
        int online = Bukkit.getOnlinePlayers().size();

        List<Component> lines = List.of(
            mini.deserialize("<gold>♟</gold> <white>" + player.getName() + "</white>"),
            mini.deserialize("<green>⚔</green> <white>Kills</white> <green>" + kills + "</green>"),
            mini.deserialize("<red>☠</red> <white>Deaths</white> <red>" + deaths + "</red>"),
            mini.deserialize("<aqua>◈</aqua> <white>Ping</white> <aqua>" + ping + "ms</aqua>"),
            mini.deserialize("<light_purple>◷</light_purple> <white>Playtime</white> <light_purple>" + playtime + "</light_purple>"),
            Component.text(" "),
            mini.deserialize("<green>●</green> <white>Players Online</white> <gray>" + online + "</gray>"),
            mini.deserialize("<gradient:#FFD21F:#258BFF>◆ core.playsmp.org</gradient>")
        );

        for (int i = 0; i < 11; i++) {
            Team team = board.getTeam("core_line_" + i);
            if (team != null) team.prefix(i < lines.size() ? lines.get(i) : Component.empty());
        }
        updateAllOverheadNametags(player);
    }

    private void setStoredTag(Player player, String raw) {
        UUID id = player.getUniqueId();
        String boldRaw = "<bold>[" + raw + "]</bold>";
        rawTags.put(id, boldRaw);
        getConfig().set("player-tags." + id, boldRaw);
        tags.put(id, mini.deserialize(boldRaw));
        // Keep the square brackets and bold formatting when applying the tag to TAB/chat.
        applyTagToOnlinePlayer(id, boldRaw);
        saveConfig();
        updateTabLists();
    }

    private void clearStoredTag(Player player) {
        UUID id = player.getUniqueId();
        rawTags.remove(id);
        tags.remove(id);
        getConfig().set("player-tags." + id, null);

        applyIgnColor(player);
        saveConfig();
        updateTabLists();
    }


    @EventHandler
    public void onInvisibleKillerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer != null && killer.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            event.deathMessage(null);
            Bukkit.broadcast(Component.text(victim.getName() + " was killed by an invisible player."));
        }
    }

    private boolean isWithinSpawnSquare(Location location, World.Environment environment, int width) {
        if (location == null || location.getWorld() == null
                || location.getWorld().getEnvironment() != environment) return false;
        Location spawn = location.getWorld().getSpawnLocation();
        int minX = spawn.getBlockX() - width / 2;
        int minZ = spawn.getBlockZ() - width / 2;
        return location.getBlockX() >= minX && location.getBlockX() < minX + width
            && location.getBlockZ() >= minZ && location.getBlockZ() < minZ + width;
    }

    // RED safe zone: 75 x 75 blocks around the world spawn.
    private boolean isInSpawnProtection(Location location) {
        int redWidth = Math.max(1, getConfig().getInt("spawn-red-zone-width", 50));
        return isWithinSpawnSquare(location, World.Environment.NORMAL, redWidth);
    }

    // GREEN PvP ring: begins immediately outside RED and extends 75 blocks outward on every side.
    private boolean isInGreenZone(Location location) {
        int redWidth = Math.max(1, getConfig().getInt("spawn-red-zone-width", 50));
        int greenBuffer = Math.max(0, getConfig().getInt("spawn-green-zone-buffer", 75));
        return isWithinSpawnSquare(location, World.Environment.NORMAL, redWidth + greenBuffer * 2)
            && !isInSpawnProtection(location);
    }

    // Keep a 20 x 20 build-protected square around the Nether world spawn.
    private boolean isInNetherBuildProtection(Location location) {
        return isWithinSpawnSquare(location, World.Environment.NETHER,
            Math.max(1, getConfig().getInt("spawn-red-zone-width", 50)));
    }

    private void clearPreviousZoneOutlineBlocks() {
        List<String> previous = getConfig().getStringList("zones.generated-outline-blocks");
        for (String entry : previous) {
            String[] parts = entry.split(";");
            if (parts.length != 5) continue;
            World world = Bukkit.getWorld(parts[0]);
            if (world == null) continue;
            try {
                int x = Integer.parseInt(parts[1]);
                int y = Integer.parseInt(parts[2]);
                int z = Integer.parseInt(parts[3]);
                Material expected = Material.valueOf(parts[4]);
                var block = world.getBlockAt(x, y, z);
                // Only remove blocks that are still the concrete placed by this feature.
                if (block.getType() == expected) block.setType(Material.AIR, false);
            } catch (IllegalArgumentException ignored) { }
        }
        getConfig().set("zones.generated-outline-blocks", null);
    }

    private void placeZoneOutlineBlock(World world, int x, int y, int z, Material material, Set<String> placed) {
        var block = world.getBlockAt(x, y, z);
        block.setType(material, false);
        placed.add(world.getName() + ";" + x + ";" + y + ";" + z + ";" + material.name());
    }

    private void drawConcreteSquare(World world, int minX, int minZ, int width, int y,
                                    Material material, Set<String> placed) {
        if (width <= 0) return;
        int maxX = minX + width - 1;
        int maxZ = minZ + width - 1;
        for (int x = minX; x <= maxX; x++) {
            placeZoneOutlineBlock(world, x, y, minZ, material, placed);
            placeZoneOutlineBlock(world, x, y, maxZ, material, placed);
        }
        for (int z = minZ + 1; z < maxZ; z++) {
            placeZoneOutlineBlock(world, minX, y, z, material, placed);
            placeZoneOutlineBlock(world, maxX, y, z, material, placed);
        }
    }

    private void drawZoneOutlines() {
        int redWidth = Math.max(1, getConfig().getInt("spawn-red-zone-width", 50));
        int greenBuffer = Math.max(0, getConfig().getInt("spawn-green-zone-buffer", 100));
        clearPreviousZoneOutlineBlocks();
        Set<String> placed = new HashSet<>();
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() != World.Environment.NORMAL) continue;
            Location spawn = world.getSpawnLocation();
            int y = spawn.getBlockY() - 1; // Concrete replaces the ground surface directly beneath spawn height.
            int redMinX = spawn.getBlockX() - redWidth / 2;
            int redMinZ = spawn.getBlockZ() - redWidth / 2;
            drawConcreteSquare(world, redMinX, redMinZ, redWidth, y, Material.RED_CONCRETE, placed);

            int outerWidth = redWidth + greenBuffer * 2;
            int greenMinX = spawn.getBlockX() - outerWidth / 2;
            int greenMinZ = spawn.getBlockZ() - outerWidth / 2;
            drawConcreteSquare(world, greenMinX, greenMinZ, outerWidth, y, Material.GREEN_CONCRETE, placed);
        }
        getConfig().set("zones.generated-outline-blocks", new ArrayList<>(placed));
        saveConfig();
    }

    private boolean isInBuildProtection(Location location) {
        return isInSpawnProtection(location) || isInNetherBuildProtection(location);
    }

    private boolean isInPlacementProtection(Location location) {
        return isInBuildProtection(location) || isInGreenZone(location);
    }

    private void denySpawnAction(Player player) {
        player.sendMessage(Component.text("You cannot do that inside the red safe zone.",
            net.kyori.adventure.text.format.NamedTextColor.RED));
    }

    @EventHandler
    public void onSpawnBlockBreak(BlockBreakEvent event) {
        if (!event.getPlayer().isOp() && isInPlacementProtection(event.getBlock().getLocation())) {
            event.setCancelled(true);
            denySpawnAction(event.getPlayer());
        }
    }

    @EventHandler
    public void onSpawnBlockPlace(BlockPlaceEvent event) {
        if (!event.getPlayer().isOp() && isInPlacementProtection(event.getBlock().getLocation())) {
            event.setCancelled(true);
            denySpawnAction(event.getPlayer());
        }
    }

    @EventHandler
    public void onSpawnBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!event.getPlayer().isOp() && isInPlacementProtection(event.getBlock().getRelative(event.getBlockFace()).getLocation())) {
            event.setCancelled(true);
            denySpawnAction(event.getPlayer());
        }
    }

    @EventHandler
    public void onSpawnBucketFill(PlayerBucketFillEvent event) {
        if (!event.getPlayer().isOp() && isInPlacementProtection(event.getBlock().getLocation())) {
            event.setCancelled(true);
            denySpawnAction(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawnInteract(PlayerInteractEvent event) {
        if (!event.getPlayer().isOp() && (isInSpawnProtection(event.getPlayer().getLocation())
                || (event.getClickedBlock() != null && (isInSpawnProtection(event.getClickedBlock().getLocation())
                || isInGreenZone(event.getClickedBlock().getLocation()))))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawnEntityInteract(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        if (!event.getPlayer().isOp() && (isInSpawnProtection(event.getPlayer().getLocation())
                || isInSpawnProtection(event.getRightClicked().getLocation()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSpawnEntityExplosion(EntityExplodeEvent event) {
        // Filter affected blocks individually so TNT cannot damage protected blocks,
        // even when the TNT itself explodes outside the protected radius.
        event.blockList().removeIf(block -> isInPlacementProtection(block.getLocation()));
    }

    @EventHandler
    public void onSpawnBlockExplosion(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> isInBuildProtection(block.getLocation()));
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player damaged && spawnTeleportTasks.containsKey(damaged.getUniqueId())) {
            cancelSpawnTeleport(damaged, "Spawn teleport cancelled because you took damage.");
        }
        if (event.getEntity() instanceof Player player && isProtected(player)) event.setCancelled(true);
    }

    private Player attackerFrom(Entity entity) {
        if (entity instanceof Player p) return p;
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player p) return p;
        return null;
    }

    private boolean isInCombat(Player p) {
        Long until = combatUntil.get(p.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    private boolean isElytra(ItemStack i) {
        return i != null && i.getType() == Material.ELYTRA;
    }

    // Prevent equipping Elytras and using firework rockets while combat-tagged.
    @EventHandler(ignoreCancelled = true)
    public void onCombatElytraFireworkUse(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        if (item == null) return;
        if (item.getType() != Material.ELYTRA && item.getType() != Material.FIREWORK_ROCKET) return;
        if (!isInCombat(e.getPlayer())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("You cannot use elytra or fireworks while in combat.");
    }

    // Prevent boosting with a firework while already gliding.
    @EventHandler(ignoreCancelled = true)
    public void onCombatElytraBoost(com.destroystokyo.paper.event.player.PlayerElytraBoostEvent e) {
        if (isInCombat(e.getPlayer())) e.setCancelled(true);
    }

    // Prevent Elytra equipping through inventory actions.
    @EventHandler(ignoreCancelled = true)
    public void onCombatElytraEquip(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !isInCombat(p)) return;

        boolean intoChestSlot = e.getClickedInventory() == p.getInventory() && e.getSlot() == 38;
        boolean block = false;

        if (intoChestSlot && isElytra(e.getCursor())) block = true;
        if (intoChestSlot && e.getClick() == ClickType.NUMBER_KEY
                && isElytra(p.getInventory().getItem(e.getHotbarButton()))) block = true;
        if (e.isShiftClick() && e.getClickedInventory() == p.getInventory()
                && e.getView().getTopInventory().getType() == InventoryType.CRAFTING
                && isElytra(e.getCurrentItem())) block = true;

        if (block) {
            e.setCancelled(true);
            p.sendMessage("You cannot equip an elytra while in combat.");
        }
    }

    // Combat-tagged players cannot cross into the red spawn safe zone.
    @EventHandler(ignoreCancelled = true)
    public void onCombatEnterRedZone(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) return;
        if (!isInCombat(event.getPlayer())) return;
        if (!isInSpawnProtection(event.getFrom()) && isInSpawnProtection(event.getTo())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("You cannot enter the red zone while in combat.", net.kyori.adventure.text.format.NamedTextColor.RED));
        }
    }

    private void tagCombat(Player player) {
        long now = System.currentTimeMillis();
        Long previousExpiry = combatUntil.get(player.getUniqueId());
        boolean newlyTagged = previousExpiry == null || previousExpiry <= now;
        combatUntil.put(player.getUniqueId(), now + 30_000L);
        // Keep the live combat timer in the actionbar; no oversized tag notification.
    }

    @EventHandler
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Player spawnVictim = event.getEntity() instanceof Player p ? p : null;
        Player spawnAttacker = attackerFrom(event.getDamager());
        if ((spawnVictim != null && isInSpawnProtection(spawnVictim.getLocation()))
                || (spawnAttacker != null && isInSpawnProtection(spawnAttacker.getLocation()))) {
            event.setCancelled(true);
            if (spawnAttacker != null) denySpawnAction(spawnAttacker);
            return;
        }
        if (event.getEntity() instanceof Player victim && isProtected(victim)) {
            event.setCancelled(true);
            return;
        }
        Player attacker = attackerFrom(event.getDamager());
        if (attacker != null && event.getEntity() instanceof Player victim && attacker != victim) {
            if (isProtected(attacker)) {
                event.setCancelled(true);
                attacker.sendMessage(Component.text("You cannot attack players while your protection is active."));
                return;
            }
            if (!isProtected(victim) && !areCombatFriends(attacker, victim)) {
                tagCombat(attacker);
                tagCombat(victim);
            }
        }
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Component tag = tags.get(id);
        String chatRaw = rawChatColors.get(id);
        String rank = displayedRank(event.getPlayer());
        String rankMarkup = rank == null ? null : rankTag(rank);
        if (tag != null || chatRaw != null || rankMarkup != null) {
            Component chatName = Component.text(event.getPlayer().getName());
            event.renderer((source, sourceDisplayName, message, viewer) -> {
                Component line = Component.empty();
                if (rankMarkup != null) line = line.append(mini.deserialize(rankMarkup)).append(Component.space());
                if (tag != null) line = line.append(tag).append(Component.space());
                Component chatMessage = message;
                if (chatRaw != null) {
                    String plainMessage = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(message);
                    chatMessage = mini.deserialize(chatRaw.replace("PlayerName", plainMessage));
                }
                return line.append(chatName).append(Component.text(": ")).append(chatMessage);
            });
        }
    }

    private boolean requireOp(CommandSender sender) {
        if (sender.isOp()) return true;
        sender.sendMessage(Component.text("Only operators can use this command."));
        return false;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase()) {
            case "tags", "namecolors", "chatcolors" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only players can open this menu.");
                    return true;
                }
                String shop = command.getName().equalsIgnoreCase("tags") ? "tags"
                    : command.getName().equalsIgnoreCase("namecolors") ? "namecolors" : "chatcolors";
                openCosmeticMenu(player, shop);
                return true;
            }
            case "coreroll" -> {
                if (!requireOp(sender)) return true;
                if (coreRollEntryUntil > System.currentTimeMillis()) {
                    sender.sendMessage(Component.text("A CORE ROLL event is already accepting entries."));
                    return true;
                }
                coreRollEntered.clear();
                coreRollAnimating.clear();
                coreRollPending.clear();
                coreRollClaimUntil.clear();
                coreRollEntryUntil = System.currentTimeMillis() + 10_000L;
                for (Player online : Bukkit.getOnlinePlayers()) {
                    online.sendMessage(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>✦ CORE ROLL ✦</bold></gradient> <white>Type <yellow><bold>W</bold></yellow> in chat within 10 seconds to enter!</white>"));
                    online.playSound(online.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.2f);
                }
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    coreRollEntryUntil = 0L;
                    for (UUID id : Set.copyOf(coreRollEntered)) {
                        Player participant = Bukkit.getPlayer(id);
                        if (participant != null && participant.isOnline()) beginCoreRollAnimation(participant);
                    }
                    Bukkit.broadcast(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>CORE ROLL</bold></gradient> <gray>Entry closed! Rolling rewards for " + coreRollEntered.size() + " players.</gray>"));
                }, 200L);
                return true;
            }
            case "announcement" -> {
                if (!requireOp(sender)) return true;
                if (args.length < 2 || !args[0].equalsIgnoreCase("send")) {
                    sender.sendMessage(Component.text("Usage: /announcement send <message>"));
                    return true;
                }
                String message = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
                if (message.isEmpty()) {
                    sender.sendMessage(Component.text("Enter an announcement message."));
                    return true;
                }
                if (message.length() > 256) {
                    sender.sendMessage(Component.text("Announcement must be 256 characters or fewer."));
                    return true;
                }
                Component announcement = mini.deserialize(message);
                net.kyori.adventure.title.Title title = net.kyori.adventure.title.Title.title(
                    Component.text("ANNOUNCEMENT", net.kyori.adventure.text.format.NamedTextColor.GOLD,
                        net.kyori.adventure.text.format.TextDecoration.BOLD),
                    announcement,
                    net.kyori.adventure.title.Title.Times.times(
                        java.time.Duration.ofMillis(500),
                        java.time.Duration.ofSeconds(5),
                        java.time.Duration.ofMillis(1000)
                    )
                );
                for (Player online : Bukkit.getOnlinePlayers()) {
                    online.showTitle(title);
                    online.playSound(online.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.0f);
                }
                sender.sendMessage(Component.text("Announcement displayed to " + Bukkit.getOnlinePlayers().size() + " player(s)."));
                return true;
            }
            case "kick" -> {
                if (sender instanceof Player actor && !canKick(actor)) {
                    sender.sendMessage(Component.text("You need MODERATOR or a higher staff rank to use this command."));
                    return true;
                }
                if (args.length < 1) {
                    sender.sendMessage(Component.text("Usage: /kick <player> [reason]"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    sender.sendMessage(Component.text("That player is not online."));
                    return true;
                }
                if (sender instanceof Player actor) {
                    if (actor.equals(target)) {
                        sender.sendMessage(Component.text("You cannot kick yourself."));
                        return true;
                    }
                    int actorLevel = staffLevel(actor.getUniqueId());
                    int targetLevel = staffLevel(target.getUniqueId());
                    if (targetLevel >= 0 && (actorLevel < 0 || actorLevel >= targetLevel)) {
                        sender.sendMessage(Component.text("You cannot kick a staff member with an equal or higher rank."));
                        return true;
                    }
                }
                String reason = args.length > 1
                    ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length))
                    : "Kicked by a staff member";
                target.kick(mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient></bold>\n<white>You have been kicked.\nReason: " + reason + "</white>"));
                sender.sendMessage(Component.text("KICKED • " + target.getName() + " • " + reason,
                    net.kyori.adventure.text.format.NamedTextColor.GREEN));
                return true;
            }
            case "tempban" -> {
                if (sender instanceof Player actor && !canTempBan(actor)) {
                    sender.sendMessage(Component.text("You need SR MOD or a higher staff rank to use this command."));
                    return true;
                }
                if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
                    var banList = Bukkit.getBanList(org.bukkit.BanList.Type.NAME);
                    long now = System.currentTimeMillis();
                    List<org.bukkit.BanEntry> entries = new ArrayList<>(banList.getBanEntries());
                    entries.removeIf(entry -> entry.getExpiration() != null && entry.getExpiration().getTime() <= now);
                    sender.sendMessage(Component.text("ACTIVE TEMPBANS (" + entries.size() + ")", net.kyori.adventure.text.format.NamedTextColor.GOLD));
                    if (entries.isEmpty()) sender.sendMessage(Component.text("No active bans."));
                    for (org.bukkit.BanEntry entry : entries) {
                        String expiry = entry.getExpiration() == null ? "Permanent" : formatRemaining(entry.getExpiration().getTime() - now);
                        sender.sendMessage(Component.text(entry.getTarget() + " • " + expiry + " • "
                            + (entry.getReason() == null ? "No reason provided" : entry.getReason())));
                    }
                    return true;
                }
                if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
                    String targetName = args[1];
                    var banList = Bukkit.getBanList(org.bukkit.BanList.Type.NAME);
                    if (banList.getBanEntry(targetName) == null) {
                        sender.sendMessage(Component.text(targetName + " is not currently banned."));
                        return true;
                    }
                    banList.pardon(targetName);
                    sender.sendMessage(Component.text("TEMPBAN REMOVED • " + targetName, net.kyori.adventure.text.format.NamedTextColor.GREEN));
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /tempban <player> <time> <reason>"));
                    sender.sendMessage(Component.text("Also: /tempban list OR /tempban remove <player>"));
                    sender.sendMessage(Component.text("Time examples: 30m, 2h, 7d, 1w, perm."));
                    return true;
                }
                String targetName = args[0];
                if (sender instanceof Player actor) {
                    if (actor.getName().equalsIgnoreCase(targetName)) {
                        sender.sendMessage(Component.text("You cannot tempban yourself."));
                        return true;
                    }
                    Player onlineTarget = Bukkit.getPlayerExact(targetName);
                    UUID targetId = onlineTarget != null ? onlineTarget.getUniqueId() : Bukkit.getOfflinePlayer(targetName).getUniqueId();
                    int actorLevel = staffLevel(actor.getUniqueId());
                    int targetLevel = staffLevel(targetId);
                    if (targetLevel >= 0 && (actorLevel < 0 || actorLevel >= targetLevel)) {
                        sender.sendMessage(Component.text("You cannot ban a staff member with an equal or higher rank."));
                        return true;
                    }
                }
                java.time.Duration duration = parseBanDuration(args[1]);
                if (duration == null) {
                    sender.sendMessage(Component.text("Invalid time. Use 30m, 2h, 7d, 1w, or perm."));
                    return true;
                }
                String reason = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length)).trim();
                if (reason.isEmpty()) {
                    sender.sendMessage(Component.text("A ban reason is required."));
                    return true;
                }
                java.util.Date expires = duration.isZero() ? null : java.util.Date.from(java.time.Instant.now().plus(duration));
                Bukkit.getBanList(org.bukkit.BanList.Type.NAME).addBan(targetName, reason, expires, sender.getName());
                Player onlineTarget = Bukkit.getPlayerExact(targetName);
                if (onlineTarget != null) onlineTarget.kick(mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient></bold>\n<white>You are banned. Reason: " + reason + "</white>"));
                sender.sendMessage(Component.text("TEMPBAN APPLIED • " + targetName + " • "
                    + (duration.isZero() ? "Permanent" : args[1]) + " • " + reason, net.kyori.adventure.text.format.NamedTextColor.GREEN));
                return true;
            }
            case "timeout" -> {
                if (sender instanceof Player actor && !canMute(actor)) {
                    sender.sendMessage(Component.text("You need JR MOD or a higher staff rank to use this command."));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /timeout <player> <duration> [reason]"));
                    sender.sendMessage(Component.text("Durations: 30s, 10m, 2h, 1d (maximum 30d)."));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player must be online to start a timeout."));
                    return true;
                }
                if (sender instanceof Player actor) {
                    if (actor.equals(target)) {
                        sender.sendMessage(Component.text("You cannot timeout yourself."));
                        return true;
                    }
                    int actorLevel = staffLevel(actor.getUniqueId());
                    int targetLevel = staffLevel(target.getUniqueId());
                    if (targetLevel >= 0 && (actorLevel < 0 || actorLevel >= targetLevel)) {
                        sender.sendMessage(Component.text("You cannot timeout a staff member with an equal or higher rank."));
                        return true;
                    }
                }
                java.time.Duration duration = parseBanDuration(args[1]);
                if (duration == null || duration.isZero() || duration.compareTo(java.time.Duration.ofDays(30)) > 0) {
                    sender.sendMessage(Component.text("Invalid duration. Use 30s, 10m, 2h or 1d (maximum 30d)."));
                    return true;
                }
                String reason = args.length > 2 ? String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length)) : "No reason provided";
                long expiry = System.currentTimeMillis() + duration.toMillis();
                timedOutUntil.put(target.getUniqueId(), expiry);
                timeoutReasons.put(target.getUniqueId(), reason);
                saveTimeoutData();
                target.sendMessage(Component.text("CHAT TIMEOUT • " + args[1] + " • " + reason, net.kyori.adventure.text.format.NamedTextColor.RED));
                sender.sendMessage(Component.text("TIMEOUT APPLIED", net.kyori.adventure.text.format.NamedTextColor.GREEN)
                    .append(Component.text(" • " + target.getName() + " • " + args[1] + " • " + reason)));
                return true;
            }
            case "untimeout" -> {
                if (sender instanceof Player actor && !canMute(actor)) {
                    sender.sendMessage(Component.text("You need JR MOD or a higher staff rank to use this command."));
                    return true;
                }
                if (args.length != 1) {
                    sender.sendMessage(Component.text("Usage: /untimeout <player>"));
                    return true;
                }
                org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
                UUID targetId = target.getUniqueId();
                if (timedOutUntil.remove(targetId) == null) {
                    sender.sendMessage(Component.text(args[0] + " does not have an active timeout."));
                    return true;
                }
                timeoutReasons.remove(targetId);
                saveTimeoutData();
                if (target.isOnline()) target.getPlayer().sendMessage(Component.text("Your chat timeout has been removed.", net.kyori.adventure.text.format.NamedTextColor.GREEN));
                sender.sendMessage(Component.text("TIMEOUT REMOVED • " + args[0], net.kyori.adventure.text.format.NamedTextColor.GREEN));
                return true;
            }
            case "timeoutlist" -> {
                if (sender instanceof Player actor && !canMute(actor)) {
                    sender.sendMessage(Component.text("You need JR MOD or a higher staff rank to use this command."));
                    return true;
                }
                long now = System.currentTimeMillis();
                timedOutUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
                timeoutReasons.keySet().retainAll(timedOutUntil.keySet());
                saveTimeoutData();
                sender.sendMessage(Component.text("ACTIVE CHAT TIMEOUTS (" + timedOutUntil.size() + ")", net.kyori.adventure.text.format.NamedTextColor.GOLD));
                if (timedOutUntil.isEmpty()) sender.sendMessage(Component.text("No players are currently timed out."));
                for (Map.Entry<UUID, Long> entry : timedOutUntil.entrySet()) {
                    String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
                    long seconds = Math.max(1L, (entry.getValue() - now + 999L) / 1000L);
                    sender.sendMessage(Component.text((name == null ? entry.getKey().toString() : name)
                        + " • " + formatRemaining(entry.getValue() - now) + " • "
                        + timeoutReasons.getOrDefault(entry.getKey(), "No reason provided")));
                }
                return true;
            }
            case "rank" -> {
                if (args.length == 0 || args[0].equalsIgnoreCase("choose")) {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(Component.text("Only players can choose their rank."));
                        return true;
                    }
                    if (args.length == 1) { openRankMenu(player); return true; }
                    if (args.length == 2) {
                        String rank = normalizeRank(args[1]);
                        if (rank == null || !(PLAYER_RANKS.contains(rank) || STAFF_RANKS.contains(rank))
                                || !ownedRanks.getOrDefault(player.getUniqueId(), Set.of()).contains(rank)) {
                            player.sendMessage(Component.text("You do not own that rank."));
                            return true;
                        }
                        selectedRanks.put(player.getUniqueId(), rank);
                        applySelectedRank(player);
                        saveRanks(player.getUniqueId());
                        player.sendMessage(Component.text("Selected rank: " + rank));
                        return true;
                    }
                    sender.sendMessage(Component.text("Usage: /rank choose [player-rank]"));
                    return true;
                }
                if (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("remove")) {
                    if (sender instanceof Player actor && !hasStaffLevel(actor, "MANAGEMENT")) {
                        sender.sendMessage(Component.text("You need MANAGEMENT or a higher staff rank to manage ranks."));
                        return true;
                    }
                    if (args.length != 3) {
                        sender.sendMessage(Component.text("Usage: /rank give <player> <rank> OR /rank remove <player> <rank>"));
                        return true;
                    }
                    String rank = normalizeRank(args[2]);
                    if (rank == null) {
                        sender.sendMessage(Component.text("Player ranks: BOOSTER, VIP, BOOSTER+, VIP+, CORE, MEDIA, CREATOR."));
                        sender.sendMessage(Component.text("Staff ranks: OWNER, CO OWNER, HEAD MANAGEMENT, MANAGEMENT, DEVELOPER, SR ADMIN, ADMIN, MODERATOR, JR MOD."));
                        return true;
                    }
                    org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                    UUID id = target.getUniqueId();
                    Set<String> ranks = ownedRanks.computeIfAbsent(id, ignored -> new HashSet<>());
                    boolean giving = args[0].equalsIgnoreCase("give");
                    if (giving) {
                        // Players may own multiple player ranks and one or more staff ranks.
                        // Staff permissions still use the highest staff rank in STAFF_RANKS.
                        ranks.add(rank);
                    }
                    if (!giving && !ranks.remove(rank)) {
                        sender.sendMessage(Component.text(args[1] + " does not have " + rank + "."));
                        return true;
                    }
                    // If the active display rank is removed, clear it so the display
                    // falls back to the highest owned staff rank, or no rank.
                    if (!giving && rank.equals(selectedRanks.get(id))) {
                        selectedRanks.remove(id);
                    }
                    saveRanks(id);
                    if (target.isOnline()) updatePlayerTabName(target.getPlayer());
                    String action = giving ? "GAVE" : "REMOVED";
                    sender.sendMessage(Component.text(action + " RANK • " + args[1] + " • " + rank, net.kyori.adventure.text.format.NamedTextColor.GREEN));
                    if (target.isOnline()) target.getPlayer().sendMessage(Component.text(giving
                        ? "You received the " + rank + " rank." : "Your " + rank + " rank was removed."));
                    return true;
                }
                if (args[0].equalsIgnoreCase("list")) {
                    UUID targetId;
                    String targetName;
                    if (args.length == 1) {
                        if (!(sender instanceof Player self)) {
                            sender.sendMessage(Component.text("Console: /rank list <player> or /rank list all"));
                            return true;
                        }
                        targetId = self.getUniqueId();
                        targetName = self.getName();
                    } else if (args.length == 2 && args[1].equalsIgnoreCase("all")) {
                        if (sender instanceof Player actor && !hasStaffLevel(actor, "MANAGEMENT")) {
                            sender.sendMessage(Component.text("You need MANAGEMENT or higher to list everyone."));
                            return true;
                        }
                        sender.sendMessage(Component.text("=== ALL PLAYER RANKS ===", net.kyori.adventure.text.format.NamedTextColor.GOLD));
                        List<Map.Entry<UUID, Set<String>>> entries = ownedRanks.entrySet().stream()
                            .filter(e -> !e.getValue().isEmpty())
                            .sorted(java.util.Comparator.comparing(e -> {
                                String n = Bukkit.getOfflinePlayer(e.getKey()).getName();
                                return n == null ? e.getKey().toString() : n.toLowerCase(java.util.Locale.ROOT);
                            })).toList();
                        if (entries.isEmpty()) sender.sendMessage(Component.text("No ranks have been assigned yet."));
                        for (Map.Entry<UUID, Set<String>> entry : entries) {
                            String n = Bukkit.getOfflinePlayer(entry.getKey()).getName();
                            UUID id = entry.getKey();
                            List<String> ordered = new ArrayList<>();
                            for (String rank : PLAYER_RANKS) if (entry.getValue().contains(rank)) ordered.add(rank);
                            for (String rank : STAFF_RANKS) if (entry.getValue().contains(rank)) ordered.add(rank);
                            String active = selectedRanks.get(id);
                            if (active == null || !entry.getValue().contains(active)) {
                                int staffIndex = -1;
                                for (int i = 0; i < STAFF_RANKS.size(); i++) {
                                    if (entry.getValue().contains(STAFF_RANKS.get(i))) {
                                        staffIndex = i;
                                        break;
                                    }
                                }
                                active = staffIndex >= 0 ? STAFF_RANKS.get(staffIndex) : "None";
                            }
                            sender.sendMessage(Component.text((n == null ? id.toString() : n) + ": "
                                + String.join(", ", ordered) + " | Displaying: " + active));
                        }
                        return true;
                    } else if (args.length == 2) {
                        if (sender instanceof Player actor && !args[1].equalsIgnoreCase(actor.getName())
                                && !hasStaffLevel(actor, "MANAGEMENT")) {
                            sender.sendMessage(Component.text("You can only view your own ranks."));
                            return true;
                        }
                        org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                        targetId = target.getUniqueId();
                        targetName = target.getName() == null ? args[1] : target.getName();
                    } else {
                        sender.sendMessage(Component.text("Usage: /rank list [player|all]"));
                        return true;
                    }
                    Set<String> ranks = ownedRanks.getOrDefault(targetId, Set.of());
                    sender.sendMessage(Component.text("=== RANKS: " + targetName + " ===", net.kyori.adventure.text.format.NamedTextColor.GOLD));
                    List<String> ordered = new ArrayList<>();
                    for (String rank : PLAYER_RANKS) if (ranks.contains(rank)) ordered.add(rank);
                    for (String rank : STAFF_RANKS) if (ranks.contains(rank)) ordered.add(rank);
                    sender.sendMessage(Component.text("Owned: " + (ordered.isEmpty() ? "None" : String.join(", ", ordered))));
                    String selected = selectedRanks.get(targetId);
                    if (selected != null && ranks.contains(selected)) {
                        sender.sendMessage(Component.text("Displaying: " + selected));
                    } else {
                        int staffIndex = -1;
                        for (int i = 0; i < STAFF_RANKS.size(); i++) if (ranks.contains(STAFF_RANKS.get(i))) { staffIndex = i; break; }
                        sender.sendMessage(Component.text("Displaying: " + (staffIndex >= 0 ? STAFF_RANKS.get(staffIndex) + " (highest staff rank)" : "None")));
                    }
                    return true;
                }
                sender.sendMessage(Component.text("Usage: /rank give <player> <rank> | /rank remove <player> <rank> | /rank choose | /rank list [player|all]"));
                return true;
            }
            case "zones" -> {
                if (args.length == 0 || args[0].equalsIgnoreCase("info")) {
                    sender.sendMessage(mini.deserialize("<bold><gradient:#FF3030:#FF7777>RED ZONE</gradient></bold> <white>20 x 20 - no PvP or interactions.</white>"));
                    sender.sendMessage(mini.deserialize("<bold><gradient:#22C55E:#86EFAC>GREEN ZONE</gradient></bold> <white>75 blocks outward - PvP allowed, building disabled.</white>"));
                    sender.sendMessage(Component.text("Outside both zones: normal survival."));
                    sender.sendMessage(Component.text("Boundary particles are always visible."));
                    sender.sendMessage(Component.text("Staff commands: /zones setspawn, /zones outline, /zones reload"));
                    return true;
                }
                if (!(sender.isOp() || (sender instanceof Player p && hasStaffRank(p)))) {
                    sender.sendMessage(Component.text("You need a staff rank to edit zones.", net.kyori.adventure.text.format.NamedTextColor.RED));
                    return true;
                }
                switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
                    case "setspawn" -> {
                        if (!(sender instanceof Player player)) {
                            sender.sendMessage(Component.text("Only players can set the zone centre."));
                            return true;
                        }
                        if (player.getWorld().getEnvironment() != World.Environment.NORMAL) {
                            player.sendMessage(Component.text("Set the zone centre from the Overworld, not the Nether or End.",
                                net.kyori.adventure.text.format.NamedTextColor.RED));
                            return true;
                        }
                        Location at = player.getLocation();
                        player.getWorld().setSpawnLocation(at.getBlockX(), at.getBlockY(), at.getBlockZ());
                        player.sendMessage(Component.text("Overworld spawn and zone centre set to your current block. Red and green outlines will update."));
                        drawZoneOutlines();
                    }
                    case "outline", "show" -> {
                        drawZoneOutlines();
                        sender.sendMessage(Component.text("Red and green zone outlines refreshed. They remain visible automatically."));
                    }
                    case "reload" -> {
                        reloadConfig();
                        sender.sendMessage(Component.text("Zone settings reloaded."));
                    }
                    default -> sender.sendMessage(Component.text("Usage: /zones [info|setspawn|outline|reload]"));
                }
                return true;
            }
            case "tutorial", "tutoral" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can open the tutorial."));
                    return true;
                }
                openTutorial(player);
                return true;
            }
            case "kits" -> {
                if (args.length > 0 && args[0].equalsIgnoreCase("edit")) {
                    if (!requireOp(sender)) return true;
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(Component.text("Only players can edit kits."));
                        return true;
                    }
                    openKitEditorSelect(player);
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can open the kits menu."));
                    return true;
                }
                openKitsMenu(player);
                return true;
            }
            case "craft" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can use /craft."));
                    return true;
                }
                if (craftTier(player.getUniqueId()) == 0) {
                    player.sendMessage(Component.text("You need VIP, VIP+, MVP, BOOSTER, BOOSTER+, or CORE to use /craft.",
                        net.kyori.adventure.text.format.NamedTextColor.RED));
                    return true;
                }
                openCraftMenu(player);
                return true;
            }
            case "addplayers" -> {
                if (!requireOp(sender)) return true;
                if (simulatedPlayersEnabled) {
                    sender.sendMessage(Component.text("Simulated activity display is already running."));
                    return true;
                }
                startSimulatedPlayers();
                sender.sendMessage(Component.text("Simulated activity display started. Names rotate every 3 hours."));
                return true;
            }
            case "removeplayers" -> {
                if (!requireOp(sender)) return true;
                if (!simulatedPlayersEnabled && simulatedPlayerNames.isEmpty()) {
                    sender.sendMessage(Component.text("Simulated activity display is already stopped."));
                    return true;
                }
                stopSimulatedPlayers();
                sender.sendMessage(Component.text("Simulated activity display stopped and cleared. Use /addplayers to restart it."));
                return true;
            }
            case "discord" -> {
                sender.sendMessage(mini.deserialize("<bold><gradient:#FFF200:#FFD000:#F4B400>CORE</gradient> <gradient:#42E8FF:#00B7FF:#1677FF>SMP</gradient> Discord:</bold> <click:open_url:'https://discord.gg/znxwKpH2S9'><underlined><aqua>CLICK TO JOIN</aqua></underlined></click>"));
                return true;
            }
            case "spawn" -> {
                if (!requireOp(sender)) return true;
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can use /spawn."));
                    return true;
                }
                player.teleport(player.getWorld().getSpawnLocation());
                player.sendMessage(Component.text("Teleported to spawn."));
                return true;
            }
            case "protection" -> {
                if (args.length == 1 && args[0].equalsIgnoreCase("clear")) {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(Component.text("Only players can clear their own protection."));
                        return true;
                    }
                    if (protectedUntil.remove(player.getUniqueId()) != null) {
                        saveProtectionData();
                        player.sendMessage(Component.text("Your protection has been removed."));
                    } else player.sendMessage(Component.text("You do not have active protection."));
                    return true;
                }
                if (!requireOp(sender)) return true;
                if (args.length < 2 || args.length > 3) {
                    sender.sendMessage(Component.text("Usage: /protection give <player> [duration] OR /protection remove <player>"));
                    return true;
                }
                String action = args[0].toLowerCase(java.util.Locale.ROOT);
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player '" + args[1] + "' is not online."));
                    return true;
                }
                if (action.equals("give")) {
                    java.time.Duration duration = parseBanDuration(args.length == 3 ? args[2] : "5m");
                    if (duration == null || duration.isZero()) {
                        sender.sendMessage(Component.text("Use a positive duration such as 5m, 30m, 2h, or 1d."));
                        return true;
                    }
                    long expiry = System.currentTimeMillis() + duration.toMillis();
                    protectedUntil.put(target.getUniqueId(), expiry);
                    saveProtectionData();
                    sender.sendMessage(Component.text("Gave " + target.getName() + " protection for " + (args.length == 3 ? args[2] : "5m") + "."));
                    target.sendMessage(Component.text("You have been given temporary protection."));
                    return true;
                }
                if (action.equals("remove")) {
                    if (protectedUntil.remove(target.getUniqueId()) != null) {
                        saveProtectionData();
                        sender.sendMessage(Component.text("Removed " + target.getName() + "'s protection."));
                        target.sendMessage(Component.text("Your protection has been removed."));
                    } else sender.sendMessage(Component.text(target.getName() + " does not have active protection."));
                    return true;
                }
                sender.sendMessage(Component.text("Use /protection give <player> [duration] or /protection remove <player>."));
                return true;
            }
            case "igncolor" -> {
                if (!requireOp(sender)) return true;
                if (args.length == 2 && args[1].equalsIgnoreCase("clear")) {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target == null) { sender.sendMessage(Component.text("That player must be online.")); return true; }
                    rawIgnColors.remove(target.getUniqueId());
                    getConfig().set("ign-colors." + target.getUniqueId(), null);
                    applyIgnColor(target);
                    saveConfig();
                    sender.sendMessage(Component.text("Reset " + target.getName() + "'s username color."));
                    return true;
                }
                if (args.length != 5 || !args[1].equalsIgnoreCase("fade3")) { sender.sendMessage(Component.text("Usage: /igncolor <player> fade3 <color1> <color2> <color3>")); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { sender.sendMessage(Component.text("Player must be online.")); return true; }
                String c1=color(args[2]), c2=color(args[3]), c3=color(args[4]);
                if (c1==null || c2==null || c3==null) { sender.sendMessage(Component.text("Invalid color. Use red, blue, green, purple, yellow, aqua, pink, orange, white, black, gray.")); return true; }
                String raw="<gradient:"+c1+":"+c2+":"+c3+">"+target.getName()+"</gradient>";
                rawIgnColors.put(target.getUniqueId(), raw);
                getConfig().set("ign-colors."+target.getUniqueId(), raw);
                saveConfig(); applyIgnColor(target);
                sender.sendMessage(Component.text("Updated "+target.getName()+" username gradient."));
                return true;
            }
            case "combatfriend" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can use combat friend commands."));
                    return true;
                }
                if (args.length < 1 || args.length > 2) {
                    player.sendMessage(Component.text("Usage: /combatfriend <add|accept|deny|remove|list> [player]"));
                    return true;
                }
                String action = args[0].toLowerCase(java.util.Locale.ROOT);
                if (action.equals("list")) {
                    if (args.length != 1) {
                        player.sendMessage(Component.text("Usage: /combatfriend list"));
                        return true;
                    }
                    Set<UUID> friends = combatFriends.getOrDefault(player.getUniqueId(), Set.of());
                    if (friends.isEmpty()) {
                        player.sendMessage(Component.text("You have no combat friends."));
                    } else {
                        List<String> names = new ArrayList<>();
                        for (UUID id : friends) {
                            String name = Bukkit.getOfflinePlayer(id).getName();
                            names.add(name == null ? id.toString() : name);
                        }
                        player.sendMessage(Component.text("Combat friends: " + String.join(", ", names)));
                    }
                    return true;
                }
                if (args.length != 2) {
                    player.sendMessage(Component.text("Usage: /combatfriend " + action + " <player>"));
                    return true;
                }
                if (action.equals("add")) {
                    Player target = Bukkit.getPlayerExact(args[1]);
                    if (target == null) {
                        player.sendMessage(Component.text("That player must be online to receive a request."));
                        return true;
                    }
                    if (target.equals(player)) {
                        player.sendMessage(Component.text("You cannot add yourself as a combat friend."));
                        return true;
                    }
                    UUID requesterId = player.getUniqueId();
                    UUID targetId = target.getUniqueId();
                    if (areCombatFriends(player, target)) {
                        player.sendMessage(Component.text("You are already combat friends with " + target.getName() + "."));
                        return true;
                    }
                    if (pendingCombatFriendRequests.getOrDefault(requesterId, Set.of()).contains(targetId)) {
                        player.sendMessage(Component.text(target.getName() + " has already sent you a request. Use /combatfriend accept " + target.getName() + "."));
                        return true;
                    }
                    pendingCombatFriendRequests.computeIfAbsent(targetId, ignored -> new HashSet<>()).add(requesterId);
                    saveCombatFriendData();
                    player.sendMessage(Component.text("Combat friend request sent to " + target.getName() + "."));
                    target.sendMessage(Component.text(player.getName() + " wants to be your combat friend. Use /combatfriend accept " + player.getName() + " or /combatfriend deny " + player.getName() + "."));
                    return true;
                }
                if (action.equals("accept") || action.equals("deny")) {
                    org.bukkit.OfflinePlayer requester = Bukkit.getOfflinePlayer(args[1]);
                    UUID requesterId = requester.getUniqueId();
                    Set<UUID> requests = pendingCombatFriendRequests.get(player.getUniqueId());
                    if (requests == null || !requests.remove(requesterId)) {
                        player.sendMessage(Component.text("You do not have a pending request from " + args[1] + "."));
                        return true;
                    }
                    if (requests.isEmpty()) pendingCombatFriendRequests.remove(player.getUniqueId());
                    if (action.equals("accept")) {
                        combatFriends.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>()).add(requesterId);
                        combatFriends.computeIfAbsent(requesterId, ignored -> new HashSet<>()).add(player.getUniqueId());
                        player.sendMessage(Component.text("You are now combat friends with " + args[1] + "."));
                        Player onlineRequester = Bukkit.getPlayer(requesterId);
                        if (onlineRequester != null) onlineRequester.sendMessage(Component.text(player.getName() + " accepted your combat friend request."));
                    } else {
                        player.sendMessage(Component.text("Denied " + args[1] + "'s combat friend request."));
                        Player onlineRequester = Bukkit.getPlayer(requesterId);
                        if (onlineRequester != null) onlineRequester.sendMessage(Component.text(player.getName() + " denied your combat friend request."));
                    }
                    saveCombatFriendData();
                    return true;
                }
                if (action.equals("remove")) {
                    org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                    UUID targetId = target.getUniqueId();
                    Set<UUID> ownFriends = combatFriends.get(player.getUniqueId());
                    if (ownFriends == null || !ownFriends.remove(targetId)) {
                        player.sendMessage(Component.text(args[1] + " is not on your combat friend list."));
                        return true;
                    }
                    if (ownFriends.isEmpty()) combatFriends.remove(player.getUniqueId());
                    Set<UUID> theirFriends = combatFriends.get(targetId);
                    if (theirFriends != null) {
                        theirFriends.remove(player.getUniqueId());
                        if (theirFriends.isEmpty()) combatFriends.remove(targetId);
                    }
                    saveCombatFriendData();
                    player.sendMessage(Component.text("Removed " + args[1] + " from your combat friends."));
                    Player onlineTarget = Bukkit.getPlayer(targetId);
                    if (onlineTarget != null) onlineTarget.sendMessage(Component.text(player.getName() + " removed you as a combat friend."));
                    return true;
                }
                player.sendMessage(Component.text("Usage: /combatfriend <add|accept|deny|remove|list> [player]"));
                return true;
            }
            case "cheatban" -> {
                if (!requireOp(sender)) return true;
                if (args.length != 2) { sender.sendMessage(Component.text("Usage: /cheatban <player> <duration> (30m, 2h, 7d, perm)")); return true; }
                java.time.Duration duration=parseBanDuration(args[1]);
                if (duration==null) { sender.sendMessage(Component.text("Invalid duration. Use 30m, 2h, 7d, 1w, or perm.")); return true; }
                java.util.Date expires=duration.isZero()?null:java.util.Date.from(java.time.Instant.now().plus(duration));
                Bukkit.getBanList(org.bukkit.BanList.Type.NAME).addBan(args[0], "Cheating", expires, sender.getName());
                Player online=Bukkit.getPlayerExact(args[0]);
                if (online!=null) online.kick(Component.text("You are banned for cheating. Duration: "+args[1]));
                sender.sendMessage(Component.text("Banned "+args[0]+" for "+args[1]+"."));
                return true;
            }
            case "cleartag" -> {
                if (!requireOp(sender)) return true;
                if (args.length != 1) {
                    sender.sendMessage(Component.text("Usage: /cleartag <player>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    sender.sendMessage(Component.text("That player must be online."));
                    return true;
                }
                clearStoredTag(target);
                sender.sendMessage(Component.text("Removed " + target.getName() + "'s tag."));
                return true;
            }
            case "playertag" -> {
                if (!requireOp(sender)) return true;
                if (args.length == 2 && args[0].equalsIgnoreCase("clear")) {
                    Player clearTarget = Bukkit.getPlayerExact(args[1]);
                    if (clearTarget == null) {
                        sender.sendMessage(Component.text("That player must be online."));
                        return true;
                    }
                    clearStoredTag(clearTarget);
                    sender.sendMessage(Component.text("Removed " + clearTarget.getName() + "'s tag."));
                    return true;
                }
                if (args.length != 3 && args.length != 6) {
                    sender.sendMessage(Component.text("Usage: /playertag <player> [OWNER] fade yellow yellow orange"));
                    sender.sendMessage(Component.text("Or: /playertag <player> [OWNER] fade3"));
                    sender.sendMessage(Component.text("Or: /playertag clear <player>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player '" + args[0] + "' is not online. Check spelling and join the server first."));
                    return true;
                }
                String tagText = args[1].toUpperCase();
                if (!tagText.startsWith("[")) tagText = "[" + tagText + "]";
                String c1, c2, c3;
                if (args.length == 3 && args[2].equalsIgnoreCase("fade3")) {
                    c1 = "#00FF00"; c2 = "#FFFFFF"; c3 = "#0000FF";
                } else if (args.length == 6 && args[2].equalsIgnoreCase("fade")) {
                    c1 = color(args[3]); c2 = color(args[4]); c3 = color(args[5]);
                } else {
                    sender.sendMessage(Component.text("Invalid format. Use /playertag " + args[0] + " [OWNER] fade yellow yellow orange"));
                    return true;
                }
                if (c1 == null || c2 == null || c3 == null) {
                    sender.sendMessage(Component.text("Colors: green, white, blue, red, purple, yellow, aqua, pink, orange, black, gray.")); return true;
                }
                String safeTag = tagText.replace("<", "").replace(">", "");
                String raw = "<gradient:" + c1 + ":" + c2 + ":" + c3 + ">" + safeTag + "</gradient>";
                setStoredTag(target, raw);
                sender.sendMessage(Component.text("Set " + target.getName() + "'s tag to " + tagText + "."));
                return true;
            }
            case "invseee", "enderseee" -> {
                if (sender instanceof Player staffViewer && !hasStaffLevel(staffViewer, "MANAGEMENT")) {
                    sender.sendMessage(Component.text("You need MANAGEMENT or a higher staff rank to use this command."));
                    return true;
                }
                if (!(sender instanceof Player viewer)) {
                    sender.sendMessage(Component.text("Only players can use this command."));
                    return true;
                }
                if (args.length != 1) {
                    viewer.sendMessage(Component.text("Usage: /" + label + " <player>"));
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    target = Bukkit.getOnlinePlayers().stream()
                        .filter(p -> p.getName().equalsIgnoreCase(args[0]))
                        .findFirst().orElse(null);
                }
                if (target == null || !target.isOnline()) {
                    viewer.sendMessage(Component.text("That player must be online."));
                    return true;
                }
                if (target.equals(viewer)) {
                    viewer.sendMessage(Component.text("You cannot use this command on yourself."));
                    return true;
                }

                final Player inventoryTarget = target;
                final boolean enderChest = command.getName().equalsIgnoreCase("enderseee");
                // Open on the next server tick and report the real exception to console
                // instead of leaving players with only Bukkit's generic error message.
                Bukkit.getScheduler().runTask(this, () -> {
                    if (!viewer.isOnline() || !inventoryTarget.isOnline()) {
                        if (viewer.isOnline()) viewer.sendMessage(Component.text("The target is no longer online."));
                        return;
                    }
                    try {
                        Inventory inventory = enderChest
                            ? inventoryTarget.getEnderChest()
                            : inventoryTarget.getInventory();
                        viewer.openInventory(inventory);
                    } catch (Exception ex) {
                        getLogger().severe("Failed to open " + (enderChest ? "Ender Chest" : "player inventory")
                            + " for " + viewer.getName() + " viewing " + inventoryTarget.getName());
                        getLogger().log(java.util.logging.Level.SEVERE, "Inventory viewer error", ex);
                        viewer.sendMessage(Component.text("Could not open that inventory. Check the server console."));
                    }
                });
                return true;
            }
            default -> { return false; }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("kick") && (!(sender instanceof Player p) || canKick(p)) && args.length == 1) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase(java.util.Locale.ROOT).startsWith(args[0].toLowerCase(java.util.Locale.ROOT))
                        && (!(sender instanceof Player actor) || (staffLevel(online.getUniqueId()) < 0
                        || staffLevel(actor.getUniqueId()) < staffLevel(online.getUniqueId())))) {
                    suggestions.add(online.getName());
                }
            }
            return suggestions;
        }
        if (command.getName().equalsIgnoreCase("tempban") && (!(sender instanceof Player p) || canTempBan(p))) {
            if (args.length == 1) {
                for (String action : List.of("list", "remove")) {
                    if (action.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) suggestions.add(action);
                }
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (online.getName().toLowerCase(java.util.Locale.ROOT).startsWith(args[0].toLowerCase(java.util.Locale.ROOT))
                            && (!(sender instanceof Player actor) || (staffLevel(online.getUniqueId()) < 0
                            || staffLevel(actor.getUniqueId()) < staffLevel(online.getUniqueId())))) {
                        suggestions.add(online.getName());
                    }
                }
            } else if (args.length == 2 && !args[0].equalsIgnoreCase("list") && !args[0].equalsIgnoreCase("remove")) {
                for (String duration : List.of("30m", "1h", "2h", "6h", "1d", "3d", "7d", "30d", "1w", "perm")) {
                    if (duration.startsWith(args[1].toLowerCase(java.util.Locale.ROOT))) suggestions.add(duration);
                }
            } else if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
                for (org.bukkit.BanEntry<String> entry : Bukkit.getBanList(org.bukkit.BanList.Type.NAME).getBanEntries()) {
                    if (entry.getTarget().toLowerCase(java.util.Locale.ROOT).startsWith(args[1].toLowerCase(java.util.Locale.ROOT)))
                        suggestions.add(entry.getTarget());
                }
            }
            return suggestions;
        }
        if (Set.of("timeout", "untimeout").contains(command.getName().toLowerCase(java.util.Locale.ROOT))
                && sender instanceof Player staff && hasStaffRank(staff) && args.length == 1) {
            int actorLevel = staffLevel(staff.getUniqueId());
            for (Player online : Bukkit.getOnlinePlayers()) {
                int targetLevel = staffLevel(online.getUniqueId());
                boolean canTarget = targetLevel < 0 || (actorLevel >= 0 && actorLevel < targetLevel);
                if (canTarget && online.getName().toLowerCase(java.util.Locale.ROOT)
                        .startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) suggestions.add(online.getName());
            }
            return suggestions;
        }
        if (command.getName().equalsIgnoreCase("timeout") && args.length == 2) {
            for (String duration : List.of("30s", "5m", "10m", "30m", "1h", "2h", "6h", "1d", "3d", "7d", "30d"))
                if (duration.startsWith(args[1].toLowerCase(java.util.Locale.ROOT))) suggestions.add(duration);
            return suggestions;
        }

        if (command.getName().equalsIgnoreCase("zones")) {
            if (args.length == 1) {
                for (String action : List.of("info", "setspawn", "outline", "reload")) {
                    if (action.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) suggestions.add(action);
                }
            }
            return suggestions;
        }
        if (command.getName().equalsIgnoreCase("rank")) {
            if (args.length == 1) {
                List<String> actions = sender instanceof Player p && hasStaffRank(p)
                    ? List.of("give", "remove", "choose", "list") : List.of("choose", "list");
                for (String action : actions) if (action.startsWith(args[0].toLowerCase())) suggestions.add(action);
            } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("remove"))
                    && sender instanceof Player p && hasStaffRank(p)) {
                for (Player online : Bukkit.getOnlinePlayers()) if (online.getName().toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(online.getName());
            } else if (args.length == 2 && args[0].equalsIgnoreCase("list")) {
                if ("all".startsWith(args[1].toLowerCase())) suggestions.add("all");
                for (Player online : Bukkit.getOnlinePlayers())
                    if (online.getName().toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(online.getName());
            } else if ((args.length == 2 && args[0].equalsIgnoreCase("choose"))
                    || (args.length == 3 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("remove")))) {
                List<String> ranks;
                if (args[0].equalsIgnoreCase("choose") && sender instanceof Player player) {
                    Set<String> owned = ownedRanks.getOrDefault(player.getUniqueId(), Set.of());
                    ranks = java.util.stream.Stream.concat(PLAYER_RANKS.stream(), STAFF_RANKS.stream())
                        .filter(owned::contains).toList();
                } else {
                    ranks = java.util.stream.Stream.concat(PLAYER_RANKS.stream(), STAFF_RANKS.stream()).toList();
                }
                for (String rank : ranks) if (rank.toLowerCase().startsWith(args[args.length-1].toLowerCase())) suggestions.add(rank);
            }
            return suggestions;
        }
        if (command.getName().equalsIgnoreCase("announcement")) {
            if (sender.isOp() && args.length == 1 && "send".startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) {
                suggestions.add("send");
            }
            return suggestions;
        }
        if (command.getName().equalsIgnoreCase("combatfriend")) {
            if (args.length == 1) {
                for (String action : List.of("add", "accept", "deny", "remove", "list")) {
                    if (action.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) suggestions.add(action);
                }
            } else if (args.length == 2) {
                String action = args[0].toLowerCase(java.util.Locale.ROOT);
                if (action.equals("add")) {
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        if (online != sender && online.getName().toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(online.getName());
                    }
                } else if ((action.equals("accept") || action.equals("deny")) && sender instanceof Player player) {
                    for (UUID id : pendingCombatFriendRequests.getOrDefault(player.getUniqueId(), Set.of())) {
                        String name = Bukkit.getOfflinePlayer(id).getName();
                        if (name != null && name.toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(name);
                    }
                } else if (action.equals("remove") && sender instanceof Player player) {
                    for (UUID id : combatFriends.getOrDefault(player.getUniqueId(), Set.of())) {
                        String name = Bukkit.getOfflinePlayer(id).getName();
                        if (name != null && name.toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(name);
                    }
                }
            }
            return suggestions;
        }
        if (command.getName().equalsIgnoreCase("playertag")) {
            if (!sender.isOp()) return suggestions;
            if (args.length == 1) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[0].toLowerCase())) suggestions.add(player.getName());
                }
            } else if (args.length == 2) {
                for (String tag : List.of("[OWNER]", "[ADMIN]", "[MOD]", "[HELPER]", "[VIP]", "[MEMBER]")) {
                    if (tag.toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(tag);
                }
            } else if (args.length >= 3 && args.length <= 5) {
                String color = args.length == 3 ? "#FFFF00" : args.length == 4 ? "#FFEA00" : "#FFD700";
                if (color.toLowerCase().startsWith(args[args.length - 1].toLowerCase())) suggestions.add(color);
            }
        } else if (command.getName().equalsIgnoreCase("protection")) {
            if (args.length == 1) {
                List<String> options = sender.isOp() ? List.of("give", "remove", "clear") : List.of("clear");
                for (String option : options) {
                    if (option.startsWith(args[0].toLowerCase())) suggestions.add(option);
                }
            } else if (sender.isOp() && args.length == 2 && List.of("give", "remove").contains(args[0].toLowerCase())) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) suggestions.add(player.getName());
                }
            }
        } else if ((command.getName().equalsIgnoreCase("invseee") || command.getName().equalsIgnoreCase("enderseee")) && args.length == 1) {
            if (sender.isOp()) for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase().startsWith(args[0].toLowerCase())) suggestions.add(player.getName());
            }
        }
        return suggestions;
    }

    private java.time.Duration parseBanDuration(String input) {
        if (input.equalsIgnoreCase("perm") || input.equalsIgnoreCase("permanent")) return java.time.Duration.ZERO;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)^([0-9]+)([smhdw])$").matcher(input);
        if (!m.matches()) return null;
        try {
            long n = Long.parseLong(m.group(1));
            if (n < 1 || n > 36500) return null;
            return switch (m.group(2).toLowerCase()) {
                case "s" -> java.time.Duration.ofSeconds(n);
                case "m" -> java.time.Duration.ofMinutes(n);
                case "h" -> java.time.Duration.ofHours(n);
                case "d" -> java.time.Duration.ofDays(n);
                case "w" -> java.time.Duration.ofDays(Math.multiplyExact(n, 7));
                default -> null;
            };
        } catch (ArithmeticException | NumberFormatException ex) { return null; }
    }

    // Three independent player-facing cosmetic shops. Each selection is persisted separately.
    private static final String COSMETIC_TAGS = "§0DSMP Tags";
    private static final String COSMETIC_NAMES = "§0DSMP Name Colours";
    private static final String COSMETIC_CHAT = "§0DSMP Chat Colours";
    private static final String COSMETIC_ACTION = "COSMETIC_ACTION:";
    private record CosmeticOption(String id, String label, Material icon, String raw, int price, String category) {}

    private List<CosmeticOption> cosmeticOptions(String shop) {
        if (shop.equals("tags")) return List.of(
            new CosmeticOption("tag_classic", "CLASSIC", Material.NAME_TAG, "<gradient:#FACC15:#FFFFFF>CLASSIC</gradient>", 32, "CLASSIC"),
            new CosmeticOption("tag_aura", "AURA", Material.AMETHYST_SHARD, "<gradient:#A855F7:#EC4899>AURA</gradient>", 48, "AURA"),
            new CosmeticOption("tag_mogger", "MOGGER", Material.GOLD_INGOT, "<gradient:#F59E0B:#FDE68A>MOGGER</gradient>", 48, "MOGGER"),
            new CosmeticOption("tag_funny", "FUNNY", Material.CAKE, "<gradient:#22C55E:#86EFAC>FUNNY</gradient>", 32, "FUNNY"),
            new CosmeticOption("tag_christmas", "CHRISTMAS", Material.SNOWBALL, "<gradient:#EF4444:#22C55E>CHRISTMAS</gradient>", 48, "SEASONAL"),
            new CosmeticOption("tag_grinch", "GRINCH", Material.SLIME_BALL, "<gradient:#16A34A:#86EFAC>GRINCH</gradient>", 48, "SEASONAL"),
            new CosmeticOption("tag_santa", "SANTA", Material.CARVED_PUMPKIN, "<gradient:#DC2626:#FFFFFF>SANTA</gradient>", 48, "SEASONAL"),
            new CosmeticOption("tag_elf", "ELF", Material.EMERALD, "<gradient:#16A34A:#EF4444>ELF</gradient>", 48, "SEASONAL"),
            new CosmeticOption("tag_sweat", "SWEAT", Material.DIAMOND_SWORD, "<gradient:#38BDF8:#2563EB>SWEAT</gradient>", 64, "GAMER"),
            new CosmeticOption("tag_goat", "THE GOAT", Material.GOAT_HORN, "<gradient:#FDE047:#F97316>THE GOAT</gradient>", 64, "GAMER"),
            new CosmeticOption("tag_legend", "LEGEND", Material.NETHER_STAR, "<gradient:#FDE047:#F59E0B>LEGEND</gradient>", 80, "CLASSIC"),
            new CosmeticOption("tag_void", "VOID", Material.ENDER_PEARL, "<gradient:#7C3AED:#111827>VOID</gradient>", 80, "AURA"),
            new CosmeticOption("tag_tuff", "TUFF", Material.ANVIL, "<gradient:#64748B:#E2E8F0>TUFF</gradient>", 80, "CLASSIC")
        );
        String[] names = {"Red","Orange","Yellow","Green","Aqua","Blue","Purple","Pink","White","Gray","Black"};
        String[] hex = {"#EF4444","#F97316","#FACC15","#22C55E","#22D3EE","#3B82F6","#A855F7","#EC4899","#FFFFFF","#9CA3AF","#111827"};
        List<CosmeticOption> out = new ArrayList<>();
        for (int i=0;i<names.length;i++) {
            String raw="<"+hex[i]+">"+(shop.equals("namecolors") ? "PlayerName" : "PlayerName")+"</"+hex[i]+">";
            out.add(new CosmeticOption("solid_"+names[i].toLowerCase(), names[i]+" Solid", Material.LEATHER_CHESTPLATE, raw, 16, "SOLID"));
        }
        out.add(new CosmeticOption("fade_sunset","Sunset Fade",Material.MAGMA_CREAM,"<gradient:#F97316:#EC4899>PlayerName</gradient>",48,"2-COLOUR FADE"));
        out.add(new CosmeticOption("fade_ocean","Ocean Fade",Material.HEART_OF_THE_SEA,"<gradient:#22D3EE:#2563EB>PlayerName</gradient>",48,"2-COLOUR FADE"));
        out.add(new CosmeticOption("fade_royal","Royal Fade",Material.AMETHYST_SHARD,"<gradient:#7C3AED:#EC4899>PlayerName</gradient>",48,"2-COLOUR FADE"));
        out.add(new CosmeticOption("fade_fire","Fire Fade",Material.BLAZE_POWDER,"<gradient:#FACC15:#EF4444>PlayerName</gradient>",48,"2-COLOUR FADE"));
        out.add(new CosmeticOption("fade_core","DSMP Signature",Material.NETHER_STAR,"<gradient:#FACC15:#FACC15:#3B82F6>PlayerName</gradient>",96,"3-COLOUR FADE"));
        out.add(new CosmeticOption("fade_galaxy","Galaxy",Material.END_CRYSTAL,"<gradient:#312E81:#A855F7:#EC4899>PlayerName</gradient>",96,"3-COLOUR FADE"));
        return out;
    }

    private String cosmeticConfigPath(String shop, UUID id) {
        return (shop.equals("tags") ? "cosmetics.tags." : shop.equals("namecolors") ? "cosmetics.name-colors." : "cosmetics.chat-colors.") + id;
    }
    private String cosmeticOwnedPath(String shop, UUID id) { return cosmeticConfigPath(shop,id)+".owned"; }
    private String cosmeticSelectedPath(String shop, UUID id) { return cosmeticConfigPath(shop,id)+".selected"; }

    private static final String COSMETIC_CATEGORY_ACTION = "COSMETIC_CATEGORY:";
    private static final String COSMETIC_BACK_ACTION = "COSMETIC_BACK";

    // Categories remain browsable while locked. Buying the first item permanently unlocks that category.
    private void openCosmeticMenu(Player player, String shop) {
        String title = shop.equals("tags") ? "DSMP Tags Categories"
            : shop.equals("namecolors") ? "DSMP Name Colour Categories" : "DSMP Chat Colour Categories";
        Inventory inv = Bukkit.createInventory(null, 54, Component.text(title));
        fillCosmeticFrame(inv);
        ItemStack header = new ItemStack(Material.NETHER_STAR);
        var hm = header.getItemMeta();
        hm.displayName(mini.deserialize("<bold><gradient:#FACC15:#3B82F6>✦ "
            + (shop.equals("tags") ? "TAG COLLECTION" : shop.equals("namecolors") ? "NAME COLOURS" : "CHAT COLOURS")
            + " ✦</gradient></bold>"));
        hm.lore(List.of(
            mini.deserialize("<gray>Every category starts locked.</gray>"),
            mini.deserialize("<yellow>Buy one cosmetic in a category to unlock it permanently.</yellow>"),
            mini.deserialize("<aqua>Click any category to browse its items.</aqua>")
        ));
        header.setItemMeta(hm);
        inv.setItem(4, header);

        UUID id = player.getUniqueId();
        java.util.LinkedHashMap<String, List<CosmeticOption>> groups = new java.util.LinkedHashMap<>();
        for (CosmeticOption option : cosmeticOptions(shop)) groups.computeIfAbsent(option.category(), ignored -> new ArrayList<>()).add(option);
        int[] slots = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34};
        int index = 0;
        for (Map.Entry<String, List<CosmeticOption>> entry : groups.entrySet()) {
            if (index >= slots.length) break;
            String category = entry.getKey();
            List<String> owned = getConfig().getStringList(cosmeticOwnedPath(shop, id));
            long ownedCount = entry.getValue().stream().filter(o -> owned.contains(o.id())).count();
            boolean unlocked = ownedCount > 0;
            Material icon = shop.equals("tags") ? entry.getValue().get(0).icon()
                : category.equals("SOLID") ? Material.LEATHER_CHESTPLATE
                : category.equals("2-COLOUR FADE") ? Material.FIREWORK_STAR : Material.NETHER_STAR;
            ItemStack item = new ItemStack(unlocked ? icon : Material.GRAY_DYE);
            var meta = item.getItemMeta();
            meta.displayName(mini.deserialize((unlocked ? "<green>✓ " : "<red>🔒 ") + "<bold>" + category + "</bold>"));
            meta.lore(List.of(
                mini.deserialize(unlocked ? "<green>CATEGORY UNLOCKED</green>" : "<red>CATEGORY LOCKED</red>"),
                mini.deserialize("<gray>Cosmetics owned: " + ownedCount + "/" + entry.getValue().size() + "</gray>"),
                mini.deserialize("<yellow>Buy any one item to unlock permanently.</yellow>"),
                mini.deserialize("<aqua>Click to browse</aqua>"),
                Component.text(COSMETIC_CATEGORY_ACTION + category, NamedTextColor.BLACK)
            ));
            item.setItemMeta(meta);
            inv.setItem(slots[index++], item);
        }
        ItemStack custom = new ItemStack(Material.EMERALD);
        var cm = custom.getItemMeta();
        cm.displayName(mini.deserialize("<gradient:#FACC15:#3B82F6><bold>✦ CUSTOM COSMETIC ✦</bold></gradient>"));
        cm.lore(List.of(
            mini.deserialize("<gray>Made-to-order cosmetic</gray>"),
            mini.deserialize("<yellow>Real-money store purchase</yellow>"),
            mini.deserialize("<gray>Staff approval/fulfilment required.</gray>"),
            Component.text(COSMETIC_ACTION + "custom", NamedTextColor.BLACK)
        ));
        custom.setItemMeta(cm);
        inv.setItem(40, custom);
        setCosmeticClose(inv);
        player.openInventory(inv);
    }

    private void openCosmeticCategoryMenu(Player player, String shop, String category) {
        String title = shop.equals("tags") ? "DSMP Tags"
            : shop.equals("namecolors") ? "DSMP Name Colours" : "DSMP Chat Colours";
        Inventory inv = Bukkit.createInventory(null, 54, Component.text(title));
        fillCosmeticFrame(inv);
        ItemStack header = new ItemStack(Material.NETHER_STAR);
        var hm = header.getItemMeta();
        hm.displayName(mini.deserialize("<bold><gradient:#FACC15:#3B82F6>✦ " + category + " ✦</gradient></bold>"));
        hm.lore(List.of(mini.deserialize("<gray>Buy any one item here to unlock this category permanently.</gray>")));
        header.setItemMeta(hm);
        inv.setItem(4, header);

        UUID id = player.getUniqueId();
        List<String> owned = getConfig().getStringList(cosmeticOwnedPath(shop, id));
        List<CosmeticOption> options = cosmeticOptions(shop).stream().filter(o -> o.category().equals(category)).toList();
        int[] slots = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34};
        int index = 0;
        for (CosmeticOption option : options) {
            if (index >= slots.length) break;
            boolean isOwned = owned.contains(option.id());
            boolean selected = option.id().equals(getConfig().getString(cosmeticSelectedPath(shop, id), ""));
            ItemStack item = new ItemStack(option.icon());
            var meta = item.getItemMeta();
            String preview = shop.equals("tags")
                ? "<bold>[" + option.raw() + "]</bold>"
                : option.raw().replace("PlayerName", player.getName());
            meta.displayName(mini.deserialize(preview));
            List<Component> lore = new ArrayList<>();
            lore.add(mini.deserialize("<gray>Category: " + option.category() + "</gray>"));
            lore.add(mini.deserialize(isOwned ? "<green>✓ UNLOCKED</green>" : "<yellow>Price: " + option.price() + " diamonds</yellow>"));
            lore.add(mini.deserialize(selected ? "<aqua>✦ CURRENTLY EQUIPPED</aqua>" : isOwned ? "<yellow>Click to equip</yellow>" : "<gray>Click to unlock and equip</gray>"));
            if (shop.equals("tags")) lore.add(mini.deserialize("<gray>Preview: <bold>[" + option.raw() + "]</bold> " + player.getName() + "</gray>"));
            else lore.add(mini.deserialize("<gray>Preview: " + option.raw().replace("PlayerName", player.getName()) + "</gray>"));
            lore.add(Component.text(COSMETIC_ACTION + option.id(), NamedTextColor.BLACK));
            meta.lore(lore);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
            inv.setItem(slots[index++], item);
        }
        ItemStack back = new ItemStack(Material.ARROW);
        var bm = back.getItemMeta();
        bm.displayName(mini.deserialize("<yellow>← Back to categories</yellow>"));
        bm.lore(List.of(Component.text(COSMETIC_BACK_ACTION, NamedTextColor.BLACK)));
        back.setItemMeta(bm);
        inv.setItem(48, back);
        if (!shop.equals("tags")) {
            ItemStack preview = new ItemStack(Material.PAPER);
            var pm = preview.getItemMeta();
            String previewRaw = shop.equals("namecolors")
                ? getConfig().getString("ign-colors." + id, "<#22C55E>" + player.getName() + "</#22C55E>")
                : getConfig().getString("chat-colors." + id, "<#22C55E>" + player.getName() + "</#22C55E>");
            pm.displayName(mini.deserialize("<yellow><bold>LIVE PREVIEW</bold></yellow>"));
            String previewName = getConfig().getString("ign-colors." + id,
                "<#FFFFFF>" + player.getName() + "</#FFFFFF>");
            String previewChat = getConfig().getString("chat-colors." + id,
                "<#22C55E>Wow, so cool!</#22C55E>");
            Component previewLine = shop.equals("namecolors")
                ? mini.deserialize(previewName.replace("PlayerName", player.getName()))
                    .append(mini.deserialize(" <gray>» </gray><white>Hello!</white>"))
                : mini.deserialize("<white>" + player.getName() + "</white><gray>: </gray>")
                    .append(mini.deserialize(previewChat.replace("PlayerName", player.getName())
                        .replace("Wow, so cool!", player.getName())));
            pm.lore(List.of(
                mini.deserialize("<gray>Example display:</gray>"),
                previewLine,
                mini.deserialize(shop.equals("namecolors")
                    ? "<gray>Changes your name in TAB and overhead displays.</gray>"
                    : "<gray>Changes the message text colour in chat.</gray>"),
                mini.deserialize("<dark_gray>Preview uses your currently equipped style.</dark_gray>")
            ));
            preview.setItemMeta(pm);
            inv.setItem(40, preview);

            ItemStack unequip = new ItemStack(Material.BARRIER);
            var um = unequip.getItemMeta();
            um.displayName(mini.deserialize(shop.equals("namecolors")
                ? "<red><bold>UNEQUIP NAME COLOUR</bold></red>"
                : "<red><bold>UNEQUIP CHAT COLOUR</bold></red>"));
            um.lore(List.of(
                mini.deserialize("<gray>Return your name to its default colour.</gray>"),
                mini.deserialize("<yellow>Your purchased colours stay unlocked.</yellow>"),
                Component.text(shop.equals("namecolors") ? "COSMETIC_UNEQUIP_NAME" : "COSMETIC_UNEQUIP_CHAT", NamedTextColor.BLACK)
            ));
            unequip.setItemMeta(um);
            inv.setItem(42, unequip);
        }
        if (shop.equals("tags")) {
            ItemStack unequip = new ItemStack(Material.BARRIER);
            var um = unequip.getItemMeta();
            um.displayName(mini.deserialize("<red><bold>UNEQUIP TAG</bold></red>"));
            um.lore(List.of(
                mini.deserialize("<gray>Remove your currently displayed tag.</gray>"),
                mini.deserialize("<yellow>Your purchased tags stay unlocked.</yellow>"),
                Component.text("COSMETIC_UNEQUIP_TAG", NamedTextColor.BLACK)
            ));
            unequip.setItemMeta(um);
            inv.setItem(40, unequip);
        }
        setCosmeticClose(inv);
        player.openInventory(inv);
    }

    private void fillCosmeticFrame(Inventory inv) {
        Material[] frame = {Material.YELLOW_STAINED_GLASS_PANE, Material.BLUE_STAINED_GLASS_PANE};
        for (int x = 0; x < 9; x++) {
            inv.setItem(x, cosmeticPane(frame[x % 2]));
            inv.setItem(45 + x, cosmeticPane(frame[(x + 1) % 2]));
        }
        for (int row = 1; row < 5; row++) {
            inv.setItem(row * 9, cosmeticPane(Material.BLUE_STAINED_GLASS_PANE));
            inv.setItem(row * 9 + 8, cosmeticPane(Material.YELLOW_STAINED_GLASS_PANE));
        }
    }

    private void setCosmeticClose(Inventory inv) {
        ItemStack close = new ItemStack(Material.BARRIER);
        var meta = close.getItemMeta();
        meta.displayName(mini.deserialize("<red>Close</red>"));
        close.setItemMeta(meta);
        inv.setItem(49, close);
    }
    private ItemStack cosmeticPane(Material material) {
        ItemStack pane=new ItemStack(material); var meta=pane.getItemMeta(); meta.displayName(Component.text(" ")); pane.setItemMeta(meta); return pane;
    }

    @EventHandler
    public void onCosmeticMenuClick(InventoryClickEvent event) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        if (!title.startsWith("DSMP ") || !(title.contains("Tags") || title.contains("Name Colour") || title.contains("Chat Colour"))) return;
        String shop = title.contains("Tags") ? "tags" : title.contains("Name Colour") ? "namecolors" : "chatcolors";
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getView().getTopInventory()) return;
        ItemStack item = event.getCurrentItem();
        if (item == null || !item.hasItemMeta() || item.getItemMeta().lore() == null) return;

        String action = null;
        for (Component line : item.getItemMeta().lore()) {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(line);
            if (plain.startsWith(COSMETIC_ACTION)) action = plain.substring(COSMETIC_ACTION.length());
            else if (plain.startsWith(COSMETIC_CATEGORY_ACTION)) action = COSMETIC_CATEGORY_ACTION + plain.substring(COSMETIC_CATEGORY_ACTION.length());
            else if (plain.equals(COSMETIC_BACK_ACTION)) action = COSMETIC_BACK_ACTION;
            else if (plain.equals("COSMETIC_UNEQUIP_TAG")) action = "COSMETIC_UNEQUIP_TAG";
            else if (plain.equals("COSMETIC_UNEQUIP_NAME")) action = "COSMETIC_UNEQUIP_NAME";
            else if (plain.equals("COSMETIC_UNEQUIP_CHAT")) action = "COSMETIC_UNEQUIP_CHAT";
        }
        if (action == null) {
            if (item.getType() == Material.BARRIER) player.closeInventory();
            return;
        }
        if (action.equals(COSMETIC_BACK_ACTION)) { openCosmeticMenu(player, shop); return; }
        if (action.equals("COSMETIC_UNEQUIP_TAG") && shop.equals("tags")) {
            clearStoredTag(player);
            getConfig().set(cosmeticSelectedPath("tags", player.getUniqueId()), null);
            saveConfig();
            player.sendMessage(mini.deserialize("<green>Your tag has been unequipped. Your purchased tags are still unlocked.</green>"));
            openCosmeticMenu(player, "tags");
            return;
        }
        if (action.equals("COSMETIC_UNEQUIP_NAME") && shop.equals("namecolors")) {
            UUID id = player.getUniqueId();
            rawIgnColors.remove(id);
            getConfig().set("ign-colors." + id, null);
            getConfig().set(cosmeticSelectedPath(shop, id), null);
            applyIgnColor(player);
            saveConfig();
            player.sendMessage(mini.deserialize("<green>Your name colour has been reset. Purchased colours remain unlocked.</green>"));
            openCosmeticMenu(player, shop);
            return;
        }
        if (action.equals("COSMETIC_UNEQUIP_CHAT") && shop.equals("chatcolors")) {
            UUID id = player.getUniqueId();
            rawChatColors.remove(id);
            getConfig().set("chat-colors." + id, null);
            getConfig().set(cosmeticSelectedPath(shop, id), null);
            saveConfig();
            player.sendMessage(mini.deserialize("<green>Your chat colour has been reset. Purchased colours remain unlocked.</green>"));
            openCosmeticMenu(player, shop);
            return;
        }
        if (action.startsWith(COSMETIC_CATEGORY_ACTION)) {
            openCosmeticCategoryMenu(player, shop, action.substring(COSMETIC_CATEGORY_ACTION.length()));
            return;
        }
        if (action.equals("custom")) {
            player.sendMessage(mini.deserialize("<yellow>Custom cosmetics are real-money store items. Visit the DSMP store and submit your design for staff approval.</yellow>"));
            return;
        }

        final String selectedAction = action;
        CosmeticOption option = cosmeticOptions(shop).stream().filter(o -> o.id().equals(selectedAction)).findFirst().orElse(null);
        if (option == null) return;
        UUID id = player.getUniqueId();
        String ownedPath = cosmeticOwnedPath(shop, id);
        List<String> owned = new ArrayList<>(getConfig().getStringList(ownedPath));
        if (!owned.contains(option.id())) {
            int diamonds = 0;
            for (ItemStack stack : player.getInventory().getStorageContents())
                if (stack != null && stack.getType() == Material.DIAMOND) diamonds += stack.getAmount();
            if (diamonds < option.price()) {
                player.sendMessage(Component.text("You need " + option.price() + " diamonds to unlock this cosmetic."));
                return;
            }
            int remaining = option.price();
            for (int slot = 0; slot < player.getInventory().getStorageContents().length && remaining > 0; slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack == null || stack.getType() != Material.DIAMOND) continue;
                int take = Math.min(remaining, stack.getAmount());
                stack.setAmount(stack.getAmount() - take);
                remaining -= take;
                if (stack.getAmount() <= 0) player.getInventory().setItem(slot, null);
            }
            owned.add(option.id());
            getConfig().set(ownedPath, owned);
        }
        getConfig().set(cosmeticSelectedPath(shop, id), option.id());
        if (shop.equals("tags")) {
            setStoredTag(player, option.raw());
        } else if (shop.equals("namecolors")) {
            String raw = option.raw().replace("PlayerName", player.getName());
            rawIgnColors.put(id, raw);
            getConfig().set("ign-colors." + id, raw);
            updatePlayerTabName(player);
        } else {
            String raw = option.raw().replace("PlayerName", player.getName());
            rawChatColors.put(id, raw);
            getConfig().set("chat-colors." + id, raw);
        }
        saveConfig();
        player.sendMessage(mini.deserialize("<green>Equipped " + option.label() + "! Category " + option.category() + " is now permanently unlocked.</green>"));
        openCosmeticCategoryMenu(player, shop, option.category());
    }

    private void applyIgnColor(Player player) { updatePlayerTabName(player); }
    private String color(String value) {
        return switch (value.toLowerCase()) {
            case "green" -> "#00FF00";
            case "white" -> "#FFFFFF";
            case "blue" -> "#0000FF";
            case "red" -> "#FF0000";
            case "purple" -> "#8000FF";
            case "yellow" -> "#FFFF00";
            case "aqua" -> "#00FFFF";
            case "pink" -> "#FF69B4";
            case "orange" -> "#FF8C00";
            case "black" -> "#000000";
            case "gray", "grey" -> "#808080";
            default -> null;
        };
    }

    private void applyTagToOnlinePlayer(UUID id, String raw) {
        Player player = Bukkit.getPlayer(id);
        if (player == null) return;
        tags.put(id, mini.deserialize(raw));
        updatePlayerTabName(player);
    }
}