package me.diniz.myWolfs;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Wolf;
import org.bukkit.inventory.meta.SkullMeta;
import java.util.UUID;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GUIManager {

    //region MAIN MENU
    public static void openMainMenu(Player player) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_main_title");
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("main"), 27, title);

        ItemStack wolvesBtn = createItem(Material.WOLF_SPAWN_EGG, "gui_wolves_btn", "gui_wolves_btn_lore");
        ItemStack parrotsBtn = createItem(Material.PARROT_SPAWN_EGG, "gui_parrots_btn", "gui_parrots_btn_lore");
        ItemStack foxesBtn = createItem(Material.FOX_SPAWN_EGG, "gui_foxes_btn", "gui_foxes_btn_lore");
        ItemStack closeBtn = createItem(Material.BARRIER, "gui_close_btn", "gui_close_btn_lore");

        setGuiAction(wolvesBtn, "open_wolves");
        setGuiAction(parrotsBtn, "open_parrots");
        setGuiAction(foxesBtn, "open_foxes");
        setGuiAction(closeBtn, "close");

        inv.setItem(11, wolvesBtn);
        inv.setItem(13, parrotsBtn);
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

        List<String> foxUUIDs = SupportDataManager.getPlayerSupports(player, "FOX");

        int itemsPerPage = 45;
        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, foxUUIDs.size());

        for (int i = startIndex; i < endIndex; i++) {
            String uuidStr = foxUUIDs.get(i);
            Map<String, Object> data = SupportDataManager.getSupportDataFromDB(uuidStr);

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

        Map<String, Object> data = SupportDataManager.getSupportDataFromDB(foxUUID);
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

    //region PARROT LIST
    public static void openParrotList(Player player, int page) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_parrot_list_title", "%page%", String.valueOf(page + 1));
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("parrot_list", page), 54, title);

        List<String> parrotUUIDs = SupportDataManager.getPlayerSupports(player, "PARROT");

        int itemsPerPage = 45;
        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, parrotUUIDs.size());

        for (int i = startIndex; i < endIndex; i++) {
            String uuidStr = parrotUUIDs.get(i);
            Map<String, Object> data = SupportDataManager.getSupportDataFromDB(uuidStr);

            if (data != null) {
                String name = (String) data.get("name");

                ItemStack parrotItem = createItem(Material.PARROT_SPAWN_EGG, "gui_parrot_item_name", "gui_parrot_item_lore",
                        "%name%", name);

                setGuiAction(parrotItem, "select_parrot");
                setPetUUID(parrotItem, uuidStr);

                inv.setItem(i - startIndex, parrotItem);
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

        if (endIndex < parrotUUIDs.size()) {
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

    //region PARROT ACTIONS
    public static void openParrotActions(Player player, String parrotUUID) {
        Component title = MyWolfs.getInstance().getConfigComponent("gui_parrot_manage_title");
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("parrot_actions"), 27, title);

        Map<String, Object> data = SupportDataManager.getSupportDataFromDB(parrotUUID);
        if (data == null) {
            player.closeInventory();
            return;
        }

        String name = (String) data.get("name");
        String world = (String) data.get("world");

        ItemStack infoBtn = new ItemStack(Material.PAPER);
        ItemMeta infoMeta = infoBtn.getItemMeta();
        infoMeta.displayName(MyWolfs.getInstance().getConfigComponent("gui_parrot_info_name", "%name%", name));

        List<Component> lore = new ArrayList<>();
        lore.add(MyWolfs.getInstance().getConfigComponent("gui_parrot_info_lore_1", "%world%", world));
        infoMeta.lore(lore);
        infoBtn.setItemMeta(infoMeta);

        ItemStack callBtn = createItem(Material.COMPASS, "gui_parrot_call_btn", "gui_parrot_call_lore");
        ItemStack backBtn = createItem(Material.BARRIER, "gui_back_btn", "gui_back_btn_lore");

        setGuiAction(infoBtn, "no_action");
        setGuiAction(callBtn, "call_parrot");
        setGuiAction(backBtn, "back_parrots");

        setPetUUID(callBtn, parrotUUID);

        inv.setItem(11, infoBtn);
        inv.setItem(15, callBtn);
        inv.setItem(22, backBtn);

        player.openInventory(inv);
    }
    //endregion

    //region DUEL PREVIEW
    public static void openDuelPreview(Player player, DuelManager.DuelSession session) {
        boolean isP1 = session.player1.equals(player.getUniqueId());
        UUID opponentUUID = isP1 ? session.player2 : session.player1;
        Player opponent = Bukkit.getPlayer(opponentUUID);
        String opponentName = opponent != null ? opponent.getName() : "Unknown";

        // Check status
        boolean isOpponentReady = isP1 ? session.p2Ready : session.p1Ready;
        // Check if timeout is active to change the title
        String titlePath = session.isTimeoutActive ? "gui_duel_timeout_title" : "gui_duel_preview_title";

        Component title;
        if (session.isTimeoutActive) {
            title = MyWolfs.getInstance().getConfigComponent(titlePath, "%opponent%", opponentName, "%time%", String.valueOf(session.timeoutSeconds));
        } else {
            title = MyWolfs.getInstance().getConfigComponent(titlePath, "%opponent%", opponentName);
        }

        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("duel_preview"), 54, title);

        // Store inventory reference
        if (isP1) session.p1Inventory = inv;
        else session.p2Inventory = inv;

        // Opponent Head
        ItemStack head = getPlayerHead(opponentUUID, opponentName);
        inv.setItem(22, head);

        // Glass Panes around the head
        Material glassColor = isOpponentReady ? Material.GREEN_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE;
        String glassName = isOpponentReady ? "gui_duel_status_ready" : "gui_duel_status_waiting";

        ItemStack pane = new ItemStack(glassColor);
        ItemMeta paneMeta = pane.getItemMeta();
        paneMeta.displayName(MyWolfs.getInstance().getConfigComponent(glassName));
        pane.setItemMeta(paneMeta);

        // 8 panes around slot 22
        int[] paneSlots = {12, 13, 14, 21, 23, 30, 31, 32};
        for (int slot : paneSlots) {
            inv.setItem(slot, pane);
        }

        // Pet Buttons (Wolves & Foxes)
        List<UUID> oppWolves = isP1 ? session.player2Wolves : session.player1Wolves;
        List<UUID> oppSupports = isP1 ? session.player2Supports : session.player1Supports;

        ItemStack wolvesBtn = createItem(Material.WOLF_SPAWN_EGG, "gui_duel_wolves_btn", "gui_duel_wolves_lore",
                "%count%", String.valueOf(oppWolves.size()));
        setGuiAction(wolvesBtn, "duel_view_wolves");
        inv.setItem(38, wolvesBtn);

        ItemStack foxesBtn = createItem(Material.FOX_SPAWN_EGG, "gui_duel_foxes_btn", "gui_duel_foxes_lore",
                "%count%", String.valueOf(oppSupports.size()));
        setGuiAction(foxesBtn, "duel_view_foxes");
        inv.setItem(42, foxesBtn);

        // Ready & Cancel Buttons
        ItemStack readyBtn = createItem(Material.GREEN_CONCRETE, "gui_duel_ready_btn", "gui_duel_ready_lore");
        setGuiAction(readyBtn, "duel_ready");
        inv.setItem(45, readyBtn);

        ItemStack cancelBtn = createItem(Material.RED_CONCRETE, "gui_duel_cancel_btn", "gui_duel_cancel_lore");
        setGuiAction(cancelBtn, "duel_cancel");
        inv.setItem(53, cancelBtn);

        player.openInventory(inv);
    }
    //endregion

    //region DUEL SUMMARY (Post-Ready)
    public static void openDuelSummary(Player player, DuelManager.DuelSession session) {
        boolean isP1 = session.player1.equals(player.getUniqueId());
        UUID opponentUUID = isP1 ? session.player2 : session.player1;
        Player opponent = Bukkit.getPlayer(opponentUUID);
        String opponentName = opponent != null ? opponent.getName() : "Unknown";

        Component title = MyWolfs.getInstance().getConfigComponent("gui_duel_summary_title", "%opponent%", opponentName);
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder("duel_summary"), 54, title);

        // Opponent Head
        ItemStack head = getPlayerHead(opponentUUID, opponentName);
        inv.setItem(22, head);

        // Pane (Always Green here)
        ItemStack pane = createItem(Material.GREEN_STAINED_GLASS_PANE, "gui_duel_status_ready", null);
        int[] paneSlots = {12, 13, 14, 21, 23, 30, 31, 32};
        for (int slot : paneSlots) {
            inv.setItem(slot, pane);
        }

        // Show both teams (Simplified)
        List<UUID> oppWolves = isP1 ? session.player2Wolves : session.player1Wolves;
        List<UUID> myWolves = isP1 ? session.player1Wolves : session.player2Wolves;
        List<UUID> oppSupports = isP1 ? session.player2Supports : session.player1Supports;
        List<UUID> mySupports = isP1 ? session.player1Supports : session.player2Supports;

        ItemStack oppWolvesBtn = createItem(Material.WOLF_SPAWN_EGG, "gui_duel_wolves_btn", "gui_duel_wolves_lore", "%count%", String.valueOf(oppWolves.size()));
        inv.setItem(38, oppWolvesBtn);

        ItemStack oppFoxesBtn = createItem(Material.FOX_SPAWN_EGG, "gui_duel_foxes_btn", "gui_duel_foxes_lore", "%count%", String.valueOf(oppSupports.size()));
        inv.setItem(42, oppFoxesBtn);

        ItemStack myWolvesBtn = createItem(Material.WOLF_SPAWN_EGG, "gui_duel_my_wolves", null, "%count%", String.valueOf(myWolves.size()));
        inv.setItem(39, myWolvesBtn);

        ItemStack myFoxesBtn = createItem(Material.FOX_SPAWN_EGG, "gui_duel_my_foxes", null, "%count%", String.valueOf(mySupports.size()));
        inv.setItem(41, myFoxesBtn);

        // Clock
        ItemStack clock = createItem(Material.CLOCK, "gui_duel_timer", "gui_duel_timer_lore");
        inv.setItem(49, clock);

        player.openInventory(inv);
    }
    //endregion

    //region DUEL PET LISTS
    public static void openDuelPetList(Player player, DuelManager.DuelSession session, boolean isWolves, int page) {
        boolean isP1 = session.player1.equals(player.getUniqueId());
        UUID opponentUUID = isP1 ? session.player2 : session.player1;
        Player opponent = Bukkit.getPlayer(opponentUUID);
        String opponentName = opponent != null ? opponent.getName() : "Unknown";

        String titlePath = isWolves ? "gui_duel_wolf_list_title" : "gui_duel_fox_list_title";
        Component title;

        if (session.isTimeoutActive) {
            // Use the timeout title logic
            title = MyWolfs.getInstance().getConfigComponent("gui_duel_list_timeout_title",
                    "%opponent%", opponentName, "%time%", String.valueOf(session.timeoutSeconds));
        } else {
            title = MyWolfs.getInstance().getConfigComponent(titlePath, "%opponent%", opponentName, "%page%", String.valueOf(page + 1));
        }

        String holderType = isWolves ? "duel_wolf_list" : "duel_fox_list";
        Inventory inv = Bukkit.createInventory(new MyWolfsHolder(holderType, page), 54, title);

        List<UUID> pets = isWolves ? (isP1 ? session.player2Wolves : session.player1Wolves)
                : (isP1 ? session.player2Supports : session.player1Supports);

        int itemsPerPage = 27; // 3 rows
        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, pets.size());

        int slot = 0;
        for (int i = startIndex; i < endIndex; i++) {
            UUID petUUID = pets.get(i);
            // Skip ghost pets
            if (session.ghostPets.contains(petUUID) || session.ghostPets.contains(petUUID)) continue;

            ItemStack petItem = null;

            if (isWolves) {
                Map<String, Object> data = WolfDataManager.getWolfDataFromDB(petUUID.toString());
                if (data != null) {
                    String name = (String) data.get("name");
                    int level = (int) data.get("level");
                    String variantKey = (String) data.get("variant");

                    // Capitalize the first letter of the variant (e.g., "pale" -> "Pale")
                    String variantName = "Unknown";
                    if (variantKey != null && !variantKey.isEmpty()) {
                        variantName = variantKey.substring(0, 1).toUpperCase() + variantKey.substring(1);
                    }

                    petItem = new ItemStack(Material.WOLF_SPAWN_EGG);
                    ItemMeta meta = petItem.getItemMeta();
                    meta.displayName(MyWolfs.getInstance().getConfigComponent("gui_duel_wolf_item_name",
                            "%name%", name, "%level%", String.valueOf(level)));
                    meta.lore(List.of(MyWolfs.getInstance().getConfigComponent("gui_duel_wolf_item_lore",
                            "%variant%", variantName)));
                    petItem.setItemMeta(meta);
                }
            } else {
                Map<String, Object> data = SupportDataManager.getSupportDataFromDB(petUUID.toString());
                if (data != null) {
                    String name = (String) data.get("name");

                    petItem = new ItemStack(Material.FOX_SPAWN_EGG);
                    ItemMeta meta = petItem.getItemMeta();
                    meta.displayName(MyWolfs.getInstance().getConfigComponent("gui_duel_fox_item_name", "%name%", name));
                    meta.lore(List.of(MyWolfs.getInstance().getConfigComponent("gui_duel_fox_item_lore")));
                    petItem.setItemMeta(meta);
                }
            }

            // Fallback if data is missing
            if (petItem == null) {
                petItem = new ItemStack(isWolves ? Material.WOLF_SPAWN_EGG : Material.FOX_SPAWN_EGG);
            }

            inv.setItem(slot++, petItem);
        }

        // Header (Opponent Head + Panes)
        ItemStack head = getPlayerHead(opponentUUID, opponentName);
        inv.setItem(22, head);

        boolean isOpponentReady = isP1 ? session.p2Ready : session.p1Ready;
        Material glassColor = isOpponentReady ? Material.GREEN_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE;
        String glassName = isOpponentReady ? "gui_duel_status_ready" : "gui_duel_status_waiting";
        ItemStack pane = createItem(glassColor, glassName, null);
        int[] paneSlots = {12, 13, 14, 21, 23, 30, 31, 32};
        for (int slot2 : paneSlots) {
            inv.setItem(slot2, pane);
        }

        // Navigation
        if (page > 0) {
            ItemStack prevBtn = createItem(Material.ARROW, "gui_prev_page", "gui_prev_page_lore", "%page%", String.valueOf(page));
            setGuiAction(prevBtn, "duel_prev_page");
            setGuiPage(prevBtn, page - 1);
            inv.setItem(45, prevBtn);
        }

        if (endIndex < pets.size()) {
            ItemStack nextBtn = createItem(Material.ARROW, "gui_next_page", "gui_next_page_lore", "%page%", String.valueOf(page + 2));
            setGuiAction(nextBtn, "duel_next_page");
            setGuiPage(nextBtn, page + 1);
            inv.setItem(53, nextBtn);
        }

        ItemStack backBtn = createItem(Material.BARRIER, "gui_duel_back_btn", "gui_back_btn_lore");
        setGuiAction(backBtn, "duel_back");
        inv.setItem(49, backBtn);

        ItemStack readyBtn = createItem(Material.GREEN_CONCRETE, "gui_duel_ready_btn", "gui_duel_ready_lore");
        setGuiAction(readyBtn, "duel_ready");
        inv.setItem(48, readyBtn);

        ItemStack cancelBtn = createItem(Material.RED_CONCRETE, "gui_duel_cancel_btn", "gui_duel_cancel_lore");
        setGuiAction(cancelBtn, "duel_cancel");
        inv.setItem(50, cancelBtn);

        player.openInventory(inv);
    }
    //endregion

    //region HEAD HELPER
    private static ItemStack getPlayerHead(UUID uuid, String name) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
        meta.displayName(net.kyori.adventure.text.Component.text(name));
        head.setItemMeta(meta);
        return head;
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

    @SuppressWarnings("deprecation")
    public static void updateInventoryTitle(Player player, Component newTitle) {
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof MyWolfsHolder) {
            // Convert the Component to a String for the legacy setTitle method
            player.getOpenInventory().setTitle(
                    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(newTitle)
            );
        }
    }
    //endregion
}