package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.UUID;

public class GUIListener implements Listener {

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        // Verify if it's our GUI using the custom InventoryHolder
        if (!(event.getInventory().getHolder() instanceof MyWolfsHolder holder)) {
            return;
        }

        // Cancel the event immediately to prevent item stealing
        event.setCancelled(true);

        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getItemMeta() == null) return;

        var pdc = clickedItem.getItemMeta().getPersistentDataContainer();
        String action = pdc.get(MyWolfs.KEY_GUI_ACTION, PersistentDataType.STRING);

        if (action == null) return;

        //region MAIN MENU
        if (action.equals("close")) {
            player.closeInventory();
            return;
        }
        if (action.equals("open_wolves")) {
            GUIManager.openWolfList(player, 0);
            return;
        }
        if (action.equals("open_foxes")) {
            GUIManager.openFoxList(player, 0);
            return;
        }
        if (action.equals("back_main")) {
            GUIManager.openMainMenu(player);
            return;
        }
        //endregion

        //region LIST NAVIGATION
        if (action.equals("back_wolves")) {
            GUIManager.openWolfList(player, 0);
            return;
        }
        if (action.equals("back_foxes")) {
            GUIManager.openFoxList(player, 0);
            return;
        }

        if (action.equals("prev_page") || action.equals("next_page")) {
            Integer targetPage = pdc.get(MyWolfs.KEY_GUI_PAGE, PersistentDataType.INTEGER);
            if (targetPage != null) {
                if (holder.getGuiType().equals("wolf_list")) {
                    GUIManager.openWolfList(player, targetPage);
                } else if (holder.getGuiType().equals("fox_list")) {
                    GUIManager.openFoxList(player, targetPage);
                } else if (holder.getGuiType().equals("parrot_list")) {
                    GUIManager.openParrotList(player, targetPage);
                } else if (holder.getGuiType().equals("duel_wolf_list") ||
                        holder.getGuiType().equals("duel_fox_list")) {
                    DuelManager.setTransitioning(player.getUniqueId());
                    DuelManager.DuelSession session = DuelManager.getSession(player);
                    if (session != null) {
                        boolean isWolves = holder.getGuiType().equals("duel_wolf_list");
                        GUIManager.openDuelPetList(player, session, isWolves, targetPage);
                    }
                }
            }
            return;
        }
        //endregion

        //region WOLF ACTIONS
        if (action.equals("select_wolf")) {
            String wolfUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (wolfUUID != null) {
                GUIManager.openWolfActions(player, wolfUUID);
            }
            return;
        }

        if (action.equals("toggle_mode")) {
            String wolfUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (wolfUUID != null) {
                UUID uuid = UUID.fromString(wolfUUID);
                Wolf wolf = (Wolf) Bukkit.getEntity(uuid);

                if (wolf != null && wolf.isValid()) {
                    WolfModeManager.Mode currentMode = WolfModeManager.getMode(wolf);
                    WolfModeManager.Mode newMode = currentMode == WolfModeManager.Mode.AGGRESSIVE
                            ? WolfModeManager.Mode.NORMAL
                            : WolfModeManager.Mode.AGGRESSIVE;

                    WolfModeManager.setMode(wolf, newMode);

                    String msg = newMode == WolfModeManager.Mode.AGGRESSIVE ? "mode_aggressive" : "mode_normal";
                    MyWolfs.getInstance().sendConfigMessage(player, msg);

                    GUIManager.openWolfActions(player, wolfUUID); // Refresh GUI
                } else {
                    MyWolfs.getInstance().sendConfigMessage(player, "wolf_not_found");
                    player.closeInventory();
                }
            }
            return;
        }

        if (action.equals("call_wolf")) {
            String wolfUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (wolfUUID != null) {
                Map<String, Object> data = WolfDataManager.getWolfDataFromDB(wolfUUID);
                if (data != null) {
                    String wolfName = (String) data.get("name");
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "wolfs call " + wolfName);
                }
            }
            return;
        }
        //endregion

        //region WOLF REMOVAL
        if (action.equals("confirm_remove")) {
            String wolfUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (wolfUUID != null) {
                Map<String, Object> data = WolfDataManager.getWolfDataFromDB(wolfUUID);
                if (data != null) {
                    String wolfName = (String) data.get("name");
                    // Trigger the chat command to start the 60-second timer
                    Bukkit.dispatchCommand(player, "wolfs remove " + wolfName);
                    // Open the confirmation GUI
                    GUIManager.openConfirmRemove(player, wolfUUID);
                }
            }
            return;
        }

        if (action.equals("execute_remove")) {
            player.closeInventory();
            // Confirm the deletion via chat command
            Bukkit.dispatchCommand(player, "wolfs confirm");
            return;
        }

        if (action.equals("cancel_remove")) {
            String wolfUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (wolfUUID != null) {
                GUIManager.openWolfActions(player, wolfUUID); // Return to the wolf screen
            }
            return;
        }
        //endregion

        //region FOX ACTIONS
        if (action.equals("select_fox")) {
            String foxUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (foxUUID != null) {
                GUIManager.openFoxActions(player, foxUUID);
            }
            return;
        }

        if (action.equals("call_fox")) {
            String foxUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (foxUUID != null) {
                Map<String, Object> data = SupportDataManager.getSupportDataFromDB(foxUUID);
                if (data != null) {
                    String foxName = (String) data.get("name");
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "wolfs foxcall " + foxName);
                }
            }
            return;
        }
        //endregion

        //region PARROT ACTIONS
        if (action.equals("open_parrots")) {
            GUIManager.openParrotList(player, 0);
            return;
        }

        if (action.equals("select_parrot")) {
            String parrotUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (parrotUUID != null) {
                GUIManager.openParrotActions(player, parrotUUID);
            }
            return;
        }

        if (action.equals("call_parrot")) {
            String parrotUUID = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (parrotUUID != null) {
                Map<String, Object> data = SupportDataManager.getSupportDataFromDB(parrotUUID);
                if (data != null) {
                    String parrotName = (String) data.get("name");
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "wolfs parrotcall " + parrotName);
                }
            }
            return;
        }

        if (action.equals("back_parrots")) {
            GUIManager.openParrotList(player, 0);
            return;
        }
        //endregion

        //region DUEL PREVIEW ACTIONS
        if (action.equals("duel_ready")) {
            DuelManager.setTransitioning(player.getUniqueId());
            DuelManager.setPlayerReady(player);
            return;
        }
        if (action.equals("duel_cancel")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);
            if (session != null) {
                DuelManager.setTransitioning(player.getUniqueId());
                DuelManager.cancelPreparation(session, "duel_preparation_cancelled");
            }
            return;
        }
        if (action.equals("duel_view_wolves")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);
            if (session != null) {
                DuelManager.setTransitioning(player.getUniqueId());
                GUIManager.openDuelPetList(player, session, true, 0);
            }
            return;
        }
        if (action.equals("duel_view_foxes")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);
            if (session != null) {
                DuelManager.setTransitioning(player.getUniqueId());
                GUIManager.openDuelPetList(player, session, false, 0);
            }
            return;
        }
        if (action.equals("duel_back")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);
            if (session != null) {
                DuelManager.setTransitioning(player.getUniqueId());
                GUIManager.openDuelPreview(player, session);
            }
            return;
        }
        //endregion
    }
}