package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class CompanionBuffManager {

    public static void startAllTasks(MyWolfs plugin) {
        startFoxBuffTask(plugin);

        // Future buffs will be started here:
    }

    //region FOX BUFF (Regeneration)
    private static void startFoxBuffTask(MyWolfs plugin) {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    applyFoxAura(player);
                }
            }
        }.runTaskTimer(plugin, 0L, 200L); // Runs every 10 seconds (Regen lasts 6s)
    }

    private static void applyFoxAura(Player player) {
        String playerUUID = player.getUniqueId().toString();

        // 1. Check if the player has a Fox nearby to activate the aura
        boolean isAuraActive = false;
        for (Entity entity : player.getNearbyEntities(16, 16, 16)) {
            if (entity instanceof Fox fox) {
                String foxOwner = fox.getPersistentDataContainer().get(MyWolfs.KEY_FOX_OWNER, PersistentDataType.STRING);
                if (playerUUID.equals(foxOwner)) {
                    isAuraActive = true;
                    break;
                }
            }
        }

        if (!isAuraActive) return;

        // 2. If aura is active, apply Regeneration to ALL nearby owned pets
        for (Entity entity : player.getNearbyEntities(24, 24, 24)) {

            // Apply to Wolves
            if (entity instanceof Wolf wolf) {
                if (player.equals(wolf.getOwner())) { // Wolf uses Bukkit's native owner
                    wolf.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 0, false, true));
                }
            }
            // Apply to Foxes
            else if (entity instanceof Fox fox) {
                String foxOwner = fox.getPersistentDataContainer().get(MyWolfs.KEY_FOX_OWNER, PersistentDataType.STRING);
                if (playerUUID.equals(foxOwner)) { // Fox uses PDC owner
                    fox.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 0, false, true));
                }
            }

        }
    }
    //endregion
}