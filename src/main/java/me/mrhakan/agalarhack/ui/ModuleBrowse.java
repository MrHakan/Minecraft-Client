package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import me.mrhakan.agalarhack.module.Category;

/**
 * Which modules a menu lists, under which headings and in which order.
 *
 * <p>Free of modules and of Minecraft: it is given what there is to know about each and hands back
 * the same things sorted, so the rules can be tested by themselves.
 */
public final class ModuleBrowse {
    private ModuleBrowse() { }

    /** The orders there are, by the names they are shown under. */
    public enum Sort {
        NAME("Name"), CATEGORY("Category"), RECENT("Recent");

        public final String title;
        Sort(String title) { this.title = title; }

        public static List<String> titles() { return java.util.Arrays.stream(values()).map(sort -> sort.title).toList(); }
        public static Sort of(String title) {
            for (Sort sort : values()) if (sort.title.equals(title)) return sort;
            return NAME;
        }
    }

    /** What the rail on the left can be on: everything, a choice from it, or one category. */
    public record Place(Kind kind, Category category) {
        public enum Kind { ALL, ON, FAVORITES, KEYS, CATEGORY }
        public static final Place ALL = new Place(Kind.ALL, null), ON = new Place(Kind.ON, null), FAVORITES = new Place(Kind.FAVORITES, null), KEYS = new Place(Kind.KEYS, null);
        public static Place of(Category category) { return new Place(Kind.CATEGORY, category); }

        boolean holds(Item<?> item) {
            return switch (kind) {
                case ALL -> true;
                case ON -> item.on;
                case FAVORITES -> item.favorite;
                case KEYS -> item.bound;
                case CATEGORY -> item.category == category;
            };
        }
    }

    /** @param lastUsed when it was last switched, 0 for never */
    public record Item<T>(String name, Category category, boolean on, boolean favorite, boolean bound, double lastUsed, T source) { }

    /** @param title "" for a list that needs no heading @param category the name of the category it is, or null */
    public record Section<T>(String title, String category, List<T> items) { }

    /**
     * @param query what was searched for. {@code items} have to match it already; it is needed here because a module that is
     *              called so was meant, and one that only mentions it in its description comes after those. A search looks
     *              everywhere: whoever types a name should not have to be in the right place for it.
     */
    public static <T> List<Section<T>> arrange(List<Item<T>> items, String query, Place place, Sort sort) {
        Comparator<Item<T>> byName = Comparator.comparing(Item::name, String.CASE_INSENSITIVE_ORDER);
        List<Item<T>> sorted = new ArrayList<>(items);
        sorted.sort(byName);
        List<Section<T>> sections = new ArrayList<>();
        String wanted = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (!wanted.isEmpty()) {
            Comparator<Item<T>> best = Comparator.comparingInt(item -> item.name.toLowerCase(Locale.ROOT).startsWith(wanted) ? 0 : 1);
            sorted.sort(best.thenComparing(byName));
            Predicate<Item<T>> named = item -> item.name.toLowerCase(Locale.ROOT).contains(wanted);
            boolean any = sorted.stream().anyMatch(named);
            add(sections, "", null, sorted, named);
            add(sections, any ? "Related" : "", null, sorted, named.negate());
            return sections;
        }
        sorted.removeIf(item -> !place.holds(item));
        // One category has no categories to be sorted into.
        Sort order = sort == Sort.CATEGORY && place.kind == Place.Kind.CATEGORY ? Sort.NAME : sort;
        switch (order) {
            case NAME -> {
                boolean split = place.kind != Place.Kind.FAVORITES && sorted.stream().anyMatch(Item::favorite) && !sorted.stream().allMatch(Item::favorite);
                if (split) add(sections, "Favorites", null, sorted, Item::favorite);
                add(sections, split ? "Others" : "", null, sorted, split ? item -> !item.favorite : item -> true);
            }
            case CATEGORY -> {
                for (Category category : Category.values()) add(sections, category.name, category.name, sorted, item -> item.category == category);
            }
            case RECENT -> {
                boolean both = sorted.stream().anyMatch(item -> item.lastUsed == 0) && sorted.stream().anyMatch(item -> item.lastUsed != 0);
                sorted.sort(Comparator.comparingDouble((Item<T> item) -> item.lastUsed).reversed().thenComparing(byName));
                add(sections, both ? "Used lately" : "", null, sorted, item -> item.lastUsed != 0);
                add(sections, both ? "Not used yet" : "", null, sorted, item -> item.lastUsed == 0);
            }
        }
        return sections;
    }

    private static <T> void add(List<Section<T>> sections, String title, String category, List<Item<T>> from, Predicate<Item<T>> which) {
        List<T> items = from.stream().filter(which).map(Item::source).toList();
        if (!items.isEmpty()) sections.add(new Section<>(title, category, items));
    }
}
