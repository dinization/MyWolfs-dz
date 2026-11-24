package me.diniz.myWolfs;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GUIManager {

    //region MAIN MENU
    public static void openMainMenu(Player player) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_main_title");
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("main"), 27, title);

        ItemStack wolvesBtn = createItem(Material.WOLF_SPAWN_EGG, "gui_wolves_btn", "gui_wolves_btn_lore");
        ItemStack foxesBtn = createItem(Material.FOX_SPAWN_EGG, "gui_foxes_btn", "gui_foxes_btn_lore");
        ItemStack closeBtn = createItem(Material.BARRIER, "gui_close_btn", "gui_close_btn_lore");

        setGuiAction(wolvesBtn, "open_wolves");
        setGuiAction(foxesBtn, "open_foxes");
        setGuiAction(closeBtn, "close");

        inv.setItem(11, wolvesBtn);
        inv.setItem(15, foxesBtn);
        inv.setItem(22, closeBtn);

        player.openInventory(inv);
    }
    //endregion

    //region WOLF LIST
    public static void openWolfList(Player player, int page) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_wolf_list_title", "%page%", String.valueOf(page + 1));
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("wolf_list", page), 54, title);

        List<String> wolfUUIDs = WolfDataManager.getPlayerWolves(player);

        int itemsPerPage = 45;
        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, wolfUUIDs.size());

        for (int i = startIndex; i < endIndex; i++) {
            String uuidStr = wolfUUIDs.get(i);
            Map<String, Object> data = WolfDataManager.getWolfDataFromDB(uuidStr);

            if (data != null) {
                String name = (String) data.get("name");
                int level = (int) data.get("level");

                ItemStack wolfItem = createItem(Material.WOLF_SPAWN_EGG, "gui_wolf_item_name", "gui_wolf_item_lore",
                        "%name%", name, "%level%", String.valueOf(level));

                setGuiAction(wolfItem, "select_wolf");
                setPetUUID(wolfItem, uuidStr);

                inv.setItem(i - startIndex, wolfItem);
            }
        }

        // Navigation
        if (page > 0) {
            ItemStack prevBtn = createItem(Material.ARROW, "gui_prev_page", "gui_prev_page_lore",
                    "%page%", String.valueOf(page));
            setGuiAction(prevBtn, "prev_page");
            setGuiPage(prevBtn, page - 1);
            inv.setItem(45, prevBtn);
        }

        if (endIndex < wolfUUIDs.size()) {
            ItemStack nextBtn = createItem(Material.ARROW, "gui_next_page", "gui_next_page_lore",
                    "%page%", String.valueOf(page + 2));
            setGuiAction(nextBtn, "next_page");
            setGuiPage(nextBtn, page + 1);
            inv.setItem(53, nextBtn);
        }

        ItemStack backBtn = createItem(Material.BARRIER, "gui_back_btn", "gui_back_btn_lore");
        setGuiAction(backBtn, "back_main");
        inv.setItem(49, backBtn);

        player.openInventory(inv);
    }
    //endregion

    //region WOLF ACTIONS
    public static void openWolfActions(Player player, String wolfUUID) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_wolf_manage_title");
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("wolf_actions"), 27, title);

        Map<String, Object> data = WolfDataManager.getWolfDataFromDB(wolfUUID);
        if (data == null) {
            player.closeInventory();
            return;
        }

        String name = (String) data.get("name");
        int level = (int) data.get("level");
        int xp = (int) data.get("xp");
        int kills = (int) data.get("kills");
        String h = (String) data.get("rank_health");
        String d = (String) data.get("rank_damage");
        String s = (String) data.get("rank_speed");
        String a = (String) data.get("rank_armor");

        double[] calculated = WolfStatsManager.calculateStatsFromDB(data);
        double maxHp = calculated[0];
        double dmg = calculated[1];
        double spd = calculated[2];
        double armor = calculated[3];

        ItemStack infoBtn = new ItemStack(Material.PAPER);
        ItemMeta infoMeta = infoBtn.getItemMeta();
        infoMeta.displayName(MyWolfs.getInstance().getConfigComponent("gui_wolf_info_name",
                "%name%", name, "%level%", String.valueOf(level)));

        List<Component> lore = new ArrayList<>();
        lore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_info_lore_1", "%level%", String.valueOf(level)));
        lore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_info_lore_2", "%xp%", String.valueOf(xp)));
        lore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_info_lore_3", "%kills%", String.valueOf(kills)));
        lore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_info_lore_4",
                "%h%", h, "%d%", d, "%s%", s, "%a%", a));
        infoMeta.lore(lore);
        infoBtn.setItemMeta(infoMeta);

        ItemStack statsBtn = new ItemStack(Material.IRON_SWORD);
        ItemMeta statsMeta = statsBtn.getItemMeta();
        statsMeta.displayName(MyWolfs.getInstance().getConfigComponent("gui_wolf_stats_btn"));

        List<Component> statsLore = new ArrayList<>();
        statsLore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_stats_lore_health", "%hp%", String.format("%.2f", maxHp)));
        statsLore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_stats_lore_damage", "%dmg%", String.format("%.2f", dmg)));
        statsLore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_stats_lore_speed", "%spd%", String.format("%.2f", spd)));
        statsLore.add(MyWolfs.getInstance().getConfigComponent("gui_wolf_stats_lore_armor", "%armor%", String.format("%.2f", armor)));
        statsMeta.lore(statsLore);
        statsBtn.setItemMeta(statsMeta);

        ItemStack modeBtn = createItem(Material.BONE, "gui_wolf_mode_btn", "gui_wolf_mode_lore");
        ItemStack callBtn = createItem(Material.COMPASS, "gui_wolf_call_btn", "gui_wolf_call_lore");
        ItemStack backBtn = createItem(Material.BARRIER, "gui_back_btn", "gui_back_btn_lore");
        ItemStack removeBtn = createItem(Material.LAVA_BUCKET, "gui_wolf_remove_btn", "gui_wolf_remove_lore");

        setGuiAction(infoBtn, "no_action");
        setGuiAction(statsBtn, "no_action");
        setGuiAction(modeBtn, "toggle_mode");
        setGuiAction(callBtn, "call_wolf");
        setGuiAction(backBtn, "back_wolves");
        setGuiAction(removeBtn, "confirm_remove");

        setPetUUID(modeBtn, wolfUUID);
        setPetUUID(callBtn, wolfUUID);
        setPetUUID(removeBtn, wolfUUID);

        inv.setItem(10, infoBtn);
        inv.setItem(12, statsBtn);
        inv.setItem(14, modeBtn);
        inv.setItem(16, callBtn);
        inv.setItem(22, backBtn);
        inv.setItem(26, removeBtn);

        player.openInventory(inv);
    }
    //endregion

    //region CONFIRM REMOVE
    public static void openConfirmRemove(Player player, String wolfUUID) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_confirm_title");
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("confirm_remove"), 27, title);

        Map<String, Object> data = WolfDataManager.getWolfDataFromDB(wolfUUID);
        String name = data != null ? (String) data.get("name") : "Unknown";

        // Custom item for Yes to use RED_CONCRETE
        ItemStack yesBtn = new ItemStack(Material.RED_CONCRETE);
        ItemMeta yesMeta = yesBtn.getItemMeta();
        yesMeta.displayName(MyWolfs.getInstance().getConfigComponent("gui_confirm_yes_btn"));
        yesMeta.lore(List.of(MyWolfs.getInstance().getConfigComponent("gui_confirm_yes_lore", "%name%", name)));
        yesBtn.setItemMeta(yesMeta);

        ItemStack noBtn = createItem(Material.GREEN_CONCRETE, "gui_confirm_no_btn", "gui_confirm_no_lore");

        setGuiAction(yesBtn, "execute_remove");
        setGuiAction(noBtn, "cancel_remove");

        setPetUUID(yesBtn, wolfUUID);
        setPetUUID(noBtn, wolfUUID);

        inv.setItem(11, yesBtn);
        inv.setItem(15, noBtn);

        player.openInventory(inv);
    }
    //endregion

    //region FOX LIST
    public static void openFoxList(Player player, int page) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_fox_list_title", "%page%", String.valueOf(page + 1));
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("fox_list", page), 54, title);

        List<String> foxUUIDs = FoxDataManager.getPlayerFoxes(player);

        int itemsPerPage = 45;
        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, foxUUIDs.size());

        for (int i = startIndex; i < endIndex; i++) {
            String uuidStr = foxUUIDs.get(i);
            Map<String, Object> data = FoxDataManager.getFoxDataFromDB(uuidStr);

            if (data != null) {
                String name = (String) data.get("name");

                ItemStack foxItem = createItem(Material.FOX_SPAWN_EGG, "gui_fox_item_name", "gui_fox_item_lore",
                        "%name%", name);

                setGuiAction(foxItem, "select_fox");
                setPetUUID(foxItem, uuidStr);

                inv.setItem(i - startIndex, foxItem);
            }
        }

        // Navigation
        if (page > 0) {
            ItemStack prevBtn = createItem(Material.ARROW, "gui_prev_page", "gui_prev_page_lore",
                    "%page%", String.valueOf(page));
            setGuiAction(prevBtn, "prev_page");
            setGuiPage(prevBtn, page - 1);
            inv.setItem(45, prevBtn);
        }

        if (endIndex < foxUUIDs.size()) {
            ItemStack nextBtn = createItem(Material.ARROW, "gui_next_page", "gui_next_page_lore",
                    "%page%", String.valueOf(page + 2));
            setGuiAction(nextBtn, "next_page");
            setGuiPage(nextBtn, page + 1);
            inv.setItem(53, nextBtn);
        }

        ItemStack backBtn = createItem(Material.BARRIER, "gui_back_btn", "gui_back_btn_lore");
        setGuiAction(backBtn, "back_main");
        inv.setItem(49, backBtn);

        player.openInventory(inv);
    }
    //endregion

    //region FOX ACTIONS
    public static void openFoxActions(Player player, String foxUUID) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_fox_manage_title");
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("fox_actions"), 27, title);

        Map<String, Object> data = FoxDataManager.getFoxDataFromDB(foxUUID);
        if (data == null) {
            player.closeInventory();
            return;
        }

        String name = (String) data.get("name");
        String world = (String) data.get("world");

        ItemStack infoBtn = new ItemStack(Material.PAPER);
        ItemMeta infoMeta = infoBtn.getItemMeta();
        infoMeta.displayName(MyWolfs.getInstance().getConfigComponent("gui_fox_info_name", "%name%", name));

        List<Component> lore = new ArrayList<>();
        lore.add(MyWolfs.getInstance().getConfigComponent("gui_fox_info_lore_1", "%world%", world));
        infoMeta.lore(lore);
        infoBtn.setItemMeta(infoMeta);

        ItemStack callBtn = createItem(Material.COMPASS, "gui_fox_call_btn", "gui_fox_call_lore");
        ItemStack backBtn = createItem(Material.BARRIER, "gui_back_btn", "gui_back_btn_lore");

        setGuiAction(infoBtn, "no_action");
        setGuiAction(callBtn, "call_fox");
        setGuiAction(backBtn, "back_foxes");

        setPetUUID(callBtn, foxUUID);

        inv.setItem(11, infoBtn);
        inv.setItem(15, callBtn);
        inv.setItem(22, backBtn);

        player.openInventory(inv);
    }
    //endregion

    //region HELPER METHODS
    public static ItemStack createItem(Material material, String namePath, String lorePath, String... replacements) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(MyWolfs.getInstance().getConfigComponent(namePath, replacements));

        if (lorePath != null && !lorePath.isEmpty()) {
            meta.lore(List.of(MyWolfs.getInstance().getConfigComponent(lorePath, replacements)));
        }

        item.setItemMeta(meta);
        return item;
    }

    private static void setGuiAction(ItemStack item, String action) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(MyWolfs.KEY_GUI_ACTION, PersistentDataType.STRING, action);
        item.setItemMeta(meta);
    }

    private static void setPetUUID(ItemStack item, String uuid) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING, uuid);
        item.setItemMeta(meta);
    }

    private static void setGuiPage(ItemStack item, int page) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(MyWolfs.KEY_GUI_PAGE, PersistentDataType.INTEGER, page);
        item.setItemMeta(meta);
    }
    //endregion
}