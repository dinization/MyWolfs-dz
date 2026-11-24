package me.diniz.myWolfs;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public class MyWolfsHolder implements InventoryHolder {

    private final String guiType;
    private int page;

    public MyWolfsHolder(String guiType) {
        this.guiType = guiType;
        this.page = 0;
    }

    public MyWolfsHolder(String guiType, int page) {
        this.guiType = guiType;
        this.page = page;
    }

    public String getGuiType() {
        return guiType;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return null;
    }
}