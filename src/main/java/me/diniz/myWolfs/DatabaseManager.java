package me.diniz.myWolfs;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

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
                "is_legacy INTEGER DEFAULT 0" + // [NOVO]
                ");";
        // SQL statement to create the foxes table
        String foxesTable = "CREATE TABLE IF NOT EXISTS foxes (" +
                "uuid TEXT PRIMARY KEY," +
                "owner TEXT NOT NULL," +
                "name TEXT NOT NULL," +
                "world TEXT," +
                "chunk_x INTEGER," +
                "chunk_z INTEGER" +
                ");";

        try (Statement stmt = connection.createStatement()) {
            stmt.execute(wolvesTable);
            stmt.execute(foxesTable);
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
}