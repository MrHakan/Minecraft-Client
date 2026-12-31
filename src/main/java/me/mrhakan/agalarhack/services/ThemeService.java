package me.mrhakan.agalarhack.services;

import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.ui.ClientUiTheme;
import net.fabricmc.loader.api.FabricLoader;

/** Visual preferences are stored separately from gameplay profiles. */
public final class ThemeService {
    /**
     * Named after the tiles of Iznik, whose glazes it is mixed from: a cobalt ground, tin-white text,
     * turquoise for what is live and bole red for what is dangerous.
     */
    public static final String DEFAULT = "Iznik";
    /** After the game of that name: black tape and torn paper on grey, and as much ink on it as it takes. */
    public static final String REDACTED = "REDACTED";
    /** After that game: dark glass and olive mist, thin lines of old gold, and letters with serifs. */
    public static final String ELDEN_RING = "ELDEN RING";
    /** In the mood of that game: one colour of phosphor on the dark glass of a terminal, with everything drawn in lines. */
    public static final String FALLOUT = "FALLOUT";
    /** After that game: red lines on navy and maroon, cut corners, and cyan for whatever is chosen. */
    public static final String CYBERPUNK = "CYBERPUNK 2077";
    public static final List<String> PRESETS = List.of(DEFAULT, REDACTED, ELDEN_RING, FALLOUT, CYBERPUNK, "Default Dark", "AMOLED", "Light", "Ocean", "Crimson",
            "Purple", "Colorblind Warm", "Colorblind Cool");

    /** What the shapes are made of, whatever their colours. */
    public enum Style {
        TILE("Tile"), REDACTED("REDACTED"), ELDEN_RING("ELDEN RING"), FALLOUT("FALLOUT"), CYBERPUNK("CYBERPUNK 2077");

        /** What it is called in the menu, which is also the name of the preset it comes with. */
        public final String title;
        Style(String title) { this.title = title; }
    }

    public static final class Theme {
        public int schemaVersion=1;
        public String name = DEFAULT;
        public Style style = Style.TILE;
        /** Whether a style that has a skin for Minecraft's own interface puts it on. */
        public boolean dressGame = true;
        /** And how much of the world goes with it: its pictures, its light, its sounds. */
        public boolean dressWorld = true, dressLight = true, dressSounds = true;
        public int background = 0xff0e1433, panel = 0xff182150, accent = 0xff3fd0c0, text = 0xfff6f0e2,
                muted = 0xffa3aed2, on = 0xff55d6b0, off = 0xff5a659a;
        public double panelOpacity=0.92,animationSpeed=1;
        /**
         * How large the mod's own HUD overlay draws, independent of Minecraft's GUI scale.
         *
         * <p>Only the HUD. The screens are left to the vanilla GUI scale, which already scales them
         * and which a second control here would merely duplicate.
         */
        public double hudScale=HudScale.DEFAULT;
        /** In pixels, cut rather than curved: 2 takes one pixel off each corner. */
        public int cornerRadius = 2;
        public boolean shadows=true,uiAnimations=true;
        public boolean reducedMotion=false,highContrast=false;
        /**
         * Raise text colours that do not meet WCAG AA against the surface behind them.
         *
         * <p>Defaults on, and absent from an older theme file means on, which is deliberate: the
         * only themes it changes are ones whose text was already too faint to read.
         */
        public boolean enforceContrast=true;
        public boolean motionEnabled() { return uiAnimations && !reducedMotion; }
    }
    private final me.mrhakan.agalarhack.config.BoundedJsonFile<Theme> file =
            new me.mrhakan.agalarhack.config.BoundedJsonFile<>(
                    FabricLoader.getInstance().getConfigDir().resolve("agalarhack-theme.json"),
                    me.mrhakan.agalarhack.config.ThemeCodec.MAX_BYTES,
                    me.mrhakan.agalarhack.config.ThemeCodec::decode,
                    me.mrhakan.agalarhack.config.ThemeCodec::encode);
    private Theme current = new Theme();
    public Theme current() { return current; }
    public Theme copy() { return me.mrhakan.agalarhack.config.ThemeCodec.copy(current); }
    public Theme parse(String json) { return me.mrhakan.agalarhack.config.ThemeCodec.decode(json); }
    public String export(Theme value) { return me.mrhakan.agalarhack.config.ThemeCodec.encode(value); }
    /** Shows a theme. Minecraft's own interface waits until it is kept, because changing that takes a moment. */
    public void preview(Theme value) { current = value; ClientUiTheme.apply(value); }
    public void load() {
        try { file.load().ifPresent(value -> current = value); }
        catch (java.io.IOException failure) {
            AgalarHackClient.LOGGER.warn("Theme preserved; saving disabled until successful reload", failure);
            FileNotices.tell("Your theme could not be read. The file is left as it is, and no change to it is saved.");
        }
        preview(current);
        me.mrhakan.agalarhack.skin.GameSkin.follow(current);
    }
    public boolean save() {
        try {
            file.save(current);
            me.mrhakan.agalarhack.skin.GameSkin.follow(current);
            return true;
        }
        catch (java.io.IOException | IllegalArgumentException failure) {
            AgalarHackClient.LOGGER.error("Could not save theme", failure);
            ClientServices.registry().find(NotificationService.class).ifPresent(notifications ->
                    notifications.publish(NotificationService.Type.WARNING, "Theme could not be saved; export it to keep your changes"));
            return false;
        }
    }
    public Theme preset(String name) { return named(name); }

    /**
     * A preset taken in place of another theme. It is a palette and a style: what somebody needs in order to read or bear the
     * screen stays as it was, and so does which parts of the game are dressed. Whoever has switched the light off for the
     * sake of their graphics card has done so for all of them.
     */
    public static Theme chosen(String name, Theme before) {
        Theme next = named(name);
        next.reducedMotion = before.reducedMotion;
        next.highContrast = before.highContrast;
        next.enforceContrast = before.enforceContrast;
        next.uiAnimations = before.uiAnimations;
        next.animationSpeed = before.animationSpeed;
        next.hudScale = before.hudScale;
        next.dressGame = before.dressGame;
        next.dressWorld = before.dressWorld;
        next.dressLight = before.dressLight;
        next.dressSounds = before.dressSounds;
        return next;
    }

    /** The theme of a name from {@link #PRESETS}. */
    public static Theme named(String name){
        Theme theme=new Theme();theme.name=name;
        switch(name){
            case REDACTED -> {
                palette(theme, 0xffb8baab, 0xff0f0f10, 0xffe0424a, 0xfff4f3ec, 0xffaaaaa3, 0xff5cd63e, 0xff5e5e60);
                theme.style = Style.REDACTED;
                theme.panelOpacity = 1;
            }
            case ELDEN_RING -> {
                palette(theme, 0xff14130f, 0xff211f18, 0xffc9a85c, 0xffe9e2cc, 0xffa59c84, 0xffd9b861, 0xff676150);
                theme.style = Style.ELDEN_RING;
                theme.panelOpacity = 0.86;
            }
            case FALLOUT -> {
                palette(theme, 0xff07130a, 0xff0f2314, 0xff7ef074, 0xffd2fcc4, 0xff83c47c, 0xff7ef074, 0xff47744a);
                theme.style = Style.FALLOUT;
                theme.panelOpacity = 0.9;
            }
            case CYBERPUNK -> {
                palette(theme, 0xff120c17, 0xff1b1019, 0xff5ef6ff, 0xff8ceff5, 0xfff26e66, 0xff5ef6ff, 0xff8a3438);
                theme.style = Style.CYBERPUNK;
                theme.panelOpacity = 0.9;
            }
            // What the client looked like before 2.1, for whoever wants it back.
            case "Default Dark"->palette(theme,0xff0b1017,0xff16202d,0xff58a6ff,0xfff0f5fa,0xff8fa3b8,0xff62d68b,0xff526379);
            case "AMOLED"->palette(theme,0xff000000,0xff0a0a0a,0xffeeeeee,0xfff2f2f2,0xff9a9a9a,0xff62d68b,0xff4c4c4c);
            // The same tile in daylight: unglazed white, cobalt lettering, a deeper turquoise.
            case "Light"->palette(theme,0xffece6d6,0xfffbf8ef,0xff0f7f78,0xff18214f,0xff535c85,0xff17734a,0xff8f93a8);
            case "Ocean"->palette(theme,0xff061a24,0xff102d3b,0xff38d3d9,0xffecf6f7,0xff8fb1bd,0xff62d6a4,0xff4a6b78);
            case "Crimson"->palette(theme,0xff1b0c13,0xff301620,0xffff5277,0xfffaeef1,0xffc299a5,0xff7fd19a,0xff7a4f5c);
            case "Purple"->palette(theme,0xff140e24,0xff24183d,0xffb391ff,0xfff4effc,0xffab9dc7,0xff7dd6a5,0xff64568a);
            // Red and green are the pair most often confused, so the on/off and accent colours are
            // separated by lightness and by blue/orange rather than by hue alone.
            case "Colorblind Warm"->{
                theme.background=0xff12100d;theme.panel=0xff1f1c17;theme.accent=0xffe69f00;
                theme.on=0xff56b4e9;theme.off=0xff8c8579;theme.text=0xfff5f1ea;theme.muted=0xffb9b0a1;
            }
            case "Colorblind Cool"->{
                theme.background=0xff0b1014;theme.panel=0xff16202a;theme.accent=0xff56b4e9;
                theme.on=0xfff0e442;theme.off=0xff7a8894;theme.text=0xffeef4f8;theme.muted=0xffa8b6c2;
            }
        }
        return theme;
    }

    private static void palette(Theme theme, int background, int panel, int accent, int text, int muted, int on, int off) {
        theme.background = background;
        theme.panel = panel;
        theme.accent = accent;
        theme.text = text;
        theme.muted = muted;
        theme.on = on;
        theme.off = off;
    }
}
