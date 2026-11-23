package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FoxDataManager {

    //region SETUP & MIGRATION
    public static void setup() {
        File oldYamlFile = new File(MyWolfs.getInstance().getDataFolder(), "foxes.yml");
        if (oldYamlFile.exists()) {
            migrateFromYaml(oldYamlFile);
        }
    }

    private static void migrateFromYaml(File oldFile) {
        YamlConfiguration oldConfig = YamlConfiguration.loadConfiguration(oldFile);

        if (!oldConfig.contains("foxes")) {
            oldFile.delete();
            return;
        }
        MyWolfs.getInstance().getLogger().info("Migrating foxes data from YAML to SQLite...");

        String sql = "INSERT OR IGNORE INTO foxes (uuid, owner, name, world, chunk_x, chunk_z) VALUES (?, ?, ?, ?, ?, ?)";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (String key : oldConfig.getConfigurationSection("foxes").getKeys(false)) {
                String path = "foxes." + key;

                String owner = oldConfig.getString(path + ".owner");
                String name = oldConfig.getString(path + ".name", "Fox");
                String world = oldConfig.getString(path + ".world", "world");
                int chunkX = oldConfig.getInt(path + ".chunk_x", 0);
                int chunkZ = oldConfig.getInt(path + ".chunk_z", 0);

                pstmt.setString(1, key);
                pstmt.setString(2, owner);
                pstmt.setString(3, name);
                pstmt.setString(4, world);
                pstmt.setInt(5, chunkX);
                pstmt.setInt(6, chunkZ);
                pstmt.addBatch();
            }
            pstmt.executeBatch();
            MyWolfs.getInstance().getLogger().info("Migration complete! Old YAML file renamed to foxes.yml.old");
            oldFile.renameTo(new File(oldFile.getParent(), "foxes.yml.old"));
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to migrate foxes.yml to SQL!");
            e.printStackTrace();
        }
    }
    //endregion

    //region SAVE & UPDATE
    public static void saveFox(Fox fox, UUID ownerUUID) {
        String sql = "INSERT OR REPLACE INTO foxes (uuid, owner, name, world, chunk_x, chunk_z) VALUES (?, ?, ?, ?, ?, ?)";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            var pdc = fox.getPersistentDataContainer();
            String uuid = fox.getUniqueId().toString();

            pstmt.setString(1, uuid);
            pstmt.setString(2, ownerUUID.toString());
            pstmt.setString(3, pdc.getOrDefault(MyWolfs.KEY_FOX_NAME, PersistentDataType.STRING, "Fox"));
            pstmt.setString(4, fox.getWorld().getName());
            pstmt.setInt(5, fox.getLocation().getChunk().getX());
            pstmt.setInt(6, fox.getLocation().getChunk().getZ());

            pstmt.executeUpdate();
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to save fox to SQL!");
            e.printStackTrace();
        }
    }

    public static void updateFox(Fox fox) {
        String uuid = fox.getUniqueId().toString();
        String sql = "SELECT owner FROM foxes WHERE uuid = ?";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, uuid);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    String ownerUUID = rs.getString("owner");
                    if (ownerUUID != null && !ownerUUID.isEmpty()) {
                        saveFox(fox, UUID.fromString(ownerUUID));
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    //endregion

    //region DELETE
    public static void deleteFox(Fox fox) {
        deleteFoxById(fox.getUniqueId());
    }

    public static void deleteFoxById(UUID foxUUID) {
        String sql = "DELETE FROM foxes WHERE uuid = ?";
        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, foxUUID.toString());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to delete fox from SQL!");
            e.printStackTrace();
        }
    }
    //endregion

    //region DATABASE QUERIES
    public static List<String> getPlayerFoxes(Player player) {
        List<String> uuids = new ArrayList<>();
        String sql = "SELECT uuid FROM foxes WHERE owner = ?";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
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

    public static int getFoxCount(Player player) {
        String sql = "SELECT COUNT(*) AS count FROM foxes WHERE owner = ?";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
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
        String sql = "SELECT COUNT(*) AS count FROM foxes WHERE owner = ? AND LOWER(name) = LOWER(?)";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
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
    public static String getFoxUUIDByOwnerAndName(Player player, String name) {
        String sql = "SELECT uuid FROM foxes WHERE owner = ? AND LOWER(name) = LOWER(?)";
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

    public static java.util.Map<String, Object> getFoxDataFromDB(String uuid) {
        String sql = "SELECT * FROM foxes WHERE uuid = ?";
        java.util.Map<String, Object> data = new java.util.HashMap<>();

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, uuid);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    data.put("name", rs.getString("name"));
                    data.put("world", rs.getString("world"));
                    data.put("chunk_x", rs.getInt("chunk_x"));
                    data.put("chunk_z", rs.getInt("chunk_z"));
                    return data;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
    //endregion
}