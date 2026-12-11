package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class ParrotAbilityManager {

    // In-memory tracking of marked entities: EntityUUID -> ExpireTime
    private static final Map<UUID, Long> markedEntities = new HashMap<>();

    // Tier configurations: {Duration, Radius, DamageBonus}
    // Tiers: 1, 2, 3, 4, 5
    public static final int[] TIER_DURATIONS = {15, 18, 22, 26, 30};
    public static final int[] TIER_RADII = {20, 24, 28, 32, 36};
    public static final double[] TIER_DAMAGE_BONUSES = {0.15, 0.18, 0.21, 0.25, 0.30};

    // Assistances required to reach the next tier
    public static final int[] TIER_REQUIREMENTS = {0, 100, 500, 1500, 4000};

    public static void startTask(MyWolfs plugin) {
        new BukkitRunnable() {
            @Override
            public void run() {
                // 1. Clean up expired marks
                cleanupExpiredMarks();

                // 2. Iterate through online players and their parrots
                for (Player player : Bukkit.getOnlinePlayers()) {
                    // Find the player's parrots
                    for (Parrot parrot : player.getWorld().getEntitiesByClass(Parrot.class)) {
                        String ownerUUID = parrot.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
                        if (player.getUniqueId().toString().equals(ownerUUID)) {
                            processParrotMarking(player, parrot);
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 200L); // Runs every 10 seconds

        // ADD particles on marked enemies
        new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID entityUUID : markedEntities.keySet()) {
                    Entity entity = Bukkit.getEntity(entityUUID);
                    if (entity != null && entity.isValid()) {
                        // Fire particles
                        entity.getWorld().spawnParticle(Particle.FLAME, entity.getLocation().add(0, 1, 0), 3, 0.2, 0.2, 0.2, 0.01);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 5L); // Runs every 5 ticks
    }

    private static void cleanupExpiredMarks() {
        long now = System.currentTimeMillis();
        markedEntities.entrySet().removeIf(entry -> {
            if (entry.getValue() < now) {
                // Time expired, remove the KEY_MARKED_BY from the entity
                Entity entity = Bukkit.getEntity(entry.getKey());
                if (entity != null && entity.isValid()) {
                    entity.getPersistentDataContainer().remove(MyWolfs.KEY_MARKED_BY);
                    // If it's a mob, remove the glowing effect (if applied)
                    if (entity instanceof LivingEntity living) {
                        living.removePotionEffect(PotionEffectType.GLOWING);
                    }
                }
                return true;
            }
            return false;
        });
    }

    private static void processParrotMarking(Player player, Parrot parrot) {
        // Check if the parrot is in marking mode
        int isMarking = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_MARKING, PersistentDataType.INTEGER, 0);
        if (isMarking == 0) return;

        // Get the parrot's tier (default 1)
        int tier = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_TIER, PersistentDataType.INTEGER, 1);

        // If the parrot already has an active mark, skip
        UUID currentMark = getMarkedTargetByParrot(parrot.getUniqueId());
        if (currentMark != null) return;

        int radius = TIER_RADII[tier - 1];
        int duration = TIER_DURATIONS[tier - 1];

        // Check if the player is in a duel
        DuelManager.DuelSession session = DuelManager.getSession(player);
        LivingEntity target = null;

        if (session != null && session.isFighting) {
            // PvP Mode: Find an opponent's pet
            target = findOpponentPet(player, session, radius);
        } else {
            // PvE Mode: Find a Monster
            target = findMonster(player, radius);
        }

        if (target != null) {
            applyMark(target, parrot.getUniqueId(), duration, session != null);
        }
    }

    private static LivingEntity findMonster(Player player, int radius) {
        List<LivingEntity> validTargets = new ArrayList<>();

        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof Monster monster && monster.isValid()) {
                if (!monster.getPersistentDataContainer().has(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING)) {
                    validTargets.add(monster);
                }
            }
        }

        if (validTargets.isEmpty()) return null;

        Random random = new Random();
        return validTargets.get(random.nextInt(validTargets.size()));
    }

    private static LivingEntity findOpponentPet(Player player, DuelManager.DuelSession session, int radius) {
        boolean isP1 = session.player1.equals(player.getUniqueId());
        List<UUID> enemyPets = new ArrayList<>();

        if (isP1) {
            enemyPets.addAll(session.player2Wolves);
            enemyPets.addAll(session.player2Foxes);
            enemyPets.addAll(session.player2Parrots);
        } else {
            enemyPets.addAll(session.player1Wolves);
            enemyPets.addAll(session.player1Foxes);
            enemyPets.addAll(session.player1Parrots);
        }

        List<LivingEntity> validTargets = new ArrayList<>();

        for (UUID petUUID : enemyPets) {
            Entity pet = Bukkit.getEntity(petUUID);
            if (pet instanceof LivingEntity living && living.isValid() && !session.ghostPets.contains(petUUID)) {
                if (living.getLocation().distanceSquared(player.getLocation()) <= radius * radius) {
                    if (!living.getPersistentDataContainer().has(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING)) {
                        validTargets.add(living);
                    }
                }
            }
        }

        if (validTargets.isEmpty()) return null;
        Random random = new Random();
        return validTargets.get(random.nextInt(validTargets.size()));
    }

    private static void applyMark(LivingEntity target, UUID parrotUUID, int duration, boolean isDuel) {
        // Apply PDC key
        target.getPersistentDataContainer().set(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING, parrotUUID.toString());
        markedEntities.put(target.getUniqueId(), System.currentTimeMillis() + (duration * 1000L));

        if (!isDuel) {
            // ADD Glow
            target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, duration * 20, 0, false, false));
        }
    }

    public static UUID getMarkedTargetByParrot(UUID parrotUUID) {
        for (Map.Entry<UUID, Long> entry : markedEntities.entrySet()) {
            Entity entity = Bukkit.getEntity(entry.getKey());
            if (entity != null) {
                String markedBy = entity.getPersistentDataContainer().get(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING);
                if (markedBy != null && markedBy.equals(parrotUUID.toString())) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    public static boolean isMarked(UUID entityUUID) {
        return markedEntities.containsKey(entityUUID) && markedEntities.get(entityUUID) > System.currentTimeMillis();
    }

    public static double getDamageBonusForEntity(UUID entityUUID) {
        Entity entity = Bukkit.getEntity(entityUUID);
        if (entity == null) return 0.0;

        String parrotUUIDStr = entity.getPersistentDataContainer().get(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING);
        if (parrotUUIDStr == null) return 0.0;

        Entity parrot = Bukkit.getEntity(UUID.fromString(parrotUUIDStr));
        if (parrot != null) {
            int tier = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_TIER, PersistentDataType.INTEGER, 1);
            return TIER_DAMAGE_BONUSES[tier - 1];
        }
        return 0.0;
    }

    public static void clearMark(UUID entityUUID) {
        markedEntities.remove(entityUUID);
        Entity entity = Bukkit.getEntity(entityUUID);
        if (entity != null && entity.isValid()) {
            entity.getPersistentDataContainer().remove(MyWolfs.KEY_MARKED_BY);
            if (entity instanceof LivingEntity living) {
                living.removePotionEffect(PotionEffectType.GLOWING);
            }
        }
    }
}