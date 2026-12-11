package me.diniz.myWolfs;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;

public class CombatListener implements Listener {

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        // Checks if attacker is a wolf
        if (event.getDamager() instanceof Wolf wolf) {
            // Checks if its tamed
            if (wolf.isTamed()) {
                // Saves wolf's UUID in the attacked mob's PDC
                // Only last wolf to hit is counted
                event.getEntity().getPersistentDataContainer().set(
                        MyWolfs.KEY_LAST_ATTACKER,
                        PersistentDataType.STRING,
                        wolf.getUniqueId().toString()
                );
            }
        }
    }

    @EventHandler
    public void onWolfFriendlyFire(EntityDamageByEntityEvent event) {
        // 1. Check if the setting is disabled in config
        if (MyWolfs.getInstance().getConfig().getBoolean("settings.wolf_friendly_fire", false)) {
            return;
        }

        // 2. Check if the attacker is a player
        if (!(event.getDamager() instanceof Player player)) return;

        // 3. Check if the damaged entity is a Wolf
        if (!(event.getEntity() instanceof Wolf wolf)) return;

        // 4. If the player is the owner of the wolf, cancel the damage
        if (player.equals(wolf.getOwner())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMarkedDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        Entity entity = event.getEntity();

        // Check if the entity is marked by a parrot
        String parrotUUIDStr = entity.getPersistentDataContainer().get(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING);
        if (parrotUUIDStr == null) return;

        // Get the damage bonus based on the parrot's tier
        double bonus = ParrotAbilityManager.getDamageBonusForEntity(entity.getUniqueId());
        if (bonus <= 0) return;

        // Apply the bonus to the final damage
        double originalDamage = event.getDamage();
        event.setDamage(originalDamage * (1.0 + bonus));
    }
}