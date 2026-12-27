package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry.Group;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Which groups of a list of icons are shown, and in what order. */
public final class IconFilter {

    /** Icons under one heading, or without one if {@code group} is null. */
    public record Section(Group group, List<IconEntry> entries) {}

    private static final Comparator<IconEntry> BY_NAME = 
            Comparator.comparing((IconEntry entry) -> entry.sortName).thenComparing(entry -> entry.id);
    private static final Comparator<IconEntry> BY_RANK = Comparator.comparingInt(entry -> entry.rank);

    /** The ids of the groups to show, or empty for all of them. */
    private final Set<String> shown = new HashSet<>();
    private boolean byRank;

    /** Sorting thousands of icons for every typed letter would be slow, so it is kept. */
    private List<IconEntry> sortedFrom;
    private boolean sortedByRank;
    private List<Section> sorted = List.of();

    public IconFilter(boolean byRank) {
        this.byRank = byRank;
    }

    public boolean isByRank() {
        return byRank;
    }

    public void setByRank(boolean byRank) {
        this.byRank = byRank;
    }

    public boolean showsAll() {
        return shown.isEmpty();
    }

    public boolean isChosen(Group group) {
        return shown.contains(group.id());
    }

    /** The chosen groups among these. Others may be left from a list that has changed since. */
    public List<Group> chosen(List<Group> groups) {
        return groups.stream().filter(this::isChosen).toList();
    }

    public void showAll() {
        shown.clear();
    }

    /** Choosing every group is the same as choosing none. */
    public void toggle(Group group, List<Group> groups) {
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

    /** The groups in {@code groups} that have a match: in that order, or the best match first with a query. */
    public List<Section> apply(List<IconEntry> entries, List<Group> groups, String query) {
        forgetMissing(groups);
        sort(entries, groups);
        List<Section> result = new ArrayList<>();
        for (Section section : sorted) {
            if (!showsAll() && !isChosen(section.group())) {
                continue;
            }
            if (!section.entries().isEmpty()) {
                result.add(section);
            }
        }
        return IconSearch.find(result, query);
    }

    /** Frees the icons of the last list. The choices stay. */
    public void clearIcons() {
        sortedFrom = null;
        sorted = List.of();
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
