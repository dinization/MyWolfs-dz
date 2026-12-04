package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class CompanionBuffManager {

    public static void startAllTasks(MyWolfs plugin) {
        startCompanionTask(plugin);
    }

    //region COMPANION TASK (Auras, Goals, Migrations)
    /**
     * This task was originally created to apply the Fox aura.
     * However, it is convenient to run all periodic companion checks here
     * (aura buffs, goal cleanup, and legacy data migration) to avoid creating
     * multiple tasks that would iterate over the same players.
     */
    private static void startCompanionTask(MyWolfs plugin) {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    // 1. Apply Fox Regeneration Aura
                    applyFoxAura(player);

                    // 2. Remove the Shoulder Goal from Parrots
                    cleanupParrotGoals(player);

                    // 3. Migrate Legacy Fox PDC Keys (Lazy Migration)
                    migrateLegacyFoxes(player);
                }
            }
        }.runTaskTimer(plugin, 0L, 200L); // Runs every 10 seconds
    }
    //endregion

    //region FOX AURA
    private static void applyFoxAura(Player player) {
        String playerUUID = player.getUniqueId().toString();

        // 1. Check if the player has a Fox nearby to activate the aura
        boolean isAuraActive = false;
        for (Entity entity : player.getNearbyEntities(16, 16, 16)) {
            if (entity instanceof Fox fox) {
                String foxOwner = fox.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
                if (playerUUID.equals(foxOwner)) {
                    isAuraActive = true;
                    break;
                }
            }
        }

        if (!isAuraActive) return;

        // 2. If aura is active, apply Regeneration to ALL nearby owned pets
        for (Entity entity : player.getNearbyEntities(24, 24, 24)) {
            if (entity instanceof Wolf wolf) {
                if (player.equals(wolf.getOwner())) {
                    wolf.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 0, false, true));
                }
            } else if (entity instanceof Fox || entity instanceof Parrot) {
                String supportOwner = entity.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
                if (playerUUID.equals(supportOwner)) {
                    if (entity instanceof org.bukkit.entity.LivingEntity living) {
                        living.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 0, false, true));
                    }
                }
            }
        }
    }
    //endregion

    //region PARROT GOAL CLEANUP
    /**
     * Removes the vanilla goal that makes parrots fly to the player's shoulder.
     * This prevents issues during duels and commands.
     */
    private static void cleanupParrotGoals(Player player) {
        for (Entity entity : player.getNearbyEntities(32, 32, 32)) {
            if (entity instanceof Parrot parrot) {
                String ownerUUID = parrot.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
                if (player.getUniqueId().toString().equals(ownerUUID)) {
                    if (parrot instanceof org.bukkit.entity.Mob mob) {
                        try {
                            org.bukkit.Bukkit.getMobGoals().removeGoal((org.bukkit.entity.Parrot) mob, com.destroystokyo.paper.entity.ai.VanillaGoal.PARROT_LAND_ON_OWNERS_SHOULDER);
                        } catch (Exception ignored) {}
                    }
                }
            }
        }
    }
    //endregion

    //region LEGACY FOX MIGRATION
    /**
     * Lazy migration: Checks nearby foxes for old PDC keys and converts them to the new generic keys.
     * We do this here because it's a cheap check, and we avoid using the heavy EntitiesLoadEvent globally.
     */
    private static void migrateLegacyFoxes(Player player) {
        for (Entity entity : player.getNearbyEntities(32, 32, 32)) {
            if (entity instanceof Fox fox) {
                var pdc = fox.getPersistentDataContainer();

                // Check for the old key
                if (pdc.has(MyWolfs.KEY_FOX_OWNER, PersistentDataType.STRING)) {
                    String ownerUUID = pdc.get(MyWolfs.KEY_FOX_OWNER, PersistentDataType.STRING);
                    String foxName = pdc.get(MyWolfs.KEY_FOX_NAME, PersistentDataType.STRING);

                    // Copy to new generic keys
                    if (ownerUUID != null) pdc.set(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING, ownerUUID);
                    if (foxName != null) pdc.set(MyWolfs.KEY_SUPPORT_NAME, PersistentDataType.STRING, foxName);

                    // Remove old keys
                    pdc.remove(MyWolfs.KEY_FOX_OWNER);
                    pdc.remove(MyWolfs.KEY_FOX_NAME);

                    MyWolfs.getInstance().getLogger().info("Lazily migrated legacy Fox PDC for " + fox.getUniqueId());
                }
            }
        }
    }
    //endregion
}