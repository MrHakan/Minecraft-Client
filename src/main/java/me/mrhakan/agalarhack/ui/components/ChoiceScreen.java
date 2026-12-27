package me.mrhakan.agalarhack.ui.components;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import me.mrhakan.agalarhack.ui.WindowScreen;
import net.minecraft.client.gui.screens.Screen;

/** Picks one of a list too long to step through in place. */
public final class ChoiceScreen extends WindowScreen {
    private final List<String> choices;
    private final Function<String, String> label;
    private final Consumer<String> selected;

    public ChoiceScreen(Screen parent, String title, List<String> choices, Consumer<String> selected) {
        this(parent, title, choices, choice -> choice, selected);
    }

    /** @param label what to show for a choice, where the choice itself is an identifier */
    public ChoiceScreen(Screen parent, String title, List<String> choices, Function<String, String> label, Consumer<String> selected) {
        super(parent, title, 300, 340);
        this.choices = List.copyOf(choices);
        this.label = label;
        this.selected = selected;
    }

    @Override protected String hint() { return null; }

    @Override
    protected void build() {
        for (String choice : choices) {
            rows.fullRow(box -> List.of(new GoalRow(box.x(), 0, box.width(), box.height(), label.apply(choice), "", () -> false, () -> {
                selected.accept(choice);
                onClose();
            }, null)));
        }
        if (choices.isEmpty()) rows.note("Nothing to choose from", "");
    }
}
