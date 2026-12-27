package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconFilter.Section;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * Finds icons by what players call them. Every typed word has to match, in any order: a word of the name or
 * id, words without the space between them such as {@code darkclay}, or the first letters of the name such as
 * {@code aotv} for Aspect of the Void, also with two of them swapped. Typos only count if nothing matches
 * without them. The best matches come first.
 */
public final class IconSearch {

    private static final int NO_MATCH = -1;
    // What a typed word costs, by how it matches. Lower is better.
    private static final int WHOLE_WORD = 0;
    private static final int START_OF_WORD = 1;
    private static final int INITIALS = 2;
    private static final int PART_OF_WORD = 3;
    private static final int FIRST_INITIALS = 4;
    private static final int SWAPPED_INITIALS = 5;
    private static final int TYPO = 6;

    private static final int MIN_FIRST_INITIALS = 3;
    private static final int MIN_SWAPPED_INITIALS = 4;
    private static final int MIN_TYPO = 4;
    /** From this length on, a word can have two typos. */
    private static final int MIN_TWO_TYPOS = 7;

    /** Every item of the game has it, so it says nothing. */
    private static final String MINECRAFT = "minecraft:";

    /** The name and id of an icon, split into words once. */
    static final class Text {

        private final String[] name;
        /** Its words with spaces between them. */
        private final String id;
        /** The first letter of each word, and all of a number: {@code pd7000} for Personal Deletor 7000. */
        private final String initials;

        Text(String name, String id) {
            this.name = words(name);
            this.id = String.join(" ", words(id));
            StringBuilder letters = new StringBuilder();
            for (String word : this.name) {
                letters.append(Character.isDigit(word.charAt(0)) ? word : word.substring(0, 1));
            }
            this.initials = letters.toString();
        }

        /** {@link #NO_MATCH}, or how far this is from the words, where 0 is exactly the name. */
        private int cost(String[] query, boolean typos) {
            int total = 0;
            for (String word : query) {
                int cost = cost(word);
                if (cost == NO_MATCH && typos) {
                    cost = typoCost(word);
                }
                if (cost == NO_MATCH) {
                    return NO_MATCH;
                }
                total += cost;
            }
            return 2 * total + (name.length > query.length ? 1 : 0); // "Diamond" before "Diamond Sword".
        }

        private int cost(String typed) {
            boolean start = false;
            boolean part = id.contains(typed);
            for (int i = 0; i < name.length; i++) {
                if (name[i].equals(typed)) {
                    return WHOLE_WORD;
                }
                start |= name[i].startsWith(typed);
                part |= name[i].contains(typed) || isWithoutSpaces(typed, i);
            }
            if (start) {
                return START_OF_WORD;
            }
            int length = typed.length();
            if (length > 1 && initials.equals(typed)) {
                return INITIALS;
            }
            if (part) {
                return PART_OF_WORD;
            }
            if (length >= MIN_FIRST_INITIALS && initials.startsWith(typed)) {
                return FIRST_INITIALS;
            }
            return length >= MIN_SWAPPED_INITIALS && isSwapped(typed, initials) ? SWAPPED_INITIALS : NO_MATCH;
        }

        /** Whether this is the words from {@code first} on, where the last one can be cut off. */
        private boolean isWithoutSpaces(String typed, int first) {
            int at = 0;
            for (int i = first; i < name.length && typed.startsWith(name[i], at); i++) {
                at += name[i].length();
                if (i + 1 < name.length && name[i + 1].startsWith(typed.substring(at))) {
                    return true;
                }
            }
            return false;
        }

        private int typoCost(String typed) {
            if (typed.length() < MIN_TYPO) {
                return NO_MATCH;
            }
            int allowed = typed.length() < MIN_TWO_TYPOS ? 1 : 2;
            int fewest = allowed + 1;
            for (String word : name) {
                // Hardly anyone mistypes the first letter, and this rules out most words.
                int first = word.indexOf(typed.charAt(0));
                if ((first == 0 || first == 1) && word.length() >= typed.length() - allowed) {
                    fewest = Math.min(fewest, typos(typed, word));
                }
            }
            return fewest <= allowed ? TYPO + fewest : NO_MATCH;
        }
    }

    private record Match(IconEntry entry, int cost) {}

    private record Ranked(Section section, int cost) {}

    private IconSearch() {}

    /** The matching icons of each section that has any. Equally good ones stay in order. */
    public static List<Section> find(List<Section> sections, String query) {
        String lower = query.strip().toLowerCase(Locale.ROOT);
        String[] words = words(lower.startsWith(MINECRAFT) ? lower.substring(MINECRAFT.length()) : lower);
        if (words.length == 0) {
            return sections;
        }
        List<Section> found = find(sections, entry -> entry.searchText().cost(words, false));
        return found.isEmpty() ? find(sections, entry -> entry.searchText().cost(words, true)) : found;
    }

    private static List<Section> find(List<Section> sections, ToIntFunction<IconEntry> costOf) {
        List<Ranked> found = new ArrayList<>();
        for (Section section : sections) {
            List<Match> matches = new ArrayList<>();
            for (IconEntry entry : section.entries()) {
                int cost = costOf.applyAsInt(entry);
                if (cost != NO_MATCH) {
                    matches.add(new Match(entry, cost));
                }
            }
            if (!matches.isEmpty()) {
                matches.sort(Comparator.comparingInt(Match::cost));
                Section sorted = new Section(section.group(), matches.stream().map(Match::entry).toList());
                found.add(new Ranked(sorted, matches.getFirst().cost()));
            }
        }
        found.sort(Comparator.comparingInt(Ranked::cost));
        return found.stream().map(Ranked::section).toList();
    }

    /** In lowercase and without accents and apostrophes. Anything else than letters and digits is a space. */
    static String[] words(String text) {
        String plain = text.toLowerCase(Locale.ROOT);
        if (!plain.chars().allMatch(c -> c < 128)) {
            plain = Normalizer.normalize(plain, Normalizer.Form.NFD);
        }
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (Character.isLetterOrDigit(c) || Character.isSurrogate(c)) {
                word.append(c);
            } else if (c != '\'' && c != '’' && Character.getType(c) != Character.NON_SPACING_MARK && !word.isEmpty()) {
                words.add(word.toString());
                word.setLength(0);
            }
        }
        if (!word.isEmpty()) {
            words.add(word.toString());
        }
        return words.toArray(String[]::new);
    }

    /** Whether two letters next to each other are the other way around, and nothing else is different. */
    private static boolean isSwapped(String typed, String word) {
        if (typed.length() != word.length()) {
            return false;
        }
        int i = 0;
        while (i < typed.length() && typed.charAt(i) == word.charAt(i)) {
            i++;
        }
        return i + 1 < typed.length()
                && typed.charAt(i) == word.charAt(i + 1)
                && typed.charAt(i + 1) == word.charAt(i)
                && typed.regionMatches(i + 2, word, i + 2, typed.length() - i - 2);
    }

    /**
     * How many letters are wrong, missing, too many or swapped with the next, compared to the start of
     * {@code word} that is closest, since the rest may not be typed yet.
     */
    static int typos(String typed, String word) {
        int length = typed.length();
        int[] beforeLast = new int[length + 1];
        int[] last = new int[length + 1];
        int[] current = new int[length + 1];
        for (int i = 0; i <= length; i++) {
            last[i] = i;
        }
        int fewest = length;
        for (int j = 1; j <= word.length(); j++) {
            char c = word.charAt(j - 1);
            current[0] = j;
            for (int i = 1; i <= length; i++) {
                int wrong = last[i - 1] + (typed.charAt(i - 1) == c ? 0 : 1);
                current[i] = Math.min(wrong, 1 + Math.min(last[i], current[i - 1]));
                if (i > 1 && j > 1 && typed.charAt(i - 1) == word.charAt(j - 2) && typed.charAt(i - 2) == c) {
                    current[i] = Math.min(current[i], beforeLast[i - 2] + 1);
                }
            }
            fewest = Math.min(fewest, current[length]);
            int[] reused = beforeLast;
            beforeLast = last;
            last = current;
            current = reused;
        }
        return fewest;
    }
}
