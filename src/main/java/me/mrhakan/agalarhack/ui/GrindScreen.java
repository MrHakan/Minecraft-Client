package me.mrhakan.agalarhack.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.CraftingPlan;
import me.mrhakan.agalarhack.services.GrindBook;
import me.mrhakan.agalarhack.services.GrindExecutor;
import me.mrhakan.agalarhack.services.SurvivalProgression;
import me.mrhakan.agalarhack.services.TaskRunner;
import me.mrhakan.agalarhack.ui.components.GoalRow;
import me.mrhakan.agalarhack.ui.components.UiButton;
import me.mrhakan.agalarhack.ui.components.UiField;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * AutoGrind's own screen: while it is idle, what it can be sent for and what that takes; while it
 * works, the plan and where in it things are.
 *
 * <p>It works on in the background with this closed. Opening it pauses nothing but the hands: a player
 * with a screen open cannot dig, here or anywhere else.
 */
public final class GrindScreen extends WindowScreen {
    private static final int MOST = 512;

    /** Something to be chosen: a campaign, or one item. */
    private record Choice(String id, String title, String note, SurvivalProgression.Tier tier) { }

    private final GrindExecutor grind = ClientServices.require(GrindExecutor.class);
    private String typed = "";
    private int count = 1;
    private Choice chosen = campaigns().getFirst();
    private boolean wasBusy;
    private int completed = -1;

    public GrindScreen(Screen parent) { super(parent, MenuTools.Place.GRIND); }

    private boolean busy() { return grind.running() || grind.state() == TaskRunner.State.NEEDS_MOVEMENT; }

    @Override protected int bannerHeight() { return busy() ? 34 : 26; }
    @Override protected String hint() {
        return busy() ? "It goes on behind this, and with it closed" : "A click picks something and says what it takes, a double click starts it";
    }

    @Override
    protected void build() {
        wasBusy = busy();
        completed = grind.completed();
        if (wasBusy) buildPlan();
        else buildChoices();
    }

    // -------------------------------------------------------------------------------- choosing

    private static List<Choice> campaigns() {
        return List.of(new Choice("iron", "Iron campaign", "tools, armour, shield and a house", SurvivalProgression.Tier.IRON),
                new Choice("diamond", "Diamond campaign", "all of that, in diamond, and a store room", SurvivalProgression.Tier.DIAMOND),
                new Choice("max", "Netherite campaign", "the Nether, netherite and enchanting", SurvivalProgression.Tier.MAX));
    }

    private void buildChoices() {
        int right = inside.right(), top = inside.y();
        UiField amount = new UiField(font, right - 46, top, 46, UiButton.HEIGHT, "How many");
        amount.setMaxLength(3);
        amount.explain("How many of an item to get. A campaign takes no number");
        amount.setValue(Integer.toString(count));
        amount.setResponder(text -> { count = whole(text); });
        amount.onCommit(text -> refresh());
        UiField search = new UiField(font, inside.x(), top, right - 51 - inside.x(), UiButton.HEIGHT, "Search");
        search.hint("What should it get you?");
        search.setMaxLength(48);
        search.setValue(typed);
        search.setResponder(text -> {
            if (text.equals(typed)) return;
            typed = text;
            rows.toTop();
            refresh();
        });
        fixed(search);
        fixed(amount);
        typing = search;

        String wanted = typed.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (wanted.isEmpty()) for (Choice campaign : campaigns()) choice(campaign);
        Map<String, Integer> have = minecraft.player == null ? Map.of() : grind.carriedNow();
        for (String item : grind.known()) {
            if (!item.contains(wanted) || wanted.isEmpty() && (item.endsWith("_door") || item.endsWith("_planks"))) continue;
            choice(new Choice(item, GrindBook.title(item), takes(item, have), null));
        }
        action(UiButton.plain("What it may do", () -> minecraft.gui.setScreen(new ClickGuiScreen(AgalarHackClient.moduleManager.getModule("Pathfinder"))))
                .tooltip("Pathfinder's settings: digging, bridging, flying and what else it may do on its way"));
        action(UiButton.primary(chosen.tier() == null && count > 1 ? "Get " + count + " " + chosen.title().toLowerCase(Locale.ROOT) : "Start " + chosen.title().toLowerCase(Locale.ROOT), this::start));
    }

    private void choice(Choice choice) {
        rows.fullRow(box -> List.of(new GoalRow(box.x(), 0, box.width(), box.height(), choice.title(), choice.note(),
                () -> chosen.id().equals(choice.id()), () -> { chosen = choice; refresh(); }, () -> { chosen = choice; start(); })));
    }

    /** The raw materials still missing for an item, or that there are none. */
    private String takes(String item, Map<String, Integer> have) {
        try {
            List<CraftingPlan.Step> plan = CraftingPlan.plan(item, Math.max(1, count), have, GrindBook.recipes());
            if (plan.isEmpty()) return "you have that";
            return plan.stream().filter(step -> step.kind() == CraftingPlan.Kind.GATHER)
                    .map(step -> step.count() + " " + step.item().replace('_', ' ')).collect(Collectors.joining(", "));
        } catch (IllegalArgumentException tooMuch) {
            return "";
        }
    }

    private static int whole(String text) {
        try { return Math.clamp(Integer.parseInt(text.trim()), 1, MOST); } catch (NumberFormatException none) { return 1; }
    }

    private void start() {
        GrindExecutor.StartResult result = chosen.tier() != null ? grind.startSurvival(chosen.tier()) : grind.start(chosen.id(), count);
        switch (result) {
            case STARTED -> say("It is on its way", true);
            case ALREADY_SATISFIED -> say("You have that already", true);
            case BUSY -> say("It is still busy with something else", false);
            case NO_WORLD -> say("Join a world first", false);
            case ELSEWHERE -> say(grind.problem(), false);
            case INVALID -> say(chosen.tier() != null ? "A campaign starts in the Overworld" : "It does not know how to get that", false);
        }
        refresh();
    }

    // -------------------------------------------------------------------------------- watching

    private void buildPlan() {
        List<GrindExecutor.PlanLine> plan = grind.planLines();
        for (int i = 0; i < plan.size(); i++) {
            GrindExecutor.PlanLine line = plan.get(i);
            // What is done scrolls out of the way: the one being worked on is at most two lines down.
            if (line.done() && i + 2 < firstOpen(plan)) continue;
            // One item's plan is full of small steps nobody needs to read about before they happen.
            if (!grind.campaign() && !line.current() && (line.title().startsWith("prepare ") || line.title().startsWith("open "))) continue;
            // Its counters change as it goes, so they are read live and not written into the title.
            int bracket = grind.campaign() ? -1 : line.title().indexOf(" (");
            String title = bracket < 0 ? line.title() : line.title().substring(0, bracket);
            rows.fullRow(box -> List.of(new GoalRow(box.x(), 0, box.width(), box.height(), GrindBook.title(title),
                    () -> line.current() ? grind.campaign() ? now() : counter(now()) : line.done() ? "done" : "",
                    () -> line.done() ? GoalRow.Lamp.DONE : line.current() ? GoalRow.Lamp.NOW : GoalRow.Lamp.OFF, null, null)));
        }
        action(UiButton.danger("Stop", () -> { grind.stop(); say("Stopped", true); refresh(); }));
        if (grind.running()) action(UiButton.plain("Pause", () -> { grind.hold(); refresh(); }));
        else action(UiButton.primary("Go on", () -> { grind.resume(); refresh(); }));
    }

    /** "3/8" out of "gather log (3/8)". */
    private static String counter(String task) {
        int from = task.indexOf(" (");
        return from < 0 ? "" : task.substring(from + 2).replace(")", "");
    }

    private static int firstOpen(List<GrindExecutor.PlanLine> plan) {
        for (int i = 0; i < plan.size(); i++) if (!plan.get(i).done()) return i;
        return plan.size();
    }

    private String now() {
        String task = grind.running() ? grind.currentTask() : "paused";
        return task == null ? "" : task;
    }

    @Override
    protected void drawBanner(GuiGraphicsExtractor g, Box banner) {
        if (!busy()) return;
        List<GrindExecutor.PlanLine> plan = grind.planLines();
        int done = (int) plan.stream().filter(GrindExecutor.PlanLine::done).count(), of = Math.max(1, plan.size());
        boolean paused = !grind.running();
        String text = paused ? String.valueOf(grind.blockedReason()) : grind.currentTask();
        String share = done + " of " + of;
        g.text(font, ClientUiTheme.truncate(font, text == null ? "" : text, banner.width() - font.width(share) - 8), banner.x(), banner.y() + 2,
                paused ? ClientUiTheme.onGround(ClientUiTheme.WARNING) : ClientUiTheme.HEADING, false);
        g.text(font, share, banner.right() - font.width(share), banner.y() + 2, ClientUiTheme.ASIDE, false);
        int y = banner.y() + 16;
        g.fill(banner.x(), y, banner.right(), y + 5, ClientUiTheme.FIELD);
        g.fill(banner.x(), y, banner.x() + banner.width() * done / of, y + 5, paused ? ClientUiTheme.WARNING : ClientUiTheme.ACCENT);
    }

    /** The plan moves on by itself, so the screen has to look now and then. */
    @Override
    public void tick() {
        super.tick();
        if (busy() != wasBusy || wasBusy && grind.completed() != completed) refresh();
    }

    private UiField typing;

    /** Typing goes to the search right away, and goes on doing so while the list changes under it. */
    @Override
    protected void laidOut() {
        if (wasBusy || typing == null) return;
        setInitialFocus(typing);
        typing.moveCursorToEnd(false);
    }
}
