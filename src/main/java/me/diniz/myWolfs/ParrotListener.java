package me.diniz.myWolfs;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;


public class ParrotListener implements Listener {

    @EventHandler
    public void onParrotTame(org.bukkit.event.entity.EntityTameEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Parrot parrot)) return;

        org.bukkit.Bukkit.getScheduler().runTaskLater(MyWolfs.getInstance(), () -> {
            SupportUtils.handleVanillaTaming(
                    parrot,
                    "PARROT",
                    MyWolfs.KEY_PARROT_OWNER,
                    MyWolfs.KEY_PARROT_NAME,
                    "settings.max_parrots",
                    "parrot_claimed"
            );
        }, 1L);
    }

    @EventHandler
    public void onParrotDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        if (event.getEntity() instanceof org.bukkit.entity.Parrot) {
            SupportUtils.handleSupportDeath(
                    event.getEntity(),
                    MyWolfs.KEY_PARROT_OWNER,
                    MyWolfs.KEY_PARROT_NAME,
                    "PARROT"
            );
        }
    }
}