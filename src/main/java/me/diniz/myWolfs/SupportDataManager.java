package me.diniz.myWolfs;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

public class SupportDataManager {

    // Gson converts Java Objects to JSON and vice-versa
    private static final Gson gson = new Gson();
    // Defines the type of data we expect to read from the database (a Map with String keys)
    private static final Type mapType = new TypeToken<Map<String, Object>>(){}.getType();

    //region SAVE & UPDATE
    public static void saveSupport(Entity support, UUID ownerUUID, String type) {
        String sql = "INSERT OR REPLACE INTO supports (uuid, owner, name, type, world, chunk_x, chunk_z, data) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            String uuid = support.getUniqueId().toString();
            String name = "Pet";

            // Gets the correct name depending on the type
            if (type.equals("FOX")) {
                name = support.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_FOX_NAME, PersistentDataType.STRING, "Fox");
            } else if (type.equals("PARROT")) {
                name = support.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_NAME, PersistentDataType.STRING, "Parrot");
            }

            pstmt.setString(1, uuid);
            pstmt.setString(2, ownerUUID.toString());
            pstmt.setString(3, name);
            pstmt.setString(4, type);
            pstmt.setString(5, support.getWorld().getName());
            pstmt.setInt(6, support.getLocation().getChunk().getX());
            pstmt.setInt(7, support.getLocation().getChunk().getZ());

            // Read existing JSON from DB to avoid overwriting it
            Map<String, Object> existingData = getExtraData(uuid);
            pstmt.setString(8, gson.toJson(existingData));

            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void updateSupport(Entity support, String type) {
        UUID ownerUUID = null;

        if (type.equals("FOX")) {
            String ownerStr = support.getPersistentDataContainer().get(MyWolfs.KEY_FOX_OWNER, PersistentDataType.STRING);
            if (ownerStr != null) ownerUUID = UUID.fromString(ownerStr);
        } else if (type.equals("PARROT")) {
            String ownerStr = support.getPersistentDataContainer().get(MyWolfs.KEY_PARROT_OWNER, PersistentDataType.STRING);
            if (ownerStr != null) ownerUUID = UUID.fromString(ownerStr);
        }

        if (ownerUUID != null) {
            saveSupport(support, ownerUUID, type);
        }
    }
    //endregion

    //region JSON DATA HANDLING
    /**
     * Reads the JSON text from the database and converts it into a Java Map.
     */
    public static Map<String, Object> getExtraData(String uuid) {
        String sql = "SELECT data FROM supports WHERE uuid = ?";
        Connection conn = DatabaseManager.getConnection();

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, uuid);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    String json = rs.getString("data");
                    if (json != null && !json.isEmpty()) {
                        return gson.fromJson(json, mapType);
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return new HashMap<>();
    }

    /**
     * Converts a Java Map into a JSON text and updates the database.
     */
    public static void saveExtraData(String uuid, Map<String, Object> data) {
        String sql = "UPDATE supports SET data = ? WHERE uuid = ?";
        Connection conn = DatabaseManager.getConnection();

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            String json = gson.toJson(data);
            pstmt.setString(1, json);
            pstmt.setString(2, uuid);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    //endregion

    //region QUERIES
    public static List<String> getPlayerSupports(Player player, String type) {
        List<String> uuids = new ArrayList<>();
        String sql = "SELECT uuid FROM supports WHERE owner = ? AND type = ?";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            pstmt.setString(2, type);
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

    public static int getSupportCount(Player player, String type) {
        String sql = "SELECT COUNT(*) AS count FROM supports WHERE owner = ? AND type = ?";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            pstmt.setString(2, type);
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

    public static boolean isNameTakenInDB(Player player, String name, String type) {
        String sql = "SELECT COUNT(*) AS count FROM supports WHERE owner = ? AND LOWER(name) = LOWER(?) AND type = ?";

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            pstmt.setString(2, name);
            pstmt.setString(3, type);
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
    public static String getSupportUUIDByOwnerAndName(Player player, String name, String type) {
        String sql = "SELECT uuid FROM supports WHERE owner = ? AND LOWER(name) = LOWER(?) AND type = ?";
        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, player.getUniqueId().toString());
            pstmt.setString(2, name);
            pstmt.setString(3, type);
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

    public static Map<String, Object> getSupportDataFromDB(String uuid) {
        String sql = "SELECT * FROM supports WHERE uuid = ?";
        Map<String, Object> data = new HashMap<>();

        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, uuid);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    data.put("name", rs.getString("name"));
                    data.put("type", rs.getString("type"));
                    data.put("world", rs.getString("world"));
                    data.put("chunk_x", rs.getInt("chunk_x"));
                    data.put("chunk_z", rs.getInt("chunk_z"));
                    data.put("data", rs.getString("data")); // Raw JSON string
                    return data;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
    //endregion

    //region DELETE
    public static void deleteSupport(UUID uuid) {
        String sql = "DELETE FROM supports WHERE uuid = ?";
        Connection conn = DatabaseManager.getConnection();
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, uuid.toString());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    //endregion
}