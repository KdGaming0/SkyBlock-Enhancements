package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.IconEntry.Group;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Which groups of a list of icons are shown, and in what order. */
final class IconFilter {

    /** Icons under one heading, or without one if {@code group} is null. */
    record Section(Group group, List<IconEntry> entries) {}

    private static final Comparator<IconEntry> BY_NAME = Comparator.comparing(entry -> entry.searchText);
    private static final Comparator<IconEntry> BY_RANK = Comparator.comparingInt(entry -> entry.rank);

    /** The ids of the groups to show, or empty for all of them. */
    private final Set<String> shown = new HashSet<>();
    private boolean byRank;

    /** Sorting thousands of icons for every typed letter would be slow, so it is kept. */
    private List<IconEntry> sortedFrom;
    private boolean sortedByRank;
    private List<Section> sorted = List.of();

    IconFilter(boolean byRank) {
        this.byRank = byRank;
    }

    boolean isByRank() {
        return byRank;
    }

    void setByRank(boolean byRank) {
        this.byRank = byRank;
    }

    boolean showsAll() {
        return shown.isEmpty();
    }

    boolean isChosen(Group group) {
        return shown.contains(group.id());
    }

    /** The chosen groups among these. Others may be left from a list that has changed since. */
    List<Group> chosen(List<Group> groups) {
        return groups.stream().filter(this::isChosen).toList();
    }

    void showAll() {
        shown.clear();
    }

    /** Choosing every group is the same as choosing none. */
    void toggle(Group group, List<Group> groups) {
        if (!shown.remove(group.id())) {
            shown.add(group.id());
        }
        forgetMissing(groups);
        if (shown.size() == groups.size()) {
            shown.clear();
        }
    }

    /** The groups can differ per world. A choice of only missing ones would hide every icon. */
    private void forgetMissing(List<Group> groups) {
        shown.retainAll(groups.stream().map(Group::id).toList());
    }

    /** The groups in {@code groups} that have a match, in that order. {@code query} is lowercase. */
    List<Section> apply(List<IconEntry> entries, List<Group> groups, String query) {
        forgetMissing(groups);
        sort(entries, groups);
        List<Section> result = new ArrayList<>();
        for (Section section : sorted) {
            if (!showsAll() && !isChosen(section.group())) {
                continue;
            }
            List<IconEntry> matches = query.isEmpty() ? section.entries() : search(section.entries(), query);
            if (!matches.isEmpty()) {
                result.add(new Section(section.group(), matches));
            }
        }
        return result;
    }

    /** Frees the icons of the last list. The choices stay. */
    void clearIcons() {
        sortedFrom = null;
        sorted = List.of();
    }

    static List<IconEntry> search(List<IconEntry> entries, String query) {
        return entries.stream().filter(entry -> entry.searchText.contains(query)).toList();
    }

    private void sort(List<IconEntry> entries, List<Group> groups) {
        if (entries == sortedFrom && byRank == sortedByRank) {
            return;
        }
        Map<Group, List<IconEntry>> byGroup = new LinkedHashMap<>();
        groups.forEach(group -> byGroup.put(group, new ArrayList<>()));
        for (IconEntry entry : entries) {
            byGroup.get(entry.group).add(entry);
        }
        Comparator<IconEntry> order = byRank ? BY_RANK.thenComparing(BY_NAME) : BY_NAME;
        byGroup.values().forEach(list -> list.sort(order));
        sorted = byGroup.entrySet().stream()
                .map(group -> new Section(group.getKey(), List.copyOf(group.getValue())))
                .toList();
        sortedFrom = entries;
        sortedByRank = byRank;
    }
}
