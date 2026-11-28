package me.diniz.myWolfs;

import java.io.File;
import java.sql.*;

public class DatabaseManager {

    private static Connection connection;

    public static void setup() {
        File dataFolder = MyWolfs.getInstance().getDataFolder();
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        File dbFile = new File(dataFolder, "mywolfs.db");

        try {
            // Define the SQLite connection URL
            String url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
            connection = DriverManager.getConnection(url);

            MyWolfs.getInstance().getLogger().info("Connected to SQLite database.");

            createTables();
            try (java.sql.Statement stmt = connection.createStatement()) {
                try {
                    stmt.execute("ALTER TABLE wolves ADD COLUMN is_legacy INTEGER DEFAULT 0");
                } catch (SQLException ignored) {}
            }
            migrateFoxesFromYaml();
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Could not connect to SQLite database!");
            e.printStackTrace();
        }
    }

    private static void createTables() {
        // SQL statement to create the wolves table
        String wolvesTable = "CREATE TABLE IF NOT EXISTS wolves (" +
                "uuid TEXT PRIMARY KEY," +
                "owner TEXT NOT NULL," +
                "name TEXT NOT NULL," +
                "level INTEGER NOT NULL," +
                "xp INTEGER NOT NULL," +
                "kills INTEGER NOT NULL," +
                "rank_health TEXT," +
                "rank_damage TEXT," +
                "rank_speed TEXT," +
                "rank_armor TEXT," +
                "world TEXT," +
                "chunk_x INTEGER," +
                "chunk_z INTEGER," +
                "upgrade_item TEXT," +
                "variant TEXT," +
                "stat_health_mult REAL," +
                "stat_damage_mult REAL," +
                "stat_speed_mult REAL," +
                "stat_armor_flat REAL," +
                "is_legacy INTEGER DEFAULT 0" +
                ");";
        // SQL statement to create the supports table
        String supportsTable = "CREATE TABLE IF NOT EXISTS supports (" +
                "uuid TEXT PRIMARY KEY," +
                "owner TEXT NOT NULL," +
                "name TEXT NOT NULL," +
                "type TEXT NOT NULL," +
                "world TEXT," +
                "chunk_x INTEGER," +
                "chunk_z INTEGER," +
                "data TEXT" + //JSON
                ");";

        try (Statement stmt = connection.createStatement()) {
            stmt.execute(wolvesTable);
            stmt.execute(supportsTable);
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Could not create database tables!");
            e.printStackTrace();
        }
    }

    public static Connection getConnection() {
        return connection;
    }

    public static void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                MyWolfs.getInstance().getLogger().info("SQLite database connection closed.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void migrateFoxesFromYaml() {
        java.io.File oldFile = new java.io.File(MyWolfs.getInstance().getDataFolder(), "foxes.yml");
        if (!oldFile.exists()) return; // Nothing to migrate

        MyWolfs.getInstance().getLogger().info("Migrating foxes from YAML to the new 'supports' table...");
        org.bukkit.configuration.file.YamlConfiguration oldConfig = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(oldFile);

        if (!oldConfig.contains("foxes")) {
            oldFile.delete(); // Empty or corrupted file, delete it
            return;
        }

        String sql = "INSERT OR IGNORE INTO supports (uuid, owner, name, type, world, chunk_x, chunk_z, data) VALUES (?, ?, ?, 'FOX', ?, ?, ?, '{}')";

        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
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

            MyWolfs.getInstance().getLogger().info("Foxes migration complete! Renaming foxes.yml to foxes.yml.old");
            oldFile.renameTo(new java.io.File(oldFile.getParent(), "foxes.yml.old"));
        } catch (SQLException e) {
            MyWolfs.getInstance().getLogger().severe("Failed to migrate foxes.yml to supports table!");
            e.printStackTrace();
        }
    }
}