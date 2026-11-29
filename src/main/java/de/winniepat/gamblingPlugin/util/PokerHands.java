package de.winniepat.gamblingPlugin.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PokerHands {

    public enum HandRank {
        ROYAL_FLUSH("Royal Flush", "royal-flush"),
        STRAIGHT_FLUSH("Straight Flush", "straight-flush"),
        FOUR_OF_A_KIND("Four of a Kind", "four-of-a-kind"),
        FULL_HOUSE("Full House", "full-house"),
        FLUSH("Flush", "flush"),
        STRAIGHT("Straight", "straight"),
        THREE_OF_A_KIND("Three of a Kind", "three-of-a-kind"),
        TWO_PAIR("Two Pair", "two-pair"),
        JACKS_OR_BETTER("Jacks or Better", "jacks-or-better"),
        NOTHING("No Win", "nothing");

        private final String displayName;
        private final String configKey;

        HandRank(String displayName, String configKey) {
            this.displayName = displayName;
            this.configKey = configKey;
        }

        public String displayName() {
            return displayName;
        }

        public String configKey() {
            return configKey;
        }
    }

    private PokerHands() {
    }

    public static HandRank evaluate(List<String> hand) {
        if (hand == null || hand.size() != 5) return HandRank.NOTHING;

        int[] ranks = new int[5];
        char[] suits = new char[5];
        for (int i = 0; i < 5; i++) {
            String card = hand.get(i);
            ranks[i] = rankValue(Cards.rankOf(card));
            suits[i] = Cards.suitOf(card);
        }
        Arrays.sort(ranks);

        boolean flush = suits[0] == suits[1] && suits[1] == suits[2] && suits[2] == suits[3] && suits[3] == suits[4];
        boolean straight = isStraight(ranks);
        boolean royal = straight && ranks[0] == 10 && ranks[4] == 14;

        Map<Integer, Integer> counts = new HashMap<>();
        for (int r : ranks) counts.put(r, counts.getOrDefault(r, 0) + 1);
        List<Integer> freq = new ArrayList<>(counts.values());
        freq.sort(Comparator.reverseOrder());

        if (royal && flush) return HandRank.ROYAL_FLUSH;
        if (straight && flush) return HandRank.STRAIGHT_FLUSH;
        if (freq.get(0) == 4) return HandRank.FOUR_OF_A_KIND;
        if (freq.get(0) == 3 && freq.get(1) == 2) return HandRank.FULL_HOUSE;
        if (flush) return HandRank.FLUSH;
        if (straight) return HandRank.STRAIGHT;
        if (freq.get(0) == 3) return HandRank.THREE_OF_A_KIND;
        if (freq.get(0) == 2 && freq.get(1) == 2) return HandRank.TWO_PAIR;
        if (freq.get(0) == 2) {
            int pairRank = -1;
            for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
                if (e.getValue() == 2) {
                    pairRank = e.getKey();
                    break;
                }
            }
            if (pairRank >= 11) return HandRank.JACKS_OR_BETTER;
        }
        return HandRank.NOTHING;
    }

    private static boolean isStraight(int[] sortedRanks) {
        // Wheel straight A-2-3-4-5
        if (sortedRanks[0] == 2 && sortedRanks[1] == 3 && sortedRanks[2] == 4 && sortedRanks[3] == 5 && sortedRanks[4] == 14) {
            return true;
        }
        for (int i = 1; i < sortedRanks.length; i++) {
            if (sortedRanks[i] != sortedRanks[i - 1] + 1) return false;
        }
        return true;
    }

    private static int rankValue(String rank) {
        switch (rank) {
            case "A": return 14;
            case "K": return 13;
            case "Q": return 12;
            case "J": return 11;
            default: return Integer.parseInt(rank);
        }
    }
}
