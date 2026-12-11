package me.diniz.myWolfs;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public final class MyWolfs extends JavaPlugin {

    // Keys
    public static NamespacedKey KEY_LEVEL;
    public static NamespacedKey KEY_XP;
    public static NamespacedKey KEY_KILLS;
    public static NamespacedKey KEY_RANK_HEALTH;
    public static NamespacedKey KEY_RANK_DAMAGE;
    public static NamespacedKey KEY_RANK_SPEED;
    public static NamespacedKey KEY_RANK_ARMOR;
    public static NamespacedKey KEY_LAST_ATTACKER;
    public static NamespacedKey KEY_WOLF_NAME;
    public static NamespacedKey KEY_IS_BABY;
    public static NamespacedKey KEY_UPGRADE_ITEM;

    @Deprecated
    public static NamespacedKey KEY_FOX_OWNER;
    @Deprecated
    public static NamespacedKey KEY_FOX_NAME;

    public static NamespacedKey KEY_STAT_HEALTH_MULT;
    public static NamespacedKey KEY_STAT_DAMAGE_MULT;
    public static NamespacedKey KEY_STAT_SPEED_MULT;
    public static NamespacedKey KEY_STAT_ARMOR_FLAT;
    public static NamespacedKey KEY_GUI_ACTION;
    public static NamespacedKey KEY_GUI_PET_UUID;
    public static NamespacedKey KEY_GUI_PAGE;
    public static NamespacedKey KEY_SUPPORT_OWNER;
    public static NamespacedKey KEY_SUPPORT_NAME;
    public static NamespacedKey KEY_GUI_TYPE;
    public static NamespacedKey KEY_MARKED_BY;
    public static NamespacedKey KEY_PARROT_MARKING;
    public static NamespacedKey KEY_PARROT_TIER;
    public static NamespacedKey KEY_PARROT_ASSISTS;


    private static MyWolfs instance;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    @Override
    public void onEnable() {
        instance = this;

        // 1. Initialize all Keys FIRST
        KEY_WOLF_NAME = new NamespacedKey(this, "wolf_name");
        KEY_LEVEL = new NamespacedKey(this, "wolf_level");
        KEY_XP = new NamespacedKey(this, "wolf_xp");
        KEY_KILLS = new NamespacedKey(this, "wolf_kills");
        KEY_RANK_HEALTH = new NamespacedKey(this, "rank_health");
        KEY_RANK_DAMAGE = new NamespacedKey(this, "rank_damage");
        KEY_RANK_SPEED = new NamespacedKey(this, "rank_speed");
        KEY_RANK_ARMOR = new NamespacedKey(this, "rank_armor");
        KEY_LAST_ATTACKER = new NamespacedKey(this, "last_attacker");
        KEY_IS_BABY = new NamespacedKey(this, "is_baby");
        KEY_UPGRADE_ITEM = new NamespacedKey(this, "upgrade_item");
        KEY_FOX_OWNER = new NamespacedKey(this, "fox_owner");
        KEY_FOX_NAME = new NamespacedKey(this, "fox_name");
        KEY_STAT_HEALTH_MULT = new NamespacedKey(this, "stat_health_mult");
        KEY_STAT_DAMAGE_MULT = new NamespacedKey(this, "stat_damage_mult");
        KEY_STAT_SPEED_MULT = new NamespacedKey(this, "stat_speed_mult");
        KEY_STAT_ARMOR_FLAT = new NamespacedKey(this, "stat_armor_flat");
        KEY_GUI_ACTION = new NamespacedKey(this, "gui_action");
        KEY_GUI_PET_UUID = new NamespacedKey(this, "gui_pet_uuid");
        KEY_GUI_PAGE = new NamespacedKey(this, "gui_page");
        KEY_SUPPORT_OWNER = new NamespacedKey(this, "support_owner");
        KEY_SUPPORT_NAME = new NamespacedKey(this, "support_name");
        KEY_GUI_TYPE = new NamespacedKey(this, "gui_type");
        KEY_MARKED_BY = new NamespacedKey(this, "marked_by");
        KEY_PARROT_MARKING = new NamespacedKey(this, "parrot_marking");
        KEY_PARROT_TIER = new NamespacedKey(this, "parrot_tier");
        KEY_PARROT_ASSISTS = new NamespacedKey(this, "parrot_assists");


        // 2. Setup Database Connection
        DatabaseManager.setup();

        // 3. Run Data Migrations
        DataMigrationManager.runAllMigrations(this);

        // 4. Setup Data Managers (Triggers YAML to SQL migration)
        WolfDataManager.setup();

        // 5. Start Tasks
        WolfModeManager.startTask(this);
        DuelManager.startAggroLockCleanupTask();
        CompanionBuffManager.startAllTasks(this);

        // 6. Register Listeners
        getServer().getPluginManager().registerEvents(new DomesticationListener(), this);
        getServer().getPluginManager().registerEvents(new LevelManager(), this);
        getServer().getPluginManager().registerEvents(new CombatListener(), this);
        getServer().getPluginManager().registerEvents(new BreedingListener(), this);
        getServer().getPluginManager().registerEvents(new WolfSafetyListener(), this);
        getServer().getPluginManager().registerEvents(new UpgradeListener(), this);
        getServer().getPluginManager().registerEvents(new FoxListener(), this);
        getServer().getPluginManager().registerEvents(new ParrotListener(), this);
        getServer().getPluginManager().registerEvents(new DuelListener(), this);
        getServer().getPluginManager().registerEvents(new GUIListener(), this);

        // 7. Register Command
        this.getCommand("wolfs").setExecutor(new WolfsCommand());

        // 8. Setup Update Checker
        UpdateChecker updateChecker = new UpdateChecker(this, "mywolfs");
        getServer().getPluginManager().registerEvents(updateChecker, this);
        updateChecker.checkForUpdates();

        // 9. Scoreboard Cache Updater
        int intervalMinutes = getConfig().getInt("settings.scoreboard_update_interval_minutes", 5);
        long ticks = intervalMinutes * 60L * 20L;
        ScoreboardManager.updateCache();
        Bukkit.getScheduler().runTaskTimer(this, ScoreboardManager::updateCache, ticks, ticks);

        getLogger().info("MyWolfs enabled successfully!");
    }

    @Override
    public void onDisable() {
        // Close the database connection
        DatabaseManager.close();
        getLogger().info("MyWolfs disabled.");
    }

    // Method for other classes to access main instance
    public static MyWolfs getInstance() {
        return instance;
    }

    // Method for reading messages from config.yml with support for colors from minimessage
    public void sendConfigMessage(CommandSender sender, String path, String... replacements) {
        String message = getConfig().getString("messages." + path, "Message not found.");
        if (message == null) return;

        // overwrite variables like %level% for real values
        for (int i = 0; i < replacements.length; i += 2) {
            message = message.replace(replacements[i], replacements[i + 1]);
        }

        sender.sendMessage(miniMessage.deserialize(message));
    }

    public net.kyori.adventure.text.Component getConfigComponent(String path, String... replacements) {
        String message = getConfig().getString("messages." + path, "Message not found.");
        if (message == null) return net.kyori.adventure.text.Component.empty();

        if (replacements.length % 2 != 0) {
            MyWolfs.getInstance().getLogger().warning("Odd number of replacements passed to getConfigComponent for path: " + path);
            return miniMessage.deserialize(message);
        }

        for (int i = 0; i < replacements.length; i += 2) {
            message = message.replace(replacements[i], replacements[i + 1]);
        }

        return miniMessage.deserialize(message);
    }
}