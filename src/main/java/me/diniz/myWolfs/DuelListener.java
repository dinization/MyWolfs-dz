package me.diniz.myWolfs;

import org.bukkit.Bukkit;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.Set;
import java.util.UUID;

public class DuelListener implements Listener {

    private static final Set<Class<? extends Entity>> DUEL_PETS = Set.of(Wolf.class, Fox.class, org.bukkit.entity.Parrot.class);

    //region COMMAND BLOCKING
    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.isOp()) return;
        if (!DuelManager.isInDuel(player)) return;

        String command = event.getMessage().toLowerCase();

        if (command.startsWith("/wolfs duel forfeit")) {
            return;
        }

        event.setCancelled(true);
        MyWolfs.getInstance().sendConfigMessage(player, "duel_command_blocked");
    }
    //endregion

    //region TELEPORT PREVENTION
    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        if (DuelManager.allowedTeleports.contains(player.getUniqueId())) {
            DuelManager.allowedTeleports.remove(player.getUniqueId());
            return;
        }

        if (!DuelManager.isInDuel(player)) return;

        if (event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) {
            return;
        }

        event.setCancelled(true);
        MyWolfs.getInstance().sendConfigMessage(player, "duel_command_blocked");
    }
    //endregion

    //region FREEZE LOGIC
    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (DuelManager.frozenPlayers.contains(event.getPlayer().getUniqueId())) {
            if (event.getFrom().getX() != event.getTo().getX() || event.getFrom().getZ() != event.getTo().getZ()) {
                event.setTo(event.getFrom());
            }
        }
    }
    //endregion

    //region DEATH PREVENTION
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!DuelManager.isInDuel(player)) return;

        event.setCancelled(true);
        player.setHealth(20.0);

        DuelManager.DuelSession session = DuelManager.getSession(player);
        if (session != null) {
            Player opponent = Bukkit.getPlayer(session.player1.equals(player.getUniqueId()) ? session.player2 : session.player1);
            DuelManager.endDuel(session, opponent, "duel_ended_winner");
        }
    }
    //endregion

    //region PET DEATH PREVENTION (Wolves, Foxes, Parrots)
    @EventHandler
    public void onPetDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        Entity entity = event.getEntity();

        // 1. Check if it's a valid pet
        boolean isDuelPet = DUEL_PETS.stream().anyMatch(clazz -> clazz.isInstance(entity));
        if (!isDuelPet) return;

        // 2. Get owner UUID based on the type
        String ownerUUID = null;
        if (entity instanceof Wolf wolf && wolf.getOwner() != null) {
            ownerUUID = wolf.getOwner().getUniqueId().toString();
        } else {
            ownerUUID = entity.getPersistentDataContainer().get(MyWolfs.KEY_SUPPORT_OWNER, PersistentDataType.STRING);
        }

        if (ownerUUID == null) return;

        Player owner = Bukkit.getPlayer(UUID.fromString(ownerUUID));
        if (owner == null || !DuelManager.isInDuel(owner)) return;

        DuelManager.DuelSession session = DuelManager.getSession(owner);
        if (session == null) return;

        // If duel is ending/ended, cancel damage
        if (!session.isActive) {
            event.setCancelled(true);
            return;
        }

        // 3. Check for lethal damage
        if (entity instanceof LivingEntity livingPet) {
            if (livingPet.getHealth() - event.getFinalDamage() <= 0) {
                event.setCancelled(true);

                String type = (entity instanceof Wolf) ? "WOLF" : (entity instanceof Fox) ? "FOX" : "PARROT";
                DuelManager.defeatPet(livingPet, session, type);
            }
        }
    }
    //endregion

    //region ANTI-AGGRO
    /**
     * Blocks wolves from re-targeting a duel participant after the duel ends.
     * Vanilla's HurtByTargetGoal re-applies the last attacker every tick,
     * which is why setAngry(false) and setTarget(null) alone do not stick.
     * Cancelling this event stops the assignment before it happens.
     * The lock is per-wolf and per-player, so normal PvP against other
     * players is unaffected. Only wolves that actually left a duel are
     * in the map, and only against the two participants of that duel.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWolfTarget(EntityTargetLivingEntityEvent event) {
        if (DuelManager.postDuelAggroLock.isEmpty()) return;

        if (!(event.getEntity() instanceof Wolf wolf)) return;
        if (!(event.getTarget() instanceof Player targetPlayer)) return;
        if (!(wolf.getOwner() instanceof Player owner)) return;

        if (DuelManager.isInDuel(owner)) return;
        if (targetPlayer.equals(owner)) return;

        Set<UUID> locked = DuelManager.postDuelAggroLock.get(wolf.getUniqueId());
        if (locked == null || !locked.contains(targetPlayer.getUniqueId())) return;

        event.setCancelled(true);
        wolf.setTarget(null);
        wolf.setAngry(false);
    }
    //endregion

    //region DISCONNECT HANDLING
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (!DuelManager.isInDuel(player)) return;
        player.removePotionEffect(org.bukkit.potion.PotionEffectType.LEVITATION);
        player.setInvulnerable(false);

        DuelManager.DuelSession session = DuelManager.getSession(player);
        if (session != null) {

            // If the duel is in preparation, cancel it (no pets in limbo yet)
            if (session.isPreparing) {
                DuelManager.cancelPreparation(session, "duel_ended_disconnect");
            } else {
                // If combat is active, rescue the pets first, then end the duel
                DuelManager.rescuePetsOnDisconnect(session, player);

                Player opponent = Bukkit.getPlayer(session.player1.equals(player.getUniqueId()) ? session.player2 : session.player1);
                DuelManager.endDuel(session, opponent, "duel_ended_disconnect");
            }
        }
    }
    //endregion

    //region GUI CLOSE HANDLING
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        if (!(event.getInventory().getHolder() instanceof MyWolfsHolder holder)) return;

        String type = holder.getGuiType();
        if (type.startsWith("duel_")) {
            DuelManager.DuelSession session = DuelManager.getSession(player);

            if (session != null && session.isPreparing) {
                // Check if this is an intentional transition (the 2-tick flag)
                if (DuelManager.isTransitioning(player.getUniqueId())) {
                    return;
                }

                // Check if the player is opening another duel screen immediately
                // (Bukkit opens the new inventory before the close event is finalized)
                Bukkit.getScheduler().runTaskLater(MyWolfs.getInstance(), () -> {
                    if (session.isPreparing && session.isActive) {
                        // If they don't have a new inventory open, cancel the duel
                        if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof MyWolfsHolder nextHolder)
                                || !nextHolder.getGuiType().startsWith("duel_")) {
                            DuelManager.cancelPreparation(session, "duel_preparation_cancelled");
                        }
                    }
                }, 1L);
            }
        }
    }
    //endregion
}