package me.diniz.myWolfs;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Fox;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.inventory.Inventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.*;

public class DuelManager {

    public static final Set<UUID> allowedTeleports = new HashSet<>();

    //region DUEL SESSION
    public static class DuelSession {
        public final UUID player1;
        public final UUID player2;
        public final Location player1Loc;
        public final Location player2Loc;

        public final List<UUID> player1Wolves = new ArrayList<>();
        public final List<UUID> player2Wolves = new ArrayList<>();
        public final List<UUID> player1Supports = new ArrayList<>();
        public final List<UUID> player2Supports = new ArrayList<>();
        public final List<UUID> ghostPets = new ArrayList<>();

        public final Map<UUID, Double> savedHealth = new HashMap<>();

        // Preparation states
        public boolean isPreparing = false;
        public boolean p1Ready = false;
        public boolean p2Ready = false;
        public boolean isTimeoutActive = false;

        // GUI References (to update the other player's screen)
        public int timeoutSeconds = 30;
        public Inventory p1Inventory;
        public Inventory p2Inventory;

        public boolean isActive = false;
        public boolean isFighting = false;

        public DuelSession(Player p1, Player p2) {
            this.player1 = p1.getUniqueId();
            this.player2 = p2.getUniqueId();
            this.player1Loc = p1.getLocation();
            this.player2Loc = p2.getLocation();
        }
    }
    //endregion

    //region MANAGER STATE
    public static final Set<UUID> transitioningPlayers = new HashSet<>();
    private static final Map<UUID, DuelSession> activeSessions = new HashMap<>();
    private static final Map<UUID, DuelSession> playerInDuel = new HashMap<>();
    public static final Set<UUID> frozenPlayers = new HashSet<>();

    /**
     * Wolf UUID -> set of player UUIDs the wolf must not re-target.
     */
    public static final Map<UUID, Set<UUID>> postDuelAggroLock = new HashMap<>();

    public static boolean isInDuel(Player player) {
        return playerInDuel.containsKey(player.getUniqueId());
    }

    public static DuelSession getSession(Player player) {
        return playerInDuel.get(player.getUniqueId());
    }

    public static void clearAggroLock(UUID wolfUUID) {
        postDuelAggroLock.remove(wolfUUID);
    }
    //endregion

    //region PREPARATION & START
    /**
     * Prepares the duel, selects pets, freezes players, and opens the preview GUI.
     */
    public static void prepareDuel(Player p1, Player p2) {
        DuelSession session = new DuelSession(p1, p2);
        session.isActive = true;
        session.isPreparing = true;

        activeSessions.put(p1.getUniqueId(), session);
        playerInDuel.put(p1.getUniqueId(), session);
        playerInDuel.put(p2.getUniqueId(), session);

        freezePlayer(p1);
        freezePlayer(p2);

        int maxWolves = MyWolfs.getInstance().getConfig().getInt("settings.max_duel_wolves", 3);

        selectWolves(p1, maxWolves, session, session.player1Wolves);
        selectSupports(p1, session, session.player1Supports);
        selectWolves(p2, maxWolves, session, session.player2Wolves);
        selectSupports(p2, session, session.player2Supports);

        // Open GUIs
        GUIManager.openDuelPreview(p1, session);
        GUIManager.openDuelPreview(p2, session);
    }

    private static void freezePlayer(Player player) {
        frozenPlayers.add(player.getUniqueId());
        player.setWalkSpeed(0f);
        player.setFlySpeed(0f);
    }

    private static void unfreezePlayer(Player player) {
        frozenPlayers.remove(player.getUniqueId());
        player.setWalkSpeed(0.2f);
        player.setFlySpeed(0.1f);
    }

    public static void setTransitioning(UUID playerUUID) {
        transitioningPlayers.add(playerUUID);
        // Remove after 2 ticks (100ms) to ensure the InventoryCloseEvent has passed
        Bukkit.getScheduler().runTaskLater(MyWolfs.getInstance(), () -> transitioningPlayers.remove(playerUUID), 2L);
    }

    public static boolean isTransitioning(UUID playerUUID) {
        return transitioningPlayers.contains(playerUUID);
    }
    //endregion

    //region READY LOGIC & TIMERS
    public static void setPlayerReady(Player player) {
        DuelSession session = getSession(player);
        if (session == null || !session.isPreparing) return;

        boolean isP1 = session.player1.equals(player.getUniqueId());

        if (isP1 && !session.p1Ready) {
            session.p1Ready = true;
            // Open Summary for P1
            GUIManager.openDuelSummary(player, session);
            // Update P2's preview to show P1 is ready
            updatePreview(session.player2, session);
            startTimeoutIfNecessary(session);
        } else if (!isP1 && !session.p2Ready) {
            session.p2Ready = true;
            // Open Summary for P2
            GUIManager.openDuelSummary(player, session);
            // Update P1's preview to show P2 is ready
            updatePreview(session.player1, session);
            startTimeoutIfNecessary(session);
        }

        if (session.p1Ready && session.p2Ready) {
            session.isPreparing = false;
            if (session.isTimeoutActive) session.isTimeoutActive = false;
            startFinalCountdown(session);
        }
    }

    private static void updatePreview(UUID targetUUID, DuelSession session) {
        Player target = Bukkit.getPlayer(targetUUID);
        if (target != null) {
            // Only update if they are still in the preview phase (not ready yet)
            boolean isReady = session.player1.equals(targetUUID) ? session.p1Ready : session.p2Ready;
            if (!isReady && session.isPreparing) {
                // Refresh their screen to show the green panes
                GUIManager.openDuelPreview(target, session);
            }
        }
    }

    private static void startTimeoutIfNecessary(DuelSession session) {
        if (session.isTimeoutActive) return;
        session.isTimeoutActive = true;
        session.timeoutSeconds = 30; // Reset counter

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!session.isPreparing || !session.isActive) {
                    session.isTimeoutActive = false;
                    cancel();
                    return;
                }

                if (session.timeoutSeconds <= 0) {
                    // Force ready
                    if (!session.p1Ready) session.p1Ready = true;
                    if (!session.p2Ready) session.p2Ready = true;

                    session.isPreparing = false;
                    startFinalCountdown(session);
                    cancel();
                    return;
                }

                // Update GUI titles every second
                Player p1 = Bukkit.getPlayer(session.player1);
                Player p2 = Bukkit.getPlayer(session.player2);

                if (p1 != null && !session.p1Ready) {

                    updatePlayerTitle(p1, session);
                }
                if (p2 != null && !session.p2Ready) {
                    updatePlayerTitle(p2, session);
                }

                if (session.timeoutSeconds == 10) {
                    if (p1 != null && !session.p1Ready) MyWolfs.getInstance().sendConfigMessage(p1, "duel_timeout_warning");
                    if (p2 != null && !session.p2Ready) MyWolfs.getInstance().sendConfigMessage(p2, "duel_timeout_warning");
                }

                session.timeoutSeconds--;
            }
        }.runTaskTimer(MyWolfs.getInstance(), 0L, 20L);
    }

    private static void startFinalCountdown(DuelSession session) {
        Player p1 = Bukkit.getPlayer(session.player1);
        Player p2 = Bukkit.getPlayer(session.player2);

        // Force open the Summary GUI for both
        if (p1 != null) GUIManager.openDuelSummary(p1, session);
        if (p2 != null) GUIManager.openDuelSummary(p2, session);

        new BukkitRunnable() {
            int timeLeft = 5;
            @Override
            public void run() {
                if (!session.isActive) {
                    cancel();
                    return;
                }

                if (timeLeft <= 0) {
                    // Close GUIs
                    if (p1 != null) p1.closeInventory();
                    if (p2 != null) p2.closeInventory();

                    // Unfreeze
                    if (p1 != null) unfreezePlayer(p1);
                    if (p2 != null) unfreezePlayer(p2);

                    // Start Combat Logic
                    startCombat(session);
                    cancel();
                    return;
                }

                // Update title (to show countdown)
                if (p1 != null) GUIManager.openDuelSummary(p1, session);
                if (p2 != null) GUIManager.openDuelSummary(p2, session);

                timeLeft--;
            }
        }.runTaskTimer(MyWolfs.getInstance(), 0L, 20L);
    }

    public static void cancelPreparation(DuelSession session, String reason) {
        if (!session.isActive) return;
        session.isActive = false;
        session.isPreparing = false;

        Player p1 = Bukkit.getPlayer(session.player1);
        Player p2 = Bukkit.getPlayer(session.player2);

        if (p1 != null) {
            p1.closeInventory();
            unfreezePlayer(p1);
            MyWolfs.getInstance().sendConfigMessage(p1, reason);
            playerInDuel.remove(session.player1);
        }
        if (p2 != null) {
            p2.closeInventory();
            unfreezePlayer(p2);
            MyWolfs.getInstance().sendConfigMessage(p2, reason);
            playerInDuel.remove(session.player2);
        }
    }
    //endregion

    //region COMBAT LOGIC
    public static void startCombat(DuelSession session) {
        session.isFighting = true;
        createGlowTeams(session);
        for (UUID uuid : session.player1Wolves) {
            Wolf w = (Wolf) Bukkit.getEntity(uuid);
            if (w != null) WolfModeManager.setMode(w, WolfModeManager.Mode.AGGRESSIVE);
        }
        for (UUID uuid : session.player2Wolves) {
            Wolf w = (Wolf) Bukkit.getEntity(uuid);
            if (w != null) WolfModeManager.setMode(w, WolfModeManager.Mode.AGGRESSIVE);
        }

        startCombatTask(session);
    }

    public static void startCombatTask(DuelSession session) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!session.isActive || !session.isFighting) return;

                Player p1 = Bukkit.getPlayer(session.player1);
                Player p2 = Bukkit.getPlayer(session.player2);
                if (p1 == null || p2 == null) {
                    cancel();
                    return;
                }

                for (UUID wolfId : session.player1Wolves) {
                    if (session.ghostPets.contains(wolfId)) continue;
                    Wolf wolf = (Wolf) Bukkit.getEntity(wolfId);
                    if (wolf != null && wolf.isValid() && wolf.getHealth() > 0) {
                        if (wolf.getTarget() == null || !wolf.getTarget().isValid()) {
                            LivingEntity target = findNearestEnemy(wolf, p2, session.player2Supports);
                            if (target != null) wolf.setTarget(target);
                        }
                    }
                }

                for (UUID wolfId : session.player2Wolves) {
                    if (session.ghostPets.contains(wolfId)) continue;
                    Wolf wolf = (Wolf) Bukkit.getEntity(wolfId);
                    if (wolf != null && wolf.isValid() && wolf.getHealth() > 0) {
                        if (wolf.getTarget() == null || !wolf.getTarget().isValid()) {
                            LivingEntity target = findNearestEnemy(wolf, p1, session.player1Supports);
                            if (target != null) wolf.setTarget(target);
                        }
                    }
                }
            }
        }.runTaskTimer(MyWolfs.getInstance(), 0L, 20L);
    }

    private static LivingEntity findNearestEnemy(Wolf wolf, Player enemyPlayer, List<UUID> enemySupports) {
        LivingEntity closest = null;
        double closestDist = Double.MAX_VALUE;

        double distToPlayer = wolf.getLocation().distanceSquared(enemyPlayer.getLocation());
        if (distToPlayer < closestDist) {
            closestDist = distToPlayer;
            closest = enemyPlayer;
        }

        for (Wolf enemyWolf : enemyPlayer.getWorld().getEntitiesByClass(Wolf.class)) {
            if (enemyPlayer.equals(enemyWolf.getOwner())) {
                double distToWolf = wolf.getLocation().distanceSquared(enemyWolf.getLocation());
                if (distToWolf < closestDist) {
                    closestDist = distToWolf;
                    closest = enemyWolf;
                }
            }
        }

        for (UUID supportId : enemySupports) {
            org.bukkit.entity.Entity entity = Bukkit.getEntity(supportId);
            if (entity instanceof LivingEntity support && entity.isValid()) {
                double distToSupport = wolf.getLocation().distanceSquared(support.getLocation());
                if (distToSupport < closestDist) {
                    closestDist = distToSupport;
                    closest = support;
                }
            }
        }

        return closest;
    }

    public static void defeatPet(LivingEntity pet, DuelSession session, String type) {
        // Particles
        pet.getWorld().spawnParticle(org.bukkit.Particle.EXPLOSION, pet.getLocation(), 10);
        pet.getWorld().spawnParticle(org.bukkit.Particle.HEART, pet.getLocation(), 5);

        // Update session lists
        session.ghostPets.add(pet.getUniqueId());
        session.player1Supports.remove(pet.getUniqueId());
        session.player2Supports.remove(pet.getUniqueId());

        // Restore health and send to limbo
        if (pet.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH) != null) {
            pet.setHealth(pet.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        }
        sendToLimbo(pet);

        // Notify Owner
        String ownerUUID = null;
        if (pet instanceof Wolf wolf) {
            ownerUUID = (wolf.getOwner() != null) ? wolf.getOwner().getUniqueId().toString() : null;
        } else {
            ownerUUID = pet.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
        }

        if (ownerUUID != null) {
            Player owner = Bukkit.getPlayer(UUID.fromString(ownerUUID));
            if (owner != null) {
                // Use the specific message based on type
                if (type.equals("WOLF")) {
                    String wolfName = "Wolf";
                    if (pet.customName() != null) {
                        wolfName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(pet.customName());
                    }
                    MyWolfs.getInstance().sendConfigMessage(owner, "duel_wolf_defeated", "%name%", wolfName);
                } else {
                    MyWolfs.getInstance().sendConfigMessage(owner, "duel_support_defeated");
                }
            }
        }
    }

    private static void sendToLimbo(LivingEntity entity) {
        entity.setGravity(false);
        if (entity instanceof Wolf wolf) wolf.setSitting(true);
        if (entity instanceof Fox fox) fox.setSitting(true);

        Location loc = new Location(entity.getWorld(), entity.getX(), 250, entity.getZ());
        entity.teleport(loc);
        entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));
        loc.getChunk().addPluginChunkTicket(MyWolfs.getInstance());
    }

    private static void selectSupports(Player player, DuelSession session, List<UUID> targetList) {
        double searchRadius = MyWolfs.getInstance().getConfig().getInt("settings.duel_wolf_search_radius", 30);
        double radiusSquared = searchRadius * searchRadius;

        // Iterate through all nearby entities
        for (org.bukkit.entity.Entity entity : player.getNearbyEntities(searchRadius, searchRadius, searchRadius)) {
            // Check if the entity has the generic support owner key
            String ownerUUID = entity.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);

            if (ownerUUID != null && ownerUUID.equals(player.getUniqueId().toString())) {
                // It's a support pet owned by the player and within the radius (getNearbyEntities already filters the radius)
                targetList.add(entity.getUniqueId());
                if (entity instanceof org.bukkit.entity.LivingEntity living) {
                    session.savedHealth.put(entity.getUniqueId(), living.getHealth());
                }
            }
        }
    }

    private static void selectWolves(Player player, int maxWolves, DuelSession session, List<UUID> targetList) {
        List<Wolf> wolves = new ArrayList<>();
        double searchRadius = MyWolfs.getInstance().getConfig().getInt("settings.duel_wolf_search_radius", 30);
        double radiusSquared = searchRadius * searchRadius;

        for (Wolf wolf : player.getWorld().getEntitiesByClass(Wolf.class)) {
            if (player.equals(wolf.getOwner()) && wolf.getLocation().distanceSquared(player.getLocation()) <= radiusSquared) {
                wolves.add(wolf);
            }
        }

        wolves.sort(Comparator.comparingDouble(w -> w.getLocation().distanceSquared(player.getLocation())));

        for (int i = 0; i < wolves.size(); i++) {
            Wolf wolf = wolves.get(i);
            session.savedHealth.put(wolf.getUniqueId(), wolf.getHealth());

            if (i < maxWolves) {
                targetList.add(wolf.getUniqueId());
            } else {
                session.ghostPets.add(wolf.getUniqueId());
                // Wait, in the preparation phase, we don't send to limbo yet.
                // We only send to limbo if the duel actually starts.
                // Let's just mark them as ghosts, and we will send them to limbo in startCombat.
            }
        }
    }
    //endregion

    //region END DUEL & RESTORATION
    public static void endDuel(DuelSession session, Player winner, String endReason, String... extraReplacements) {
        if (session == null || !session.isActive) return;
        session.isActive = false;
        cleanupGlowTeams(session);

        Player p1 = Bukkit.getPlayer(session.player1);
        Player p2 = Bukkit.getPlayer(session.player2);

        if (p1 != null && p1.isOnline()) p1.setInvulnerable(true);
        if (p2 != null && p2.isOnline()) p2.setInvulnerable(true);

        if (p1 != null && p1.isOnline()) {
            p1.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 100, 0, false, false));
        }
        if (p2 != null && p2.isOnline()) {
            p2.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 100, 0, false, false));
        }

        Player loser = (winner != null && winner.equals(p1)) ? p2 : p1;
        if (loser != null && loser.isOnline()) {
            org.bukkit.Particle.DustOptions bloodDust = new org.bukkit.Particle.DustOptions(org.bukkit.Color.RED, 1.5f);

            new BukkitRunnable() {
                int ticks = 0;
                @Override
                public void run() {
                    if (ticks >= 80 || loser == null || !loser.isOnline()) {
                        cancel();
                        return;
                    }
                    loser.getWorld().spawnParticle(org.bukkit.Particle.DUST, loser.getLocation().add(0, 1, 0), 30, 0.4, 0.4, 0.4, bloodDust);
                    ticks += 10;
                }
            }.runTaskTimer(MyWolfs.getInstance(), 0L, 10L);
        }

        String loserName = (winner != null && p1 != null && winner.equals(p1)) ? p2.getName() : p1.getName();

        if (winner != null && winner.isOnline()) {
            String[] combinedReplacements = new String[4 + extraReplacements.length];
            combinedReplacements[0] = "%winner%"; combinedReplacements[1] = winner.getName();
            combinedReplacements[2] = "%loser%"; combinedReplacements[3] = loserName;
            System.arraycopy(extraReplacements, 0, combinedReplacements, 4, extraReplacements.length);

            MyWolfs.getInstance().sendConfigMessage(winner, endReason, combinedReplacements);
        }

        if (p1 != null && p2 != null) {
            MyWolfs.getInstance().sendConfigMessage(p1, "duel_teleport_warning");
            MyWolfs.getInstance().sendConfigMessage(p2, "duel_teleport_warning");
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                playerInDuel.remove(session.player1);
                playerInDuel.remove(session.player2);

                if (p1 != null && p1.isOnline()) p1.removePotionEffect(PotionEffectType.LEVITATION);
                if (p2 != null && p2.isOnline()) p2.removePotionEffect(PotionEffectType.LEVITATION);

                if (p1 != null && p1.isOnline()) {
                    DuelManager.allowedTeleports.add(p1.getUniqueId());
                    p1.teleport(session.player1Loc);
                    p1.setHealth(20.0);
                }
                if (p2 != null && p2.isOnline()) {
                    DuelManager.allowedTeleports.add(p2.getUniqueId());
                    p2.teleport(session.player2Loc);
                    p2.setHealth(20.0);
                }

                restorePets(session.player1Wolves, session);
                restorePets(session.player2Wolves, session);
                restorePets(session.ghostPets, session);
                restorePets(session.player1Supports, session);
                restorePets(session.player2Supports, session);
                restorePets(session.ghostPets, session);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (p1 != null && p1.isOnline()) p1.setInvulnerable(false);
                        if (p2 != null && p2.isOnline()) p2.setInvulnerable(false);

                        frozenPlayers.remove(session.player1);
                        frozenPlayers.remove(session.player2);
                    }
                }.runTaskLater(MyWolfs.getInstance(), 60L);
            }
        }.runTaskLater(MyWolfs.getInstance(), 80L);
    }

    private static void restorePets(List<UUID> petList, DuelSession session) {
        for (UUID uuid : petList) {
            org.bukkit.entity.Entity entity = Bukkit.getEntity(uuid);
            if (entity instanceof LivingEntity pet && pet.isValid()) {
                pet.getLocation().getChunk().removePluginChunkTicket(MyWolfs.getInstance());
                resetPetState(pet);

                if (session.savedHealth.containsKey(uuid)) {
                    pet.setHealth(session.savedHealth.get(uuid));
                }

                if (pet instanceof Wolf wolf && wolf.getOwner() instanceof Player owner && owner.isOnline()) {
                    Set<UUID> lockedPlayers = new HashSet<>();
                    lockedPlayers.add(session.player1);
                    lockedPlayers.add(session.player2);
                    postDuelAggroLock.put(wolf.getUniqueId(), lockedPlayers);

                    wolf.setAngry(false);
                    wolf.setTarget(null);
                    wolf.teleport(owner.getLocation());
                } else {
                    // Generic handling for all other supports (Fox, Parrot, etc.)
                    String ownerUUID = pet.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
                    if (ownerUUID != null) {
                        Player owner = Bukkit.getPlayer(UUID.fromString(ownerUUID));
                        if (owner != null && owner.isOnline()) {
                            pet.teleport(owner.getLocation());
                        }
                    }
                }
            }
        }
    }

    public static void resetPetState(LivingEntity pet) {
        pet.setGravity(true);
        if (pet instanceof Wolf wolf) wolf.setSitting(false);
        if (pet instanceof Fox fox) fox.setSitting(false);
        if (pet instanceof org.bukkit.entity.Parrot parrot) parrot.setLeashHolder(null);
        pet.removePotionEffect(PotionEffectType.INVISIBILITY);
        if (pet instanceof Wolf wolf) WolfModeManager.setMode(wolf, WolfModeManager.Mode.NORMAL);
        if (pet instanceof org.bukkit.entity.Mob mob) mob.setTarget(null);
    }

    private static void clearWolfTargets(DuelSession session) {
        List<UUID> allPets = new ArrayList<>();
        allPets.addAll(session.player1Wolves);
        allPets.addAll(session.player2Wolves);
        allPets.addAll(session.ghostPets);
        allPets.addAll(session.player1Supports);
        allPets.addAll(session.player2Supports);

        for (UUID uuid : allPets) {
            org.bukkit.entity.Entity entity = Bukkit.getEntity(uuid);
            if (entity instanceof LivingEntity pet && pet.isValid()) {
                if (pet instanceof org.bukkit.entity.Mob mob) mob.setTarget(null);
                if (pet instanceof Wolf wolf) WolfModeManager.setMode(wolf, WolfModeManager.Mode.NORMAL);
            }
        }
    }
    //endregion

    //region AGGRO LOCK CLEANUP
    public static void startAggroLockCleanupTask() {
        Bukkit.getScheduler().runTaskTimer(MyWolfs.getInstance(), () -> {
            postDuelAggroLock.entrySet().removeIf(entry -> {
                org.bukkit.entity.Entity entity = Bukkit.getEntity(entry.getKey());
                return entity == null || !entity.isValid();
            });
        }, 1200L, 1200L);
    }
    //endregion

    //region GLOW TEAMS
    private static final String TEAM_P1 = "duel_glow_p1_";
    private static final String TEAM_P2 = "duel_glow_p2_";

    private static void createGlowTeams(DuelSession session) {
        org.bukkit.scoreboard.Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String suffix = session.player1.toString().substring(0, 8);

        org.bukkit.scoreboard.Team t1 = board.getTeam(TEAM_P1 + suffix);
        if (t1 != null) t1.unregister();
        t1 = board.registerNewTeam(TEAM_P1 + suffix);
        t1.color(NamedTextColor.RED);

        org.bukkit.scoreboard.Team t2 = board.getTeam(TEAM_P2 + suffix);
        if (t2 != null) t2.unregister();
        t2 = board.registerNewTeam(TEAM_P2 + suffix);
        t2.color(NamedTextColor.BLUE);

        assignGlow(t1, session.player1Wolves);
        assignGlow(t1, session.player1Supports);
        assignGlow(t2, session.player2Wolves);
        assignGlow(t2, session.player2Supports);
    }

    private static void assignGlow(org.bukkit.scoreboard.Team team, List<UUID> entities) {
        for (UUID uuid : entities) {
            if (Bukkit.getEntity(uuid) instanceof LivingEntity living && living.isValid()) {
                team.addEntry(living.getUniqueId().toString());
                living.setGlowing(true);
            }
        }
    }

    private static void cleanupGlowTeams(DuelSession session) {
        org.bukkit.scoreboard.Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String suffix = session.player1.toString().substring(0, 8);

        org.bukkit.scoreboard.Team t1 = board.getTeam(TEAM_P1 + suffix);
        if (t1 != null) t1.unregister();
        org.bukkit.scoreboard.Team t2 = board.getTeam(TEAM_P2 + suffix);
        if (t2 != null) t2.unregister();

        Set<UUID> all = new HashSet<>();
        all.addAll(session.player1Wolves);
        all.addAll(session.player2Wolves);
        all.addAll(session.ghostPets);
        all.addAll(session.player1Supports);
        all.addAll(session.player2Supports);
        all.addAll(session.ghostPets);

        for (UUID uuid : all) {
            if (Bukkit.getEntity(uuid) instanceof LivingEntity living) {
                living.setGlowing(false);
            }
        }
    }
    //endregion

    //region HELPER METHODS
    @SuppressWarnings("deprecation")
    private static void updatePlayerTitle(Player player, DuelSession session) {
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof MyWolfsHolder holder) {
            String type = holder.getGuiType();
            boolean isP1 = session.player1.equals(player.getUniqueId());
            UUID opponentUUID = isP1 ? session.player2 : session.player1;
            Player opponent = Bukkit.getPlayer(opponentUUID);
            String opponentName = opponent != null ? opponent.getName() : "Unknown";

            Component newTitle = null;
            if (type.equals("duel_preview")) {
                newTitle = MyWolfs.getInstance().getConfigComponent("gui_duel_timeout_title",
                        "%opponent%", opponentName, "%time%", String.valueOf(session.timeoutSeconds));
            } else if (type.equals("duel_wolf_list") || type.equals("duel_fox_list")) {
                newTitle = MyWolfs.getInstance().getConfigComponent("gui_duel_list_timeout_title",
                        "%opponent%", opponentName, "%time%", String.valueOf(session.timeoutSeconds));
            }

            if (newTitle != null) {
                player.getOpenInventory().setTitle(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(newTitle));
            }
        }
    }
    //endregion
}