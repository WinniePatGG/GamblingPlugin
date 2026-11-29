package de.winniepat.gamblingPlugin.gui;

import de.winniepat.gamblingPlugin.GamblingPlugin;
import de.winniepat.gamblingPlugin.gui.game.PokerGame;
import de.winniepat.gamblingPlugin.util.ActiveGames;
import de.winniepat.gamblingPlugin.util.CasinoItems;
import de.winniepat.gamblingPlugin.util.ViewTitles;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PokerGUI implements Listener {

    private static final Map<UUID, PokerGame> games = new ConcurrentHashMap<>();

    public static void open(Player player, double bet) {
        PokerGame existing = games.get(player.getUniqueId());
        if (existing != null) {
            player.openInventory(existing.inventory());
            return;
        }

        if (GamblingPlugin.getInstance().getEconomy().getBalance(player) < bet) {
            player.sendMessage("§cYou need at least §e" + CasinoItems.money(bet) + " §cto play poker.");
            return;
        }
        GamblingPlugin.getInstance().getEconomy().withdrawPlayer(player, bet);

        PokerGame game = new PokerGame(player, bet);
        games.put(player.getUniqueId(), game);
        game.start();
    }

    public static void forget(UUID uuid) {
        games.remove(uuid);
    }

    public static void clearState() {
        games.clear();
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!ViewTitles.title(event.getView()).equals(PokerGame.TITLE)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;

        Player player = (Player) event.getWhoClicked();
        PokerGame game = games.get(player.getUniqueId());
        if (game == null) return;

        int slot = event.getSlot();
        for (int cardSlot : PokerGame.CARD_SLOTS) {
            if (slot == cardSlot) {
                game.toggleHold(slot);
                return;
            }
        }
        for (int holdSlot : PokerGame.HOLD_SLOTS) {
            if (slot == holdSlot) {
                game.toggleHold(slot);
                return;
            }
        }
        if (slot == PokerGame.SLOT_DRAW) {
            game.draw();
        } else if (slot == PokerGame.SLOT_PLAY_AGAIN) {
            game.playAgain();
        } else if (slot == PokerGame.SLOT_CLOSE) {
            player.closeInventory();
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (ViewTitles.title(event.getView()).equals(PokerGame.TITLE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        if (!ViewTitles.title(event.getView()).equals(PokerGame.TITLE)) return;
        Player player = (Player) event.getPlayer();
        PokerGame game = games.get(player.getUniqueId());
        if (game != null) {
            game.forceResolveOnClose();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        PokerGame game = games.remove(player.getUniqueId());
        ActiveGames.leave(player.getUniqueId());
        if (game != null) {
            game.forceResolveOnClose();
        }
    }
}
