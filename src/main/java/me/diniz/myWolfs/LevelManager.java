package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

public class LevelManager implements Listener {

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity deadMob = event.getEntity();
        Player killer = deadMob.getKiller();

        if (killer == null) return;

        String lastAttackerUUID = deadMob.getPersistentDataContainer().getOrDefault(
                MyWolfs.KEY_LAST_ATTACKER, PersistentDataType.STRING, "none"
        );

        if (lastAttackerUUID.equals("none")) return;

        Wolf killerWolf = null;
        try {
            UUID wolfId = UUID.fromString(lastAttackerUUID);
            Entity entity = Bukkit.getEntity(wolfId);
            if (entity instanceof Wolf wolf && wolf.isTamed() && killer.equals(wolf.getOwner())) {
                killerWolf = wolf;
            }
        } catch (IllegalArgumentException e) {
            return;
        }

        if (killerWolf == null) return;

        var pdc = killerWolf.getPersistentDataContainer();
        int currentKills = pdc.getOrDefault(MyWolfs.KEY_KILLS, PersistentDataType.INTEGER, 0);
        pdc.set(MyWolfs.KEY_KILLS, PersistentDataType.INTEGER, currentKills + 1);
        int currentXp = pdc.getOrDefault(MyWolfs.KEY_XP, PersistentDataType.INTEGER, 0);
        int currentLevel = pdc.getOrDefault(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, 1);
        if (currentLevel <= 0) return;

        // Check if the dead mob was marked by a parrot
        String markedByParrotUUID = deadMob.getPersistentDataContainer().get(MyWolfs.KEY_MARKED_BY, PersistentDataType.STRING);
        boolean isMarked = markedByParrotUUID != null;

        // --- XP based on mob type ---
        String mobType = deadMob.getType().name();
        int xpGained = MyWolfs.getInstance().getConfig().getInt("mob_xp." + mobType,
                MyWolfs.getInstance().getConfig().getInt("mob_xp.DEFAULT", 10));

        // Apply XP multiplier if the mob was marked
        if (isMarked) {
            // Get parrot tier to determine multiplier
            double multiplier = 1.5;
            Entity parrotEntity = Bukkit.getEntity(UUID.fromString(markedByParrotUUID));
            if (parrotEntity instanceof Parrot parrot) {
                int tier = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_TIER, PersistentDataType.INTEGER, 1);
                if (tier >= 5) {
                    multiplier = 2.0;
                }
            }

            xpGained = (int) (xpGained * multiplier);

            // Grant an assist to the parrot and check for tier upgrade
            if (parrotEntity instanceof Parrot parrot) {
                int currentAssists = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_ASSISTS, PersistentDataType.INTEGER, 0);
                int newAssists = currentAssists + 1;
                parrot.getPersistentDataContainer().set(MyWolfs.KEY_PARROT_ASSISTS, PersistentDataType.INTEGER, newAssists);

                checkTierUpgrade(parrot, newAssists);
            }

            // Clear the mark from the dead mob
            ParrotAbilityManager.clearMark(deadMob.getUniqueId());
        }

        int newXp = currentXp + xpGained;

        // --- XP curve ---
        double baseXpRequired = MyWolfs.getInstance().getConfig().getDouble("leveling.base_xp_required", 100);
        double exponent = MyWolfs.getInstance().getConfig().getDouble("leveling.exponent", 1.5);

        int xpRequiredForNextLevel = (int) (Math.pow(currentLevel, exponent) * baseXpRequired);

        if (newXp >= xpRequiredForNextLevel) {
            newXp -= xpRequiredForNextLevel;
            currentLevel++;

            pdc.set(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, currentLevel);
            WolfStatsManager.applyStats(killerWolf);

            MyWolfs.getInstance().sendConfigMessage(killer, "level_up", "%level%", String.valueOf(currentLevel));

            String officialName = pdc.getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf");
            killerWolf.customName(net.kyori.adventure.text.Component.text((officialName + " (Lv." + currentLevel + ")")));
        }

        pdc.set(MyWolfs.KEY_XP, PersistentDataType.INTEGER, newXp);
        WolfDataManager.updateWolf(killerWolf);
    }

    // Checks if the parrot has reached the assists required for the next tier
    private void checkTierUpgrade(Parrot parrot, int assists) {
        int currentTier = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_TIER, PersistentDataType.INTEGER, 1);
        if (currentTier >= 5) return; // Max tier reached

        int nextTierRequirement = ParrotAbilityManager.TIER_REQUIREMENTS[currentTier];

        if (assists >= nextTierRequirement) {
            int newTier = currentTier + 1;
            parrot.getPersistentDataContainer().set(MyWolfs.KEY_PARROT_TIER, PersistentDataType.INTEGER, newTier);

            // [NEW] Update display name
            String parrotName = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_SUPPORT_NAME, PersistentDataType.STRING, "Parrot");
            parrot.customName(SupportUtils.getParrotDisplayName(parrotName, newTier));

            // Notify the owner
            String ownerUUID = parrot.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
            if (ownerUUID != null) {
                Player owner = Bukkit.getPlayer(UUID.fromString(ownerUUID));
                if (owner != null) {
                    MyWolfs.getInstance().sendConfigMessage(owner, "parrot_tier_up",
                            "%name%", parrotName,
                            "%tier%", String.valueOf(newTier));
                }
                SupportDataManager.saveSupport(parrot, UUID.fromString(ownerUUID), "PARROT");
            }
        }
    }

    @EventHandler
    public void onWolfDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Wolf wolf && wolf.isTamed()) {
            WolfDataManager.deleteWolf(wolf);
        }
    }
}