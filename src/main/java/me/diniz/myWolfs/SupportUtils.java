package me.diniz.myWolfs;

import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

public class SupportUtils {

    //region UNIQUE NAME GENERATOR
    /**
     * Generates a unique name for a support pet based on its type.
     * Example: For a FOX with base name "Fox", it returns "Fox", "Fox-2", etc.
     */
    public static String generateUniqueName(Player owner, String type, String baseName) {
        if (!SupportDataManager.isNameTakenInDB(owner, baseName, type)) {
            return baseName;
        }

        int suffix = 2;
        while (SupportDataManager.isNameTakenInDB(owner, baseName + "-" + suffix, type)) {
            suffix++;
        }

        return baseName + "-" + suffix;
    }
    //endregion

    //region DEATH HANDLING
    /**
     * Handles the cleanup and notification when a support pet dies.
     */
    public static void handleSupportDeath(org.bukkit.entity.Entity entity, org.bukkit.NamespacedKey ownerKey, org.bukkit.NamespacedKey nameKey, String type) {
        var pdc = entity.getPersistentDataContainer();
        String ownerUUID = pdc.get(ownerKey, org.bukkit.persistence.PersistentDataType.STRING);

        if (ownerUUID != null && !ownerUUID.isEmpty()) {
            // 1. Get the pet's name to show in the message
            String petName = pdc.getOrDefault(nameKey, org.bukkit.persistence.PersistentDataType.STRING, "Unknown");

            // 2. Notify the owner
            org.bukkit.entity.Player owner = org.bukkit.Bukkit.getPlayer(java.util.UUID.fromString(ownerUUID));
            if (owner != null && owner.isOnline()) {
                // Format the type (e.g., "FOX" becomes "Fox")
                String formattedType = type.substring(0, 1).toUpperCase() + type.substring(1).toLowerCase();

                MyWolfs.getInstance().sendConfigMessage(owner, "support_died",
                        "%type%", formattedType,
                        "%name%", petName);
            }

            // 3. Delete from the database
            SupportDataManager.deleteSupport(entity.getUniqueId());
        }
    }
    //endregion

    //region VANILLA TAMING HANDLER
    /**
     * Handles the adoption of any mob that uses the vanilla Tameable mechanic (Wolves, Cats, Parrots).
     */
    public static void handleVanillaTaming(org.bukkit.entity.Tameable tameable, String type, org.bukkit.NamespacedKey ownerKey,
                                           org.bukkit.NamespacedKey nameKey, String configLimitPath, String configSuccessPath) {
        org.bukkit.entity.Player owner = (org.bukkit.entity.Player) tameable.getOwner();
        if (owner == null) return;

        // Check if it's already in our plugin (e.g., spawned by admin)
        String ownerUUID = tameable.getPersistentDataContainer().get(ownerKey, org.bukkit.persistence.PersistentDataType.STRING);
        if (ownerUUID != null && !ownerUUID.isEmpty()) return;

        // Check the limit
        int max = MyWolfs.getInstance().getConfig().getInt(configLimitPath, 3);
        int currentCount = SupportDataManager.getSupportCount(owner, type);

        if (currentCount >= max) {
            MyWolfs.getInstance().sendConfigMessage(owner, "support_limit_reached", "%type%", type, "%max%", String.valueOf(max));
            return;
        }

        // Generate unique name
        String baseName = type.substring(0, 1).toUpperCase() + type.substring(1).toLowerCase();
        String uniqueName = generateUniqueName(owner, type, baseName);

        // Set PDC
        var pdc = tameable.getPersistentDataContainer();
        pdc.set(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING, owner.getUniqueId().toString());
        pdc.set(MyWolfs.KEY_SUPPORT_NAME, PersistentDataType.STRING, uniqueName);

        // Set visual name
        tameable.customName(net.kyori.adventure.text.Component.text(uniqueName));
        tameable.setCustomNameVisible(true);

        // Save to DB
        SupportDataManager.saveSupport((org.bukkit.entity.Entity) tameable, owner.getUniqueId(), type);

        // Send success message
        MyWolfs.getInstance().sendConfigMessage(owner, configSuccessPath, "%name%", uniqueName);
    }
    //endregion
}