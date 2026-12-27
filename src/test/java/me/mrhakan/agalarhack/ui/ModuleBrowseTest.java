package me.mrhakan.agalarhack.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Item;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Place;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Section;
import me.mrhakan.agalarhack.ui.ModuleBrowse.Sort;
import org.junit.jupiter.api.Test;

class ModuleBrowseTest {
    private static final List<Item<String>> ALL = List.of(
            item("Zoom", Category.RENDER, false, false, true, 0),
            item("Aura", Category.COMBAT, true, false, true, 50),
            item("flight", Category.MOVEMENT, false, true, false, 90),
            item("ElytraInfo", Category.PLAYER, false, false, false, 0),
            item("Sprint", Category.MOVEMENT, true, false, false, 70));

    private static Item<String> item(String name, Category category, boolean on, boolean favorite, boolean bound, double used) {
        return new Item<>(name, category, on, favorite, bound, used, name);
    }

    /** "Title: a, b" for each section. */
    private static List<String> shown(List<Section<String>> sections) {
        return sections.stream().map(section -> (section.title().isEmpty() ? "" : section.title() + ": ") + String.join(", ", section.items())).toList();
    }

    private static List<String> list(Place place, Sort sort) { return shown(ModuleBrowse.arrange(ALL, "", place, sort)); }

    @Test void favoritesStandFirstUnderAHeadingThatSaysSo() {
        assertEquals(List.of("Favorites: flight", "Others: Aura, ElytraInfo, Sprint, Zoom"), list(Place.ALL, Sort.NAME));
        // Without any there is nothing to tell apart, and a heading would say nothing.
        assertEquals(List.of("Aura, Zoom"), shown(ModuleBrowse.arrange(ALL.subList(0, 2), "", Place.ALL, Sort.NAME)));
    }

    @Test void theRailAnswersWhatIsOnWhatIsLikedAndWhatHasAKey() {
        assertEquals(List.of("Aura, Sprint"), list(Place.ON, Sort.NAME));
        assertEquals(List.of("flight"), list(Place.FAVORITES, Sort.NAME));
        assertEquals(List.of("Aura, Zoom"), list(Place.KEYS, Sort.NAME));
        assertEquals(List.of("Favorites: flight", "Others: Sprint"), list(Place.of(Category.MOVEMENT), Sort.NAME));
        assertEquals(List.of(), list(Place.of(Category.WORLD), Sort.NAME));
    }

    @Test void byCategoryEachHasItsHeadingAndOneAloneHasNone() {
        assertEquals(List.of("Combat: Aura", "Movement: flight, Sprint", "Player: ElytraInfo", "Render: Zoom"), list(Place.ALL, Sort.CATEGORY));
        assertEquals("Combat", ModuleBrowse.arrange(ALL, "", Place.ALL, Sort.CATEGORY).getFirst().category());
        assertEquals(list(Place.of(Category.MOVEMENT), Sort.NAME), list(Place.of(Category.MOVEMENT), Sort.CATEGORY));
    }

    @Test void whatWasUsedLastComesFirstAndWhatNeverWasComesUnderItsOwnHeading() {
        assertEquals(List.of("Used lately: flight, Sprint, Aura", "Not used yet: ElytraInfo, Zoom"), list(Place.ALL, Sort.RECENT));
        assertEquals(List.of("Sprint, Aura"), list(Place.ON, Sort.RECENT));
    }

    /** Nobody should have to be in the right place to find something by its name. */
    @Test void aSearchLooksEverywhereAndPutsWhatIsCalledSoFirst() {
        assertEquals(List.of("flight", "Related: Aura, ElytraInfo, Sprint, Zoom"), shown(ModuleBrowse.arrange(ALL, " FLI ", Place.of(Category.COMBAT), Sort.RECENT)));
        // The start of a name is worth more than its middle.
        assertEquals(List.of("ZoomOut, AutoZoom"), shown(ModuleBrowse.arrange(List.of(item("AutoZoom", Category.MISC, false, false, false, 0), item("ZoomOut", Category.MISC, false, false, false, 0)),
                "zoom", Place.ALL, Sort.NAME)));
        // Found by their descriptions only: there is nothing for them to be related to.
        assertEquals(List.of("Aura, Sprint"), shown(ModuleBrowse.arrange(List.of(ALL.get(4), ALL.get(1)), "fall damage", Place.ALL, Sort.NAME)));
    }

    @Test void nothingIsLostOrListedTwice() {
        for (Sort sort : Sort.values()) {
            List<String> listed = ModuleBrowse.arrange(ALL, "", Place.ALL, sort).stream().flatMap(section -> section.items().stream()).toList();
            assertEquals(ALL.size(), listed.size(), sort.title);
            assertTrue(listed.containsAll(ALL.stream().map(Item::source).toList()), sort.title);
            assertEquals(sort, Sort.of(sort.title));
        }
        assertEquals(Sort.NAME, Sort.of("gone"));
    }
}
