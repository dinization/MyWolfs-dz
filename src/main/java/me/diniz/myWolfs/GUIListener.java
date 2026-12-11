package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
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
            GUIManager.openSupportList(player, "FOX", 0);
            return;
        }
        if (action.equals("open_parrots")) {
            GUIManager.openSupportList(player, "PARROT", 0);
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

        if (action.equals("prev_page") || action.equals("next_page")) {
            Integer targetPage = pdc.get(MyWolfs.KEY_GUI_PAGE, PersistentDataType.INTEGER);
            if (targetPage != null) {
                String guiType = holder.getGuiType();

                if (guiType.equals("wolf_list")) {
                    GUIManager.openWolfList(player, targetPage);
                } else if (guiType.equals("fox_list")) {
                    GUIManager.openSupportList(player, "FOX", targetPage);
                } else if (guiType.equals("parrot_list")) {
                    GUIManager.openSupportList(player, "PARROT", targetPage);
                } else if (guiType.startsWith("duel_") && guiType.endsWith("_list")) {
                    // Extract the type (e.g., "duel_wolf_list" -> "WOLF")
                    String type = guiType.substring(5, guiType.length() - 5).toUpperCase();
                    DuelManager.setTransitioning(player.getUniqueId());
                    DuelManager.DuelSession session = DuelManager.getSession(player);
                    if (session != null) {
                        GUIManager.openDuelPetList(player, session, type, targetPage);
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

        //region SUPPORT ACTIONS
        if (action.equals("select_support")) {
            String uuid = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            String type = pdc.get(MyWolfs.KEY_GUI_TYPE, PersistentDataType.STRING);
            if (uuid != null && type != null) {
                GUIManager.openSupportActions(player, type, uuid);
            }
            return;
        }

        if (action.equals("toggle_marking")) {
            String uuid = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            if (uuid != null) {
                Entity parrot = Bukkit.getEntity(UUID.fromString(uuid));
                if (parrot != null) {
                    int currentMarking = parrot.getPersistentDataContainer().getOrDefault(MyWolfs.KEY_PARROT_MARKING, PersistentDataType.INTEGER, 0);
                    int newMarking = currentMarking == 0 ? 1 : 0;

                    // If turning ON, disable marking for all other parrots of this player
                    if (newMarking == 1) {
                        for (Entity entity : player.getWorld().getEntitiesByClass(org.bukkit.entity.Parrot.class)) {
                            if (entity.getUniqueId().equals(parrot.getUniqueId())) continue;

                            String ownerUUID = entity.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
                            if (player.getUniqueId().toString().equals(ownerUUID)) {
                                entity.getPersistentDataContainer().set(MyWolfs.KEY_PARROT_MARKING, PersistentDataType.INTEGER, 0);
                            }
                        }
                    }

                    parrot.getPersistentDataContainer().set(MyWolfs.KEY_PARROT_MARKING, PersistentDataType.INTEGER, newMarking);

                    // Refresh GUI
                    GUIManager.openSupportActions(player, "PARROT", uuid);
                }
            }
            return;
        }

        if (action.equals("back_support_list")) {
            String type = pdc.get(MyWolfs.KEY_GUI_TYPE, PersistentDataType.STRING);
            if (type != null) {
                GUIManager.openSupportList(player, type, 0);
            }
            return;
        }

        if (action.equals("call_support")) {
            String uuid = pdc.get(MyWolfs.KEY_GUI_PET_UUID, PersistentDataType.STRING);
            String type = pdc.get(MyWolfs.KEY_GUI_TYPE, PersistentDataType.STRING);
            if (uuid != null && type != null) {
                Map<String, Object> data = SupportDataManager.getSupportDataFromDB(uuid);
                if (data != null) {
                    String name = (String) data.get("name");
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "wolfs " + type.toLowerCase() + "call " + name);
                }
            }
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
                GUIManager.openDuelPetList(player, session, "WOLF", 0);
            }
            return;
        }
        if (action.equals("duel_view_foxes")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);
            if (session != null) {
                DuelManager.setTransitioning(player.getUniqueId());
                GUIManager.openDuelPetList(player, session, "FOX", 0);
            }
            return;
        }
        if (action.equals("duel_view_parrots")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);
            if (session != null) {
                DuelManager.setTransitioning(player.getUniqueId());
                GUIManager.openDuelPetList(player, session, "PARROT", 0);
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