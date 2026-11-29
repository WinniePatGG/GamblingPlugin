package de.winniepat.gamblingPlugin.gui.game;

import de.winniepat.gamblingPlugin.GamblingPlugin;
import de.winniepat.gamblingPlugin.gui.PokerGUI;
import de.winniepat.gamblingPlugin.util.ActiveGames;
import de.winniepat.gamblingPlugin.util.Cards;
import de.winniepat.gamblingPlugin.util.CasinoItems;
import de.winniepat.gamblingPlugin.util.PokerHands;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class PokerGame {

    public static final String TITLE = "§5§lVideo Poker";

    public static final int[] CARD_SLOTS = {11, 12, 13, 14, 15};
    public static final int[] HOLD_SLOTS = {20, 21, 22, 23, 24};
    public static final int SLOT_DRAW = 40;
    public static final int SLOT_PLAY_AGAIN = 38;
    public static final int SLOT_CLOSE = 42;
    public static final int SLOT_BET = 36;
    public static final int SLOT_INFO = 31;

    private enum Phase { HOLD, RESULT }

    private final Player player;
    private final UUID uuid;
    private final Inventory inv;
    private final Random random = new Random();

    private final List<String> hand = new ArrayList<>();
    private final boolean[] held = new boolean[5];
    private List<String> deck = new ArrayList<>();

    private double bet;
    private Phase phase = Phase.HOLD;
    private boolean resolved;
    private String resultText;

    public PokerGame(Player player, double bet) {
        this.player = player;
        this.uuid = player.getUniqueId();
        this.bet = bet;
        this.inv = Bukkit.createInventory(null, 45, TITLE);
    }

    public Inventory inventory() {
        return inv;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void start() {
        ActiveGames.join(uuid, "poker");
        dealNewHand();
        render();
        player.openInventory(inv);
        player.sendMessage("§7Your bet: §a" + CasinoItems.money(bet) + " §8| §7Click cards to HOLD, then DRAW.");
    }

    private void dealNewHand() {
        hand.clear();
        for (int i = 0; i < 5; i++) held[i] = false;
        deck = Cards.newShuffledDeck(random);
        for (int i = 0; i < 5; i++) hand.add(drawCard());
        phase = Phase.HOLD;
        resolved = false;
        resultText = null;
    }

    private String drawCard() {
        if (deck.isEmpty()) deck = Cards.newShuffledDeck(random);
        return deck.remove(deck.size() - 1);
    }

    public void toggleHold(int slot) {
        if (phase != Phase.HOLD || resolved) return;
        for (int i = 0; i < CARD_SLOTS.length; i++) {
            if (CARD_SLOTS[i] == slot || HOLD_SLOTS[i] == slot) {
                held[i] = !held[i];
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, held[i] ? 1.8f : 1.2f);
                render();
                return;
            }
        }
    }

    public void draw() {
        if (phase != Phase.HOLD || resolved) return;
        for (int i = 0; i < 5; i++) {
            if (!held[i]) {
                hand.set(i, drawCard());
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.2f);
        evaluateAndResolve();
    }

    private void evaluateAndResolve() {
        phase = Phase.RESULT;
        resolved = true;

        PokerHands.HandRank rank = PokerHands.evaluate(hand);
        double multiplier = payout(rank.configKey());
        double returned = bet * multiplier;
        double profit = returned - bet;

        if (returned > 0) {
            deposit(returned);
        }

        GamblingPlugin.getInstance().getPlayerData().recordRound(uuid, player.getName(), bet, returned);
        if (profit > 0) {
            GamblingPlugin.getInstance().getPlayerData().addWin(uuid, player.getName(), profit);
            GamblingPlugin.getInstance().getPlayerData().save();
        }

        if (rank == PokerHands.HandRank.NOTHING) {
            resultText = "§c" + rank.displayName() + " - you lost " + CasinoItems.money(bet);
            if (player.isOnline()) player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0.9f);
        } else {
            resultText = "§a" + rank.displayName() + "! §7Returned §a" + CasinoItems.money(returned)
                    + " §7(+" + CasinoItems.money(profit) + ")";
            if (player.isOnline()) player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        }

        if (player.isOnline()) player.sendMessage(resultText);

        ActiveGames.leave(uuid);
        render();
    }

    private double payout(String key) {
        String path = "poker.payouts." + key;
        double def;
        switch (key) {
            case "royal-flush": def = 250.0; break;
            case "straight-flush": def = 50.0; break;
            case "four-of-a-kind": def = 25.0; break;
            case "full-house": def = 9.0; break;
            case "flush": def = 6.0; break;
            case "straight": def = 4.0; break;
            case "three-of-a-kind": def = 3.0; break;
            case "two-pair": def = 2.0; break;
            case "jacks-or-better": def = 1.0; break;
            default: def = 0.0; break;
        }
        return GamblingPlugin.getInstance().getConfig().getDouble(path, def);
    }

    private void deposit(double amount) {
        OfflinePlayer target = player.isOnline() ? player : Bukkit.getOfflinePlayer(uuid);
        GamblingPlugin.getInstance().getEconomy().depositPlayer(target, amount);
    }

    public void playAgain() {
        if (phase != Phase.RESULT) return;
        if (GamblingPlugin.getInstance().getEconomy().getBalance(player) < bet) {
            player.sendMessage("§cYou need at least §e" + CasinoItems.money(bet) + " §cto play again.");
            return;
        }
        GamblingPlugin.getInstance().getEconomy().withdrawPlayer(player, bet);
        ActiveGames.join(uuid, "poker");
        dealNewHand();
        render();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.4f);
    }

    public void forceResolveOnClose() {
        if (phase == Phase.HOLD && !resolved) {
            player.sendMessage("§cYou closed the table mid-hand! §7Drawing remaining cards...");
            draw();
        }
        ActiveGames.leave(uuid);
        PokerGUI.forget(uuid);
    }

    public void render() {
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, CasinoItems.pane(Material.GRAY_STAINED_GLASS_PANE, " "));
        }

        inv.setItem(4, CasinoItems.item(Material.PAPER, "§5§lVideo Poker", "§7Hold cards, then draw for the best hand."));

        for (int i = 0; i < 5; i++) {
            String card = i < hand.size() ? hand.get(i) : null;
            if (card != null) {
                inv.setItem(CARD_SLOTS[i], Cards.item(card));
            }
            if (phase == Phase.HOLD) {
                if (held[i]) {
                    inv.setItem(HOLD_SLOTS[i], CasinoItems.item(Material.LIME_DYE, "§a§lHELD", "§7Click to release."));
                } else {
                    inv.setItem(HOLD_SLOTS[i], CasinoItems.item(Material.GRAY_DYE, "§7Hold", "§7Click to hold this card."));
                }
            } else {
                inv.setItem(HOLD_SLOTS[i], held[i]
                        ? CasinoItems.item(Material.LIME_DYE, "§a§lHELD")
                        : CasinoItems.pane(Material.GRAY_STAINED_GLASS_PANE, " "));
            }
        }

        inv.setItem(SLOT_BET, CasinoItems.model(Material.PAPER, 1010, "§eBet: " + CasinoItems.money(bet)));

        if (phase == Phase.HOLD) {
            inv.setItem(SLOT_INFO, CasinoItems.item(Material.PAPER, "§fSelect cards to HOLD", "§7Then click Draw."));
            inv.setItem(SLOT_DRAW, CasinoItems.model(Material.PAPER, 1011, "§a§lDRAW", "§7Replace unheld cards."));
            inv.setItem(SLOT_PLAY_AGAIN, CasinoItems.pane(Material.GRAY_STAINED_GLASS_PANE, " "));
            inv.setItem(SLOT_CLOSE, CasinoItems.model(Material.PAPER, 1012, "§c§lClose"));
        } else {
            inv.setItem(SLOT_INFO, CasinoItems.item(Material.PAPER, resultText == null ? "§7Round over" : resultText));
            inv.setItem(SLOT_DRAW, CasinoItems.pane(Material.GRAY_STAINED_GLASS_PANE, " "));
            inv.setItem(SLOT_PLAY_AGAIN, CasinoItems.model(Material.PAPER, 1011, "§a§lPLAY AGAIN", "§7Bet " + CasinoItems.money(bet) + " again."));
            inv.setItem(SLOT_CLOSE, CasinoItems.model(Material.PAPER, 1012, "§c§lClose"));
        }
    }
}
