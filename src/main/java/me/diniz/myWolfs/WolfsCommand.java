package me.diniz.myWolfs;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class WolfsCommand implements CommandExecutor {

    private final HashMap<UUID, Long> callCooldowns = new HashMap<>();
    private final HashMap<UUID, WolfDeletionRequest> pendingDeletions = new HashMap<>();
    private final HashMap<UUID, Long> foxCallCooldowns = new HashMap<>();
    private final HashMap<UUID, DuelChallenge> pendingDuels = new HashMap<>();

    // Define all valid support types
    private static final Set<String> VALID_SUPPORTS = Set.of("FOX", "PARROT");

    // Add here the support types that Should be leashed on call command
    private static final Set<String> LEASHABLE_SUPPORTS = Set.of("FOX");

    //region DUELCHALLENGE & DELETION
    private static class DuelChallenge {
        UUID challenger;
        long timestamp;
        public DuelChallenge(UUID challenger, long timestamp) {
            this.challenger = challenger;
            this.timestamp = timestamp;
        }
    }

    private static class WolfDeletionRequest {
        UUID wolfUUID;
        long timestamp;
        public WolfDeletionRequest(UUID wolfUUID, long timestamp) {
            this.wolfUUID = wolfUUID;
            this.timestamp = timestamp;
        }
    }
    //endregion

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return true;

        // If no arguments are provided, open the GUI
        if (args.length == 0) {
            GUIManager.openMainMenu(player);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        //region HELP COMMAND
        if (subCommand.equals("help")) {
            int page = 1;
            if (args.length >= 2) {
                try {
                    page = Integer.parseInt(args[1]);
                } catch (NumberFormatException ignored) {}
            }

            if (page == 1) {
                MyWolfs.getInstance().sendConfigMessage(player, "help_header_1");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_1_title");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_1_text");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_1_text2");
                MyWolfs.getInstance().sendConfigMessage(player, "help_page_next");
            } else if (page == 2) {
                MyWolfs.getInstance().sendConfigMessage(player, "help_header_2");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_2_title");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_2_text");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_2_text2");
                MyWolfs.getInstance().sendConfigMessage(player, "help_page_next_2");
            } else if (page == 3) {
                MyWolfs.getInstance().sendConfigMessage(player, "help_header_3");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_3_title");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_3_text");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_3_text2");
                MyWolfs.getInstance().sendConfigMessage(player, "help_guide_3_text3");
                MyWolfs.getInstance().sendConfigMessage(player, "help_page_next_3");
            } else if (page == 4) {
                MyWolfs.getInstance().sendConfigMessage(player, "help_header_4");
                MyWolfs.getInstance().sendConfigMessage(player, "help_stats");
                MyWolfs.getInstance().sendConfigMessage(player, "help_list");
                MyWolfs.getInstance().sendConfigMessage(player, "help_call");
                MyWolfs.getInstance().sendConfigMessage(player, "help_mode");
                MyWolfs.getInstance().sendConfigMessage(player, "help_remove");
                MyWolfs.getInstance().sendConfigMessage(player, "help_foxcall");
                MyWolfs.getInstance().sendConfigMessage(player, "help_foxlist");
                MyWolfs.getInstance().sendConfigMessage(player, "help_parrotcall");
                MyWolfs.getInstance().sendConfigMessage(player, "help_parrotlist");
                MyWolfs.getInstance().sendConfigMessage(player, "help_scoreboard");
                MyWolfs.getInstance().sendConfigMessage(player, "help_page_next_4");
            } else if (page == 5) {
                MyWolfs.getInstance().sendConfigMessage(player, "help_header_5");
                MyWolfs.getInstance().sendConfigMessage(player, "help_duel_title");
                MyWolfs.getInstance().sendConfigMessage(player, "help_duel_text");
                MyWolfs.getInstance().sendConfigMessage(player, "help_duel_challenge");
                MyWolfs.getInstance().sendConfigMessage(player, "help_duel_accept");
                MyWolfs.getInstance().sendConfigMessage(player, "help_duel_forfeit");

                if (player.hasPermission("mywolfs.admin")) {
                    MyWolfs.getInstance().sendConfigMessage(player, "help_admin_header");
                    MyWolfs.getInstance().sendConfigMessage(player, "help_admin_setlevel");
                    MyWolfs.getInstance().sendConfigMessage(player, "help_admin_forcerm");
                    MyWolfs.getInstance().sendConfigMessage(player, "help_admin_spawn");
                }
                MyWolfs.getInstance().sendConfigMessage(player, "help_footer");
            } else {
                player.sendMessage("§cInvalid page. Available pages: 1, 2, 3, 4, 5.");
                return true;
            }
            return true;
        }
        //endregion

        //region SUPPORT CALL COMMANDS
        if (subCommand.endsWith("call") && !subCommand.equals("call")) {
            String type = subCommand.substring(0, subCommand.length() - 4).toUpperCase();
            if (VALID_SUPPORTS.contains(type)) {
                handleSupportCall(player, args, type);
                return true;
            }
        }
        //endregion

        //region SUPPORT LIST COMMANDS
        if (subCommand.endsWith("list") && !subCommand.equals("list")) {
            String type = subCommand.substring(0, subCommand.length() - 4).toUpperCase();
            if (VALID_SUPPORTS.contains(type)) {
                handleSupportList(player, type);
                return true;
            }
        }
        //endregion

        //region SUPPORT RENAME COMMANDS
        if (subCommand.endsWith("rename") && !subCommand.equals("rename")) {
            String type = subCommand.substring(0, subCommand.length() - 6).toUpperCase();
            if (VALID_SUPPORTS.contains(type)) {
                handleSupportRename(player, args, type);
                return true;
            }
        }
        //endregion

        //region SCOREBOARD COMMAND
        if (subCommand.equals("scoreboard")) {
            if (DuelManager.isInDuel(player)) {
                MyWolfs.getInstance().sendConfigMessage(player, "duel_command_blocked");
                return true;
            }
            ScoreboardManager.showScoreboard(player);
            return true;
        }
        //endregion

        //region CALL COMMAND
        if (subCommand.equals("call")) {
            if (args.length < 2) {
                MyWolfs.getInstance().sendConfigMessage(player, "usage_call");
                return true;
            }

            String targetName = args[1];
            String wolfUUIDString = WolfDataManager.getWolfUUIDByOwnerAndName(player, targetName);

            if (wolfUUIDString == null) {
                MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                return true;
            }

            int cooldownSeconds = MyWolfs.getInstance().getConfig().getInt("settings.call_cooldown_seconds", 30);
            long currentTime = System.currentTimeMillis();
            long lastUse = callCooldowns.getOrDefault(player.getUniqueId(), 0L);
            long timePassed = (currentTime - lastUse) / 1000;

            if (timePassed < cooldownSeconds) {
                long timeLeft = cooldownSeconds - timePassed;
                MyWolfs.getInstance().sendConfigMessage(player, "call_cooldown", "%time%", String.valueOf(timeLeft));
                return true;
            }

            UUID wolfUUID = UUID.fromString(wolfUUIDString);
            Wolf wolf = (Wolf) Bukkit.getEntity(wolfUUID);

            if (wolf != null && wolf.isValid()) {
                WolfDataManager.checkAndUpgradeLegacy(wolf);
                performTeleport(player, wolf, targetName, currentTime);
            } else {
                var dbData = WolfDataManager.getWolfDataFromDB(wolfUUIDString);
                if (dbData == null) {
                    MyWolfs.getInstance().sendConfigMessage(player, "call_not_found");
                    return true;
                }

                String worldName = (String) dbData.get("world");
                World world = Bukkit.getWorld(worldName);

                if (world == null) {
                    MyWolfs.getInstance().sendConfigMessage(player, "world_not_loaded");
                    return true;
                }

                MyWolfs.getInstance().sendConfigMessage(player, "loading_wolf");

                int chunkX = (int) dbData.get("chunk_x");
                int chunkZ = (int) dbData.get("chunk_z");

                CompletableFuture<Chunk> futureChunk = world.getChunkAtAsyncUrgently(chunkX, chunkZ);
                futureChunk.thenAccept(chunk -> {
                    Bukkit.getScheduler().runTask(MyWolfs.getInstance(), () -> {
                        Wolf loadedWolf = (Wolf) Bukkit.getEntity(wolfUUID);
                        chunk.removePluginChunkTicket(MyWolfs.getInstance());

                        if (loadedWolf != null && loadedWolf.isValid()) {
                            WolfDataManager.checkAndUpgradeLegacy(loadedWolf);
                            performTeleport(player, loadedWolf, targetName, currentTime);
                        } else {
                            MyWolfs.getInstance().sendConfigMessage(player, "call_not_found");
                            WolfDataManager.deleteWolfById(wolfUUID);
                        }
                    });
                });
            }
            return true;
        }
        //endregion

        //region LIST COMMAND
        if (subCommand.equals("list")) {
            for (Wolf wolf : player.getWorld().getEntitiesByClass(Wolf.class)) {
                if (wolf.isTamed() && player.equals(wolf.getOwner())) {
                    WolfDataManager.updateWolf(wolf);
                }
            }

            List<String> wolfUUIDs = WolfDataManager.getPlayerWolves(player);

            if (wolfUUIDs.isEmpty()) {
                MyWolfs.getInstance().sendConfigMessage(player, "list_empty");
                return true;
            }

            MyWolfs.getInstance().sendConfigMessage(player, "list_header", "%count%", String.valueOf(wolfUUIDs.size()));

            for (String uuid : wolfUUIDs) {
                var data = WolfDataManager.getWolfDataFromDB(uuid);
                if (data == null) continue;

                String name = (String) data.get("name");
                int level = (int) data.get("level");
                String worldName = (String) data.get("world");

                if (worldName.equals("world")) worldName = "Overworld";
                else if (worldName.equals("world_nether")) worldName = "Nether";
                else if (worldName.equals("world_the_end")) worldName = "The End";

                String formattedItem = MyWolfs.getInstance().getConfig().getString("messages.list_item", "<yellow>%name% (Lv.%level%) - %world%");
                formattedItem = formattedItem.replace("%name%", name)
                        .replace("%level%", String.valueOf(level))
                        .replace("%world%", worldName);

                player.sendMessage(MiniMessage.miniMessage().deserialize(formattedItem));
            }
            return true;
        }
        //endregion

        //region ADMIN COMMANDS
        if (subCommand.equals("setlevel") || subCommand.equals("forcerm") || subCommand.equals("frm") || subCommand.equals("delete") || subCommand.equals("spawn")) {
            if (!player.hasPermission("mywolfs.admin")) {
                MyWolfs.getInstance().sendConfigMessage(player, "no_permission");
                return true;
            }

            if (subCommand.equals("setlevel")) {
                if (args.length < 3) {
                    MyWolfs.getInstance().sendConfigMessage(player, "usage_setlevel");
                    return true;
                }
                String targetName = args[1];
                int newLevel;
                try {
                    newLevel = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    MyWolfs.getInstance().sendConfigMessage(player, "level_not_number");
                    return true;
                }

                Wolf wolf = findWolfByName(player, targetName);
                if (wolf == null) {
                    MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                    return true;
                }

                var pdc = wolf.getPersistentDataContainer();
                pdc.set(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, newLevel);
                WolfStatsManager.applyStats(wolf);
                WolfDataManager.updateWolf(wolf);

                String officialName = pdc.getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf");
                wolf.customName(net.kyori.adventure.text.Component.text(officialName + " (Lv." + newLevel + ")"));
                MyWolfs.getInstance().sendConfigMessage(player, "level_set", "%name%", officialName, "%level%", String.valueOf(newLevel));
                return true;
            }

            if (subCommand.equals("forcerm") || subCommand.equals("frm") || subCommand.equals("delete")) {
                Wolf wolf;
                if (args.length >= 2) {
                    wolf = findWolfByName(player, args[1]);
                } else {
                    wolf = getWolfInSight(player);
                }

                if (wolf == null) {
                    if (args.length >= 2 && WolfDataManager.isNameTakenInDB(player, args[1])) {
                        MyWolfs.getInstance().sendConfigMessage(player, "wolf_unloaded_remove", "%name%", args[1]);
                    } else {
                        MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                    }
                    return true;
                }

                String officialName = wolf.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf");
                wolf.remove();
                WolfDataManager.deleteWolf(wolf);
                MyWolfs.getInstance().sendConfigMessage(player, "admin_removed", "%name%", officialName);
                return true;
            }

            if (subCommand.equals("spawn")) {
                if (args.length < 2) {
                    MyWolfs.getInstance().sendConfigMessage(player, "admin_spawn_usage");
                    return true;
                }
                String mobType = args[1].toLowerCase();

                if (mobType.equals("wolf")) {
                    org.bukkit.entity.Wolf newWolf = player.getWorld().spawn(player.getLocation(), org.bukkit.entity.Wolf.class);
                    newWolf.setTamed(true);
                    newWolf.setOwner(player);
                    DomesticationListener.setupTamedWolf(newWolf, player);
                    MyWolfs.getInstance().sendConfigMessage(player, "admin_spawn_wolf_success");

                } else if (mobType.equals("fox")) {
                    org.bukkit.entity.Fox newFox = player.getWorld().spawn(player.getLocation(), org.bukkit.entity.Fox.class);
                    FoxListener.setupAdoptedFox(newFox, player);
                    MyWolfs.getInstance().sendConfigMessage(player, "admin_spawn_fox_success");

                } else if (mobType.equals("parrot")) {
                    org.bukkit.entity.Parrot newParrot = player.getWorld().spawn(player.getLocation(), org.bukkit.entity.Parrot.class);

                    // Parrots need to be tamed via the vanilla API for the plugin to recognize them
                    newParrot.setTamed(true);
                    newParrot.setOwner(player);

                    // Call the generic taming handler to register the parrot in the plugin
                    SupportUtils.handleVanillaTaming(
                            newParrot,
                            "PARROT",
                            MyWolfs.KEY_SUPPORT_OWNER,
                            MyWolfs.KEY_SUPPORT_NAME,
                            "settings.max_parrots",
                            "parrot_claimed"
                    );
                    MyWolfs.getInstance().sendConfigMessage(player, "admin_spawn_parrot_success");

                } else {
                    MyWolfs.getInstance().sendConfigMessage(player, "admin_spawn_invalid_type");
                }
                return true;
            }
        }
        //endregion

        //region REMOVE & CONFIRM COMMANDS
        if (subCommand.equals("remove") || subCommand.equals("delete")) {
            Wolf wolf = findWolf(player, args);
            if (wolf == null) {
                String nameToFind = args.length > 1 ? args[1] : null;
                if (nameToFind != null && WolfDataManager.isNameTakenInDB(player, nameToFind)) {
                    MyWolfs.getInstance().sendConfigMessage(player, "wolf_unloaded_remove", "%name%", nameToFind);
                } else {
                    MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                }
                return true;
            }

            pendingDeletions.put(player.getUniqueId(), new WolfDeletionRequest(wolf.getUniqueId(), System.currentTimeMillis()));

            String wolfName = wolf.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf");
            MyWolfs.getInstance().sendConfigMessage(player, "confirm_remove", "%name%", wolfName);
            return true;
        }

        if (subCommand.equals("confirm")) {
            WolfDeletionRequest request = pendingDeletions.get(player.getUniqueId());

            if (request == null || (System.currentTimeMillis() - request.timestamp) > 60000) {
                pendingDeletions.remove(player.getUniqueId());
                MyWolfs.getInstance().sendConfigMessage(player, "confirm_expired");
                return true;
            }

            pendingDeletions.remove(player.getUniqueId());
            Wolf wolf = (Wolf) Bukkit.getEntity(request.wolfUUID);

            if (wolf != null && wolf.isValid()) {
                String name = wolf.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf");
                wolf.remove();
                WolfDataManager.deleteWolf(wolf);
                MyWolfs.getInstance().sendConfigMessage(player, "wolf_removed", "%name%", name);
            } else {
                MyWolfs.getInstance().sendConfigMessage(player, "confirm_unloaded");
            }
            return true;
        }
        //endregion

        //region RENAME COMMAND
        if (subCommand.equals("rename")) {
            if (args.length < 2) {
                MyWolfs.getInstance().sendConfigMessage(player, "usage_rename");
                return true;
            }

            Wolf wolf;
            String newName;

            if (args.length == 2) {
                wolf = getWolfInSight(player);
                newName = args[1];
            } else {
                wolf = findWolfByName(player, args[1]);
                newName = args[2];
            }

            if (wolf == null) {
                MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                return true;
            }

            if (isNameTaken(player, newName, wolf)) {
                MyWolfs.getInstance().sendConfigMessage(player, "name_already_in_use", "%name%", newName);
                return true;
            }

            var pdc = wolf.getPersistentDataContainer();
            pdc.set(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, newName);

            int level = pdc.getOrDefault(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, 1);
            wolf.customName(net.kyori.adventure.text.Component.text(newName + " (Lv." + level + ")"));

            WolfDataManager.updateWolf(wolf);
            MyWolfs.getInstance().sendConfigMessage(player, "wolf_renamed", "%name%", newName);
            return true;
        }
        //endregion

        //region MODE COMMAND
        if (subCommand.equals("mode")) {
            if (args.length < 2) {
                MyWolfs.getInstance().sendConfigMessage(player, "usage_mode");
                return true;
            }

            String modeArg = args[1].toLowerCase();
            WolfModeManager.Mode targetMode = null;

            if (modeArg.equals("agg") || modeArg.equals("aggressive")) {
                targetMode = WolfModeManager.Mode.AGGRESSIVE;
            } else if (modeArg.equals("normal")) {
                targetMode = WolfModeManager.Mode.NORMAL;
            } else {
                MyWolfs.getInstance().sendConfigMessage(player, "invalid_mode");
                return true;
            }

            if (args.length >= 3) {
                Wolf wolf = findWolfByName(player, args[2]);
                if (wolf == null) {
                    MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                    return true;
                }
                WolfModeManager.setMode(wolf, targetMode);
                MyWolfs.getInstance().sendConfigMessage(player, targetMode == WolfModeManager.Mode.AGGRESSIVE ? "mode_aggressive" : "mode_normal");
            } else {
                int count = 0;
                for (Entity entity : player.getNearbyEntities(20, 20, 20)) {
                    if (entity instanceof Wolf wolf && player.equals(wolf.getOwner())) {
                        WolfModeManager.setMode(wolf, targetMode);
                        count++;
                    }
                }

                if (count == 0) {
                    MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                } else {
                    if (targetMode == WolfModeManager.Mode.AGGRESSIVE) {
                        MyWolfs.getInstance().sendConfigMessage(player, "mode_aggressive_area", "%count%", String.valueOf(count));
                    } else {
                        MyWolfs.getInstance().sendConfigMessage(player, "mode_normal_area", "%count%", String.valueOf(count));
                    }
                }
            }
            return true;
        }
        //endregion

        //region DUEL COMMAND
        if (subCommand.equals("duel")) {
            // Check if duels are globally enabled
            if (!MyWolfs.getInstance().getConfig().getBoolean("settings.duels_enabled", true)) {
                MyWolfs.getInstance().sendConfigMessage(player, "duel_disabled");
                return true;
            }
            if (args.length < 2) {
                MyWolfs.getInstance().sendConfigMessage(player, "duel_usage");
                return true;
            }

            String action = args[1].toLowerCase();

            // --- CHALLENGE ---
            if (action.equals("challenge") || (!action.equals("accept") && !action.equals("decline") && !action.equals("forfeit"))) {
                // If they typed /wolfs duel <PlayerName>
                String targetName = action.equals("challenge") && args.length >= 3 ? args[2] : args[1];
                Player target = Bukkit.getPlayer(targetName);

                if (target == null || !target.isOnline()) {
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_target_offline");
                    return true;
                }
                if (target.equals(player)) {
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_self_challenge");
                    return true;
                }
                if (DuelManager.isInDuel(player) || DuelManager.isInDuel(target)) {
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_already_in_duel");
                    return true;
                }

                // Save the challenge
                pendingDuels.put(target.getUniqueId(), new DuelChallenge(player.getUniqueId(), System.currentTimeMillis()));

                MyWolfs.getInstance().sendConfigMessage(player, "duel_challenge_sent", "%target%", target.getName());
                MyWolfs.getInstance().sendConfigMessage(target, "duel_challenge_received", "%challenger%", player.getName());
                return true;
            }

            // --- ACCEPT ---
            if (action.equals("accept")) {
                DuelChallenge challenge = pendingDuels.get(player.getUniqueId());
                int timeout = MyWolfs.getInstance().getConfig().getInt("settings.duel_challenge_timeout_seconds", 30);

                if (challenge == null || (System.currentTimeMillis() - challenge.timestamp) > timeout * 1000L) {
                    pendingDuels.remove(player.getUniqueId());
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_no_pending");
                    return true;
                }

                Player challenger = Bukkit.getPlayer(challenge.challenger);
                if (challenger == null || !challenger.isOnline()) {
                    pendingDuels.remove(player.getUniqueId());
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_target_offline");
                    return true;
                }

                // Check distance
                int maxDistance = MyWolfs.getInstance().getConfig().getInt("settings.duel_max_distance_blocks", 100);
                if (challenger.getLocation().distance(player.getLocation()) > maxDistance) {
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_too_far", "%distance%", String.valueOf(maxDistance));

                    // Cancel the pending duel so they have to re-challenge
                    pendingDuels.remove(player.getUniqueId());
                    return true;
                }
                int minDistance = MyWolfs.getInstance().getConfig().getInt("settings.duel_min_distance_blocks", 50);
                if (challenger.getLocation().distance(player.getLocation()) < minDistance) {
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_too_close", "%distance%", String.valueOf(minDistance));
                    return true;
                }

                // Start the duel
                pendingDuels.remove(player.getUniqueId());
                DuelManager.prepareDuel(challenger, player);
                return true;
            }

            // --- DECLINE ---
            if (action.equals("decline")) {
                DuelChallenge challenge = pendingDuels.remove(player.getUniqueId());
                if (challenge != null) {
                    Player challenger = Bukkit.getPlayer(challenge.challenger);
                    if (challenger != null && challenger.isOnline()) {
                        MyWolfs.getInstance().sendConfigMessage(challenger, "duel_declined", "%target%", player.getName());
                    }
                }
                MyWolfs.getInstance().sendConfigMessage(player, "duel_declined_self");
                return true;
            }

            // --- FORFEIT ---
            if (action.equals("forfeit")) {
                if (!DuelManager.isInDuel(player)) {
                    MyWolfs.getInstance().sendConfigMessage(player, "duel_not_in_duel");
                    return true;
                }
                DuelManager.DuelSession session = DuelManager.getSession(player);
                if (session != null) {
                    Player opponent = Bukkit.getPlayer(session.player1.equals(player.getUniqueId()) ? session.player2 : session.player1);
                    DuelManager.endDuel(session, opponent, "duel_ended_forfeit", "%forfeiter%", player.getName());
                }
                return true;
            }

            MyWolfs.getInstance().sendConfigMessage(player, "duel_usage");
            return true;
        }
        //endregion

        //region STATS COMMAND
        if (subCommand.equals("stats")) {
            Wolf wolf = findWolf(player, args);

            // 1. If the wolf is loaded
            if (wolf != null) {
                WolfDataManager.checkAndUpgradeLegacy(wolf);
                var pdc = wolf.getPersistentDataContainer();
                int level = pdc.getOrDefault(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, 1);
                int xp = pdc.getOrDefault(MyWolfs.KEY_XP, PersistentDataType.INTEGER, 0);
                int kills = pdc.getOrDefault(MyWolfs.KEY_KILLS, PersistentDataType.INTEGER, 0);
                String name = pdc.getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf");

                String h = pdc.getOrDefault(MyWolfs.KEY_RANK_HEALTH, PersistentDataType.STRING, "?");
                String d = pdc.getOrDefault(MyWolfs.KEY_RANK_DAMAGE, PersistentDataType.STRING, "?");
                String s = pdc.getOrDefault(MyWolfs.KEY_RANK_SPEED, PersistentDataType.STRING, "?");
                String a = pdc.getOrDefault(MyWolfs.KEY_RANK_ARMOR, PersistentDataType.STRING, "?");
                String requiredItem = pdc.getOrDefault(MyWolfs.KEY_UPGRADE_ITEM, PersistentDataType.STRING, "DIAMOND");

                double maxHp = wolf.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                double currentHp = wolf.getHealth();
                double dmg = wolf.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE).getValue();
                double spd = wolf.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED).getValue() * 100;
                double arm = wolf.getAttribute(org.bukkit.attribute.Attribute.ARMOR).getValue();

                displayStats(player, name, level, xp, h, d, s, a, requiredItem, kills, currentHp, maxHp, dmg, spd, arm);
                return true;
            }

            // 2. If the wolf is unloaded
            if (args.length < 2) {
                MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                return true;
            }

            String targetName = args[1];
            String wolfUUID = WolfDataManager.getWolfUUIDByOwnerAndName(player, targetName);

            if (wolfUUID == null) {
                MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                return true;
            }

            var data = WolfDataManager.getWolfDataFromDB(wolfUUID);
            if (data == null) {
                MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                return true;
            }

            // Calculate stats from DB
            double[] calculated = WolfStatsManager.calculateStatsFromDB(data);
            double maxHp = calculated[0];
            double dmg = calculated[1];
            double spd = calculated[2];
            double arm = calculated[3];

            displayStats(player,
                    (String) data.get("name"),
                    (int) data.get("level"),
                    (int) data.get("xp"),
                    (String) data.get("rank_health"),
                    (String) data.get("rank_damage"),
                    (String) data.get("rank_speed"),
                    (String) data.get("rank_armor"),
                    (String) data.get("upgrade_item"),
                    (int) data.get("kills"),
                    maxHp, maxHp, dmg, spd, arm
            );
            return true;
        }
        //endregion

        MyWolfs.getInstance().sendConfigMessage(player, "unknown_subcommand");
        return true;
    }
    //region HELPER METHODS
    private void displayStats(Player player, String name, int level, int xp, String h, String d, String s, String a,
                              String requiredItem, int kills, double currentHp, double maxHp, double dmg, double spd, double arm) {
        double baseXpRequired = MyWolfs.getInstance().getConfig().getDouble("leveling.base_xp_required", 100);
        double exponent = MyWolfs.getInstance().getConfig().getDouble("leveling.exponent", 1.5);
        int xpNeeded = (int) (Math.pow(level, exponent) * baseXpRequired);

        // Header
        MyWolfs.getInstance().sendConfigMessage(player, "stats_header", "%name%", name, "%level%", String.valueOf(level));

        // XP and Kills
        if (level > 0) {
            MyWolfs.getInstance().sendConfigMessage(player, "stats_xp", "%xp%", String.valueOf(xp), "%xp_needed%", String.valueOf(xpNeeded));
        }
        MyWolfs.getInstance().sendConfigMessage(player, "stats_kills", "%kills%", String.valueOf(kills));

        // Ranks in one line
        MyWolfs.getInstance().sendConfigMessage(player, "stats_ranks_line",
                "%h%", h, "%d%", d, "%s%", s, "%a%", a);

        // Numeric Attributes
        MyWolfs.getInstance().sendConfigMessage(player, "stats_numeric_header");
        MyWolfs.getInstance().sendConfigMessage(player, "stats_numeric_health",
                "%current%", String.format("%.2f", currentHp),
                "%max%", String.format("%.2f", maxHp));
        MyWolfs.getInstance().sendConfigMessage(player, "stats_numeric_damage", "%damage%", String.format("%.2f", dmg));
        MyWolfs.getInstance().sendConfigMessage(player, "stats_numeric_speed", "%speed%", String.format("%.2f", spd));
        MyWolfs.getInstance().sendConfigMessage(player, "stats_numeric_armor", "%armor%", String.format("%.2f", arm));

        // Required item (if Level 0)
        if (level == 0 && requiredItem != null && !requiredItem.isEmpty()) {
            MyWolfs.getInstance().sendConfigMessage(player, "stats_required_item", "%item%", requiredItem);
        }
    }

    private void performTeleport(Player player, Wolf wolf, String wolfName, long currentTime) {

        // SAFETY RESET: Clear duel states (gravity, invisibility, mode)
        // This is crucial if the server crashed or the wolf was left in the sky.
        DuelManager.resetPetState(wolf);

        wolf.teleport(player.getLocation());
        callCooldowns.put(player.getUniqueId(), currentTime);

        var pdc = wolf.getPersistentDataContainer();
        int level = pdc.getOrDefault(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, 0);

        if (level == 0) {
            String requiredItem = pdc.getOrDefault(MyWolfs.KEY_UPGRADE_ITEM, PersistentDataType.STRING, "DIAMOND");
            MyWolfs.getInstance().sendConfigMessage(player, "call_success_overlimit",
                    "%name%", wolfName,
                    "%item%", requiredItem
            );
        } else {
            MyWolfs.getInstance().sendConfigMessage(player, "call_success", "%name%", wolfName);
        }
    }

    private Wolf findWolf(Player player, String[] args) {
        if (args.length > 1) {
            return findWolfByName(player, args[1]);
        }
        return getWolfInSight(player);
    }

    private Wolf getWolfInSight(Player player) {
        if (player.getTargetEntity(5) instanceof Wolf wolf && wolf.isTamed() && wolf.getOwner().equals(player)) {
            return wolf;
        }
        return null;
    }

    private Wolf findWolfByName(Player player, String name) {
        for (Wolf wolf : player.getWorld().getEntitiesByClass(Wolf.class)) {
            if (wolf.isTamed() && player.equals(wolf.getOwner())) {
                String wolfName = wolf.getPersistentDataContainer().getOrDefault(
                        MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf"
                );
                if (wolfName.equalsIgnoreCase(name)) {
                    return wolf;
                }
            }
        }
        return null;
    }

    private boolean isNameTaken(Player player, String name, Wolf excludeWolf) {
        for (Wolf wolf : player.getWorld().getEntitiesByClass(Wolf.class)) {
            if (wolf.isTamed() && player.equals(wolf.getOwner()) && !wolf.equals(excludeWolf)) {
                String wolfName = wolf.getPersistentDataContainer().getOrDefault(
                        MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf"
                );
                if (wolfName.equalsIgnoreCase(name)) {
                    return true;
                }
            }
        }
        return false;
    }
    //endregion

    //region SUPPORT COMMAND HELPERS


    private void handleSupportCall(Player player, String[] args, String type) {
        String typeLower = type.toLowerCase();
        if (args.length < 2) {
            MyWolfs.getInstance().sendConfigMessage(player, "usage_" + typeLower + "call");
            return;
        }

        int cooldownSeconds = MyWolfs.getInstance().getConfig().getInt("settings." + typeLower + "_call_cooldown_seconds", 30);
        long currentTime = System.currentTimeMillis();
        long lastUse = foxCallCooldowns.getOrDefault(player.getUniqueId(), 0L);
        long timePassed = (currentTime - lastUse) / 1000;

        if (timePassed < cooldownSeconds) {
            long timeLeft = cooldownSeconds - timePassed;
            MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_call_cooldown", "%time%", String.valueOf(timeLeft));
            return;
        }

        String targetName = args[1];
        String uuidStr = SupportDataManager.getSupportUUIDByOwnerAndName(player, targetName, type);

        if (uuidStr == null) {
            MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_not_found");
            return;
        }

        UUID entityUUID = UUID.fromString(uuidStr);
        org.bukkit.entity.Entity entity = Bukkit.getEntity(entityUUID);

        if (entity != null && entity.isValid()) {
            performSupportTeleport(player, entity, targetName, type, currentTime);
        } else {
            var dbData = SupportDataManager.getSupportDataFromDB(uuidStr);
            if (dbData == null) {
                MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_not_found");
                return;
            }

            String worldName = (String) dbData.get("world");
            World world = Bukkit.getWorld(worldName);

            if (world == null) {
                MyWolfs.getInstance().sendConfigMessage(player, "world_not_loaded");
                return;
            }

            MyWolfs.getInstance().sendConfigMessage(player, "loading_" + typeLower);

            int chunkX = (int) dbData.get("chunk_x");
            int chunkZ = (int) dbData.get("chunk_z");

            CompletableFuture<Chunk> futureChunk = world.getChunkAtAsyncUrgently(chunkX, chunkZ);
            futureChunk.thenAccept(chunk -> {
                Bukkit.getScheduler().runTask(MyWolfs.getInstance(), () -> {
                    org.bukkit.entity.Entity loadedEntity = Bukkit.getEntity(entityUUID);
                    chunk.removePluginChunkTicket(MyWolfs.getInstance());

                    if (loadedEntity != null && loadedEntity.isValid()) {
                        performSupportTeleport(player, loadedEntity, targetName, type, currentTime);
                    } else {
                        MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_not_found");
                        SupportDataManager.deleteSupport(entityUUID);
                    }
                });
            });
        }
    }

    private void performSupportTeleport(Player player, org.bukkit.entity.Entity entity, String name, String type, long currentTime) {
        String typeLower = type.toLowerCase();

        // Reset states (gravity, sitting, etc.)
        if (entity instanceof org.bukkit.entity.LivingEntity living) {
            DuelManager.resetPetState(living);
        }

        entity.teleport(player.getLocation());

        // Check if this type of mob should be leashed
        if (LEASHABLE_SUPPORTS.contains(type) && entity instanceof io.papermc.paper.entity.Leashable leashable) {
            leashable.setLeashHolder(player);
        }

        MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_call_success", "%name%", name);
        foxCallCooldowns.put(player.getUniqueId(), currentTime);
    }

    private void handleSupportList(Player player, String type) {
        String typeLower = type.toLowerCase();

        // Update online pets first
        for (org.bukkit.entity.Entity entity : player.getWorld().getEntities()) {
            String owner = null;
            owner = entity.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);


            if (player.getUniqueId().toString().equals(owner)) {
                SupportDataManager.updateSupport(entity, type);
            }
        }

        List<String> supportUUIDs = SupportDataManager.getPlayerSupports(player, type);

        if (supportUUIDs.isEmpty()) {
            MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_list_empty");
            return;
        }

        MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_list_header", "%count%", String.valueOf(supportUUIDs.size()));

        for (String uuid : supportUUIDs) {
            var data = SupportDataManager.getSupportDataFromDB(uuid);
            if (data == null) continue;

            String name = (String) data.get("name");
            String worldName = (String) data.get("world");

            if (worldName.equals("world")) worldName = "Overworld";
            else if (worldName.equals("world_nether")) worldName = "Nether";
            else if (worldName.equals("world_the_end")) worldName = "The End";

            String formattedItem = MyWolfs.getInstance().getConfig().getString("messages." + typeLower + "_list_item", "<yellow>%name% - %world%");
            formattedItem = formattedItem.replace("%name%", name).replace("%world%", worldName);

            player.sendMessage(MiniMessage.miniMessage().deserialize(formattedItem));
        }
    }

    private void handleSupportRename(Player player, String[] args, String type) {
        String typeLower = type.toLowerCase();
        if (args.length < 3) {
            MyWolfs.getInstance().sendConfigMessage(player, "usage_" + typeLower + "rename");
            return;
        }

        String oldName = args[1];
        String newName = args[2];

        // 1. Find the pet UUID in the database (the source of truth)
        String uuidStr = SupportDataManager.getSupportUUIDByOwnerAndName(player, oldName, type);

        if (uuidStr == null) {
            MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_not_found");
            return;
        }

        // 2. Check if the new name is already taken
        if (SupportDataManager.isNameTakenInDB(player, newName, type)) {
            MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_name_in_use", "%name%", newName);
            return;
        }

        // 3. Find the entity in the world to update its visual name
        UUID entityUUID = UUID.fromString(uuidStr);
        org.bukkit.entity.Entity targetEntity = Bukkit.getEntity(entityUUID);

        if (targetEntity == null || !targetEntity.isValid()) {
            // If the pet is not found in the world, check if it's a parrot on the shoulder
            if (type.equals("PARROT")) {
                MyWolfs.getInstance().sendConfigMessage(player, "parrot_on_shoulder_cannot_rename");
            } else {
                MyWolfs.getInstance().sendConfigMessage(player, "support_must_be_loaded");
            }
            return;
        }

        // 4. Update PDC
        targetEntity.getPersistentDataContainer().set(MyWolfs.KEY_SUPPORT_NAME, PersistentDataType.STRING, newName);

        // 5. Update visual name (keeping the tier prefix for parrots)
        if (type.equals("PARROT")) {
            int tier = targetEntity.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_TIER, PersistentDataType.INTEGER, 1);
            targetEntity.customName(SupportUtils.getParrotDisplayName(newName, tier));
        } else {
            targetEntity.customName(net.kyori.adventure.text.Component.text(newName));
        }

        SupportDataManager.saveSupport(targetEntity, player.getUniqueId(), type);

        MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_renamed", "%name%", newName);


        // 6. Save to database (updates the `name` column in the `supports` table)
        SupportDataManager.saveSupport(targetEntity, player.getUniqueId(), type);

        MyWolfs.getInstance().sendConfigMessage(player, typeLower + "_renamed", "%name%", newName);
    }
}
