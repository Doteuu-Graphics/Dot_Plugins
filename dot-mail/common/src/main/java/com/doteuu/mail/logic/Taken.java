package com.doteuu.mail.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What one player has read and taken. It is kept in the player's own file, next to the inventory: both are written
 * in one go, so after a crash or a restored backup an item is in the bag or in the letter, never in both or neither.
 *
 * @param read  ids of letters
 * @param items for a letter's id how many of each of its items were taken, in the letter's order
 */
public record Taken(Set<String> read, Map<String, List<Integer>> items) {
    public static final Taken NOTHING = new Taken(Set.of(), Map.of());

    public boolean hasRead(Mail m) {
        return read.contains(m.id());
    }

    /** How many of its items are still in the letter, in the letter's order. */
    public List<Integer> left(Mail m) {
        List<Integer> taken = items.getOrDefault(m.id(), List.of());
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < m.items().size(); i++) {
            left.add(Math.max(0, m.items().get(i).count() - (i < taken.size() ? taken.get(i) : 0)));
        }
        return left;
    }

    public boolean empty(Mail m) {
        return left(m).stream().allMatch(n -> n == 0);
    }

    public Taken reading(Mail m) {
        Set<String> more = new TreeSet<>(read);
        more.add(m.id());
        return new Taken(Set.copyOf(more), items);
    }

    /** So many more of each item were taken. */
    public Taken taking(Mail m, List<Integer> given) {
        List<Integer> before = items.getOrDefault(m.id(), List.of());
        List<Integer> sum = new ArrayList<>();
        for (int i = 0; i < m.items().size(); i++) {
            sum.add((i < before.size() ? before.get(i) : 0) + given.get(i));
        }
        Map<String, List<Integer>> more = new HashMap<>(items);
        more.put(m.id(), List.copyOf(sum));
        return new Taken(read, Map.copyOf(more));
    }

    /** Without letters that are gone for good. */
    public Taken without(Set<String> gone) {
        if (read.stream().noneMatch(gone::contains) && items.keySet().stream().noneMatch(gone::contains)) {
            return this;
        }
        Set<String> reads = new TreeSet<>(read);
        reads.removeAll(gone);
        Map<String, List<Integer>> rest = new HashMap<>(items);
        rest.keySet().removeAll(gone);
        return new Taken(Set.copyOf(reads), Map.copyOf(rest));
    }
}
