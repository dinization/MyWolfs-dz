package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class WolfDataManager {

    public static class TopWolf {
        public final String name;
        public final String owner;
        public final String value;

        public TopWolf(String name, String owner, String value) {
            this.name = name;
            this.owner = owner;
            this.value = value;
        }
    }

    public static class TopList {
        public final List<TopWolf> wolves = new ArrayList<>();
    }

    //region SETUP & MIGRATION
    public static void setup() {
        File oldYamlFile = new File(MyWolfs.getInstance().getDataFolder(), "wolves.yml");
        if (oldYamlFile.exists()) {
            migrateFromYaml(oldYamlFile);
        }
    }

    private static void migrateFromYaml(File oldFile) {
        MyWolfs.getInstance().getLogger().info("Migrating wolves data from YAML to SQLite...");
        YamlConfiguration oldConfig = YamlConfiguration.loadConfiguration(oldFile);

        if (!oldConfig.contains("wolves")) {
            oldFile.delete();
            return;
        }

        String sql = "INSERT OR IGNORE INTO wolves (uuid, owner, name, level, xp, kills, rank_health, rank_damage, rank_speed, rank_armor, world, chunk_x, chunk_z, upgrade_item) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (String key : oldConfig.getConfigurationSection("wolves").getKeys(false)) {
                String path = "wolves." + key;

                String owner = oldConfig.getString(path + ".owner");
                String name = oldConfig.getString(path + ".name", "Wolf");
                int level = oldConfig.getInt(path + ".level", 1);
                int xp = oldConfig.getInt(path + ".xp", 0);
                int kills = oldConfig.getInt(path + ".kills", 0);
                String rankHealth = oldConfig.getString(path + ".ranks.health", "C");
                String rankDamage = oldConfig.getString(path + ".ranks.damage", "C");
                String rankSpeed = oldConfig.getString(path + ".ranks.speed", "C");
                String rankArmor = oldConfig.getString(path + ".ranks.armor", "C");
                String world = oldConfig.getString(path + ".world", "world");
                int chunkX = oldConfig.getInt(path + ".chunk_x", 0);
                int chunkZ = oldConfig.getInt(path + ".chunk_z", 0);
                String upgradeItem = oldConfig.getString(path + ".upgrade_item", "DIAMOND");

                pstmt.setString(1, key);
                pstmt.setString(2, owner);
                pstmt.setString(3, name);
                pstmt.setInt(4, level);
                pstmt.setInt(5, xp);
                pstmt.setInt(6, kills);
                pstmt.setString(7, rankHealth);
                pstmt.setString(8, rankDamage);
                pstmt.setString(9, rankSpeed);
                pstmt.setString(10, rankArmor);
                pstmt.setString(11, world);
                pstmt.setInt(12, chunkX);
                pstmt.setInt(13, chunkZ);
                pstmt.setString(14, upgradeItem);
                pstmt.addBatch();
            }

            pstmt.executeBatch();
            MyWolfs.getInstance().getLogger().info("Migration complete! Old YAML file renamed to wolves.yml.old");
            oldFile.renameTo(new File(oldFile.getParent(), "wolves.yml.old"));

        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to migrate wolves.yml to SQL!");
            e.printStackTrace();
        }
    }
    //endregion

    //region SAVE & UPDATE WOLVES
    public static void saveWolf(Wolf wolf, Player owner) {
        String sql = "INSERT OR REPLACE INTO wolves (uuid, owner, name, level, xp, kills, rank_health, rank_damage, rank_speed, rank_armor, world, chunk_x, chunk_z, upgrade_item, variant, stat_health_mult, stat_damage_mult, stat_speed_mult, stat_armor_flat) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            var pdc = wolf.getPersistentDataContainer();
            String uuid = wolf.getUniqueId().toString();

            pstmt.setString(1, uuid);
            pstmt.setString(2, owner.getUniqueId().toString());
            pstmt.setString(3, pdc.getOrDefault(MyWolfs.KEY_WOLF_NAME, PersistentDataType.STRING, "Wolf"));
            pstmt.setInt(4, pdc.getOrDefault(MyWolfs.KEY_LEVEL, PersistentDataType.INTEGER, 1));
            pstmt.setInt(5, pdc.getOrDefault(MyWolfs.KEY_XP, PersistentDataType.INTEGER, 0));
            pstmt.setInt(6, pdc.getOrDefault(MyWolfs.KEY_KILLS, PersistentDataType.INTEGER, 0));
            pstmt.setString(7, pdc.getOrDefault(MyWolfs.KEY_RANK_HEALTH, PersistentDataType.STRING, "C"));
            pstmt.setString(8, pdc.getOrDefault(MyWolfs.KEY_RANK_DAMAGE, PersistentDataType.STRING, "C"));
            pstmt.setString(9, pdc.getOrDefault(MyWolfs.KEY_RANK_SPEED, PersistentDataType.STRING, "C"));
            pstmt.setString(10, pdc.getOrDefault(MyWolfs.KEY_RANK_ARMOR, PersistentDataType.STRING, "C"));
            pstmt.setString(11, wolf.getWorld().getName());
            pstmt.setInt(12, wolf.getLocation().getChunk().getX());
            pstmt.setInt(13, wolf.getLocation().getChunk().getZ());
            pstmt.setString(14, pdc.getOrDefault(MyWolfs.KEY_UPGRADE_ITEM, PersistentDataType.STRING, "DIAMOND"));
            pstmt.setString(15, wolf.getVariant().getKey().getKey()); // e.g., "pale", "woods"
            pstmt.setDouble(16, pdc.getOrDefault(MyWolfs.KEY_STAT_HEALTH_MULT, PersistentDataType.DOUBLE, 1.0));
            pstmt.setDouble(17, pdc.getOrDefault(MyWolfs.KEY_STAT_DAMAGE_MULT, PersistentDataType.DOUBLE, 1.0));
            pstmt.setDouble(18, pdc.getOrDefault(MyWolfs.KEY_STAT_SPEED_MULT, PersistentDataType.DOUBLE, 1.0));
            pstmt.setDouble(19, pdc.getOrDefault(MyWolfs.KEY_STAT_ARMOR_FLAT, PersistentDataType.DOUBLE, 0.0));

            pstmt.executeUpdate();
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to save wolf to SQL!");
            e.printStackTrace();
        }
    }

    public static void updateWolf(Wolf wolf) {
        Player owner = (Player) wolf.getOwner();
        if (owner != null) {
            saveWolf(wolf, owner);
        }
    }
    //endregion

    //region DELETE WOLVES
    public static void deleteWolf(Wolf wolf) {
        deleteWolfById(wolf.getUniqueId());
    }

    public static void deleteWolfById(UUID wolfUUID) {
        DuelManager.clearAggroLock(wolfUUID);

        String sql = "DELETE FROM wolves WHERE uuid = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, wolfUUID.toString());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to delete wolf from SQL!");
            e.printStackTrace();
        }
    }
    //endregion

    //region DATABASE QUERIES (READ)
    public static TopList getTopWolves(String category) {
        TopList topList = new TopList();
        String column = "level";
        if (category.equalsIgnoreCase("kills")) column = "kills";
        else if (category.equalsIgnoreCase("damage")) {
            // Damage was previously a calculated stat. For SQL simplicity, we sort by level or add a damage column.
            // For now, let's assume we order by level if damage is requested (or you can add a damage column to the table).
            column = "level";
        }

        String sql = "SELECT name, owner, " + column + " as val FROM wolves ORDER BY val DESC LIMIT 3";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                String name = rs.getString("name");
                String ownerUUID = rs.getString("owner");
                String ownerName = "Offline";

                if (ownerUUID != null) {
                    org.bukkit.OfflinePlayer p = Bukkit.getOfflinePlayer(UUID.fromString(ownerUUID));
                    if (p.getName() != null) ownerName = p.getName();
                }

                String value = String.valueOf(rs.getInt("val"));
                topList.wolves.add(new TopWolf(name, ownerName, value));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return topList;
    }

    public static List<String> getPlayerWolves(Player player) {
        List<String> uuids = new ArrayList<>();
        String sql = "SELECT uuid FROM wolves WHERE owner = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    uuids.add(rs.getString("uuid"));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return uuids;
    }

    public static int getRPGWolfCount(Player player) {
        String sql = "SELECT COUNT(*) AS count FROM wolves WHERE owner = ? AND level > 0";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("count");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public static boolean isNameTakenInDB(Player player, String name) {
        String sql = "SELECT COUNT(*) AS count FROM wolves WHERE owner = ? AND LOWER(name) = LOWER(?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            pstmt.setString(2, name);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("count") > 0;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
    //endregion

    //region HELPER METHODS FOR COMMANDS
    public static String getWolfUUIDByOwnerAndName(Player player, String name) {
        String sql = "SELECT uuid FROM wolves WHERE owner = ? AND LOWER(name) = LOWER(?)";
        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            pstmt.setString(2, name);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("uuid");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static java.util.Map<String, Object> getWolfDataFromDB(String uuid) {
        String sql = "SELECT * FROM wolves WHERE uuid = ?";
        java.util.Map<String, Object> data = new java.util.HashMap<>();

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, uuid);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    data.put("name", rs.getString("name"));
                    data.put("level", rs.getInt("level"));
                    data.put("xp", rs.getInt("xp"));
                    data.put("kills", rs.getInt("kills"));
                    data.put("rank_health", rs.getString("rank_health"));
                    data.put("rank_damage", rs.getString("rank_damage"));
                    data.put("rank_speed", rs.getString("rank_speed"));
                    data.put("rank_armor", rs.getString("rank_armor"));
                    data.put("world", rs.getString("world"));
                    data.put("upgrade_item", rs.getString("upgrade_item"));
                    data.put("chunk_x", rs.getInt("chunk_x"));
                    data.put("chunk_z", rs.getInt("chunk_z"));
                    data.put("variant", rs.getString("variant"));
                    data.put("stat_health_mult", rs.getDouble("stat_health_mult"));
                    data.put("stat_damage_mult", rs.getDouble("stat_damage_mult"));
                    data.put("stat_speed_mult", rs.getDouble("stat_speed_mult"));
                    data.put("stat_armor_flat", rs.getDouble("stat_armor_flat"));
                    return data;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null; // Not found
    }
    //endregion
}