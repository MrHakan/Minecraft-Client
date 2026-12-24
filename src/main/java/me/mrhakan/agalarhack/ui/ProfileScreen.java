package me.mrhakan.agalarhack.ui;

import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.managers.ProfileManager;
import me.mrhakan.agalarhack.ui.components.ConfirmScreen;
import me.mrhakan.agalarhack.ui.components.ProfileRow;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiField;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * Saved profiles as a list you pick from.
 *
 * <p>Actions apply to the selected profile. The field above names something new: a profile to save
 * into, the copy a duplicate makes, or what a rename turns the selected one into.
 */
public final class ProfileScreen extends WindowScreen {
    private String selected;
    private String typed = "";
    private UiField name;

    public ProfileScreen(Screen parent) {
        super(parent, "Profiles", 420, 290);
        String active = AgalarHackClient.PROFILES.getActiveProfile();
        selected = active == null || active.isBlank() ? null : active;
    }

    private static ProfileManager profiles() { return AgalarHackClient.PROFILES; }

    @Override protected int bannerHeight() { return 26; }
    @Override protected boolean fitsContent() { return false; }
    @Override protected void drawBanner(GuiGraphicsExtractor g, Box banner) { }

    @Override
    protected void build() {
        UiButton save = UiButton.primary("Save current", this::saveCurrent);
        int right = window.right() - PAD;
        fixed(save.bounds(right - save.getWidth(), window.y() + HEADER, save.getWidth(), UiButton.HEIGHT));
        name = new UiField(font, window.x() + PAD, window.y() + HEADER, save.getX() - 5 - window.x() - PAD, UiButton.HEIGHT, "Profile name");
        name.hint(selected == null ? "Name a new profile" : "New name, or save over " + selected);
        name.setMaxLength(64);
        name.setValue(typed);
        name.setResponder(text -> typed = text);
        fixed(name);

        List<String> saved = profiles().list();
        if (selected != null && !saved.contains(selected)) selected = null;
        String active = profiles().getActiveProfile(), bound = profiles().getBoundProfile(minecraft);
        for (String profile : saved) {
            boolean here = profile.equalsIgnoreCase(String.valueOf(bound));
            String note = (profile.equals(active) ? "Loaded" : "") + (here ? (profile.equals(active) ? ", " : "") + "Bound to this server" : "");
            rows.fullRow(box -> List.of(new ProfileRow(box.x(), 0, box.width(), box.height(), profile, note,
                    () -> profile.equals(selected), () -> { selected = profile; refresh(); }, () -> load(profile))));
        }
        if (saved.isEmpty()) rows.note("No profiles yet", "One keeps your modules, keys, targets and HUD layout together.");

        action(UiButton.plain("Import", () -> attempt(() -> {
            String target = newName("Name the profile you are importing");
            profiles().importJson(target, minecraft.keyboardHandler.getClipboard());
            chosen(target);
            return "Imported " + target;
        })).tooltip("Make a profile from copied JSON, under the name above"));
        if (selected == null) return;
        String profile = selected;
        action(UiButton.plain("Export", () -> attempt(() -> {
            minecraft.keyboardHandler.setClipboard(profiles().exportJson(profile));
            return "Copied " + profile + " as JSON";
        })));
        action(UiButton.plain("Duplicate", () -> attempt(() -> {
            String target = newName("Name the copy first");
            profiles().duplicate(profile, target);
            chosen(target);
            return "Copied " + profile + " to " + target;
        })));
        action(UiButton.plain("Rename", () -> attempt(() -> {
            String target = newName("Type the new name first");
            profiles().rename(profile, target);
            chosen(target);
            return "Renamed " + profile + " to " + target;
        })));
        boolean boundHere = profile.equalsIgnoreCase(String.valueOf(bound));
        action(UiButton.plain(boundHere ? "Unbind" : "Bind here", () -> attempt(() -> {
            if (boundHere) {
                profiles().unbindCurrentServer(minecraft);
                return "This server no longer loads a profile";
            }
            profiles().bindCurrentServer(minecraft, profile);
            return profile + " will load whenever you join this server";
        })).tooltip("Load a profile whenever you join the server you are on"));
        action(UiButton.danger("Delete", () -> confirmDelete(profile)));
        action(UiButton.primary("Load", () -> load(profile)));
    }

    private void saveCurrent() {
        attempt(() -> {
            String target = typed.isBlank() ? selected : typed.trim();
            if (target == null) throw new IllegalArgumentException("Name the profile first");
            profiles().save(target);
            chosen(target);
            return "Saved " + target;
        });
    }

    private void load(String profile) {
        attempt(() -> {
            profiles().load(profile);
            selected = profile;
            return "Loaded " + profile;
        });
    }

    private String newName(String otherwise) {
        if (typed.isBlank()) throw new IllegalArgumentException(otherwise);
        return typed.trim();
    }

    private void chosen(String profile) {
        selected = profile;
        typed = "";
    }

    /** Deleting removes the only copy of a profile, so it asks first. */
    private void confirmDelete(String profile) {
        minecraft.gui.setScreen(new ConfirmScreen(this, "Delete " + profile + "?",
                List.of("Its settings, HUD layout and target policy are removed.",
                        "Any server or dimension bound to it loses the binding.",
                        "This cannot be undone."),
                "Delete " + profile, () -> attempt(() -> {
                    profiles().delete(profile);
                    selected = null;
                    return "Deleted " + profile;
                })));
    }

    private void attempt(java.util.function.Supplier<String> action) {
        try {
            say(action.get(), true);
        } catch (RuntimeException failure) {
            say(failure.getMessage() == null ? "That did not work" : failure.getMessage(), false);
        }
        refresh();
    }
}
