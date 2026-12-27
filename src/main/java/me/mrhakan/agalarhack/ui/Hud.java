package me.mrhakan.agalarhack.ui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.ui.hud.HudInfoProvider;
import me.mrhakan.agalarhack.ui.hud.HudLine;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class Hud implements HudElement {

    private static final EquipmentSlot[] TARGET_EQUIPMENT = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private final List<String> targetLines = new ArrayList<>(5);
    private final List<ItemStack> targetEquipment = new ArrayList<>(TARGET_EQUIPMENT.length);
    private final List<MobEffectInstance> targetEffects = new ArrayList<>(12);
    private final me.mrhakan.agalarhack.ui.hud.HudRegistry registry = me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.ui.hud.HudRegistry.class);
    public Hud() {
        new me.mrhakan.agalarhack.ui.hud.ScannerDebugHud(
                me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.ScannerService.class),
                AgalarHackClient.HUD_LAYOUT, AgalarHackClient.moduleManager).register(registry);
        new me.mrhakan.agalarhack.ui.hud.ModuleTimingsHud(
                me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.ModuleTimings.class),
                me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.OverlayTimings.class),
                AgalarHackClient.HUD_LAYOUT).register(registry);
        register("branding","Branding",Hud::brandingWidth,()->BRANDING_HEIGHT,this::renderBranding);
        var moduleList = new me.mrhakan.agalarhack.ui.hud.ModuleListHud();
        register("modules", "Module List", moduleList::width, moduleList::height, moduleList::render);
        register("info","Info",()->infoWidth,()->infoHeight,this::renderInfo);
        register("target","Target HUD",()->targetWidth,()->targetHeight,this::renderTarget);
        textComponent("fps","FPS","FPS",()->"FPS "+Minecraft.getInstance().getFps());
        textComponent("memory","Memory","Memory",()->"Memory "+(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/(1024*1024)+" MiB");
        textComponent("server","Server","",()->me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.ServerContextService.class).address(Minecraft.getInstance()));
        textComponent("speed","Speed","Speed",Hud::speedLine);
        // Registered with its own hidden default rather than relying on one existing: this is the
        // widget whose missing default crashed startup before get() was made total.
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component("movement","Movement Stats",
                        ()->movementWidth,()->movementHeight,event->renderMovementStats(event.graphics(),Minecraft.getInstance())),
                new me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState(
                        me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.TOP_LEFT,8,190,false));
        textComponent("waypoint","Waypoint","Waypoint",()->nearestWaypointLine());
        textComponent("tps","TPS (estimate)","TPS",()->serverInfoLine());
        textComponent("crit","Attack Charge","Crit",Hud::critLine);
        textComponent("packets","Packet Rate","Packets",Hud::packetLine);
        textComponent("time","Time (overworld)","Time",Hud::timeLine);
        textComponent("biome","Biome","Biome",Hud::biomeLine);
        textComponent("light","Light Level","Light",Hud::lightLine);
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component("ping_graph","Ping Graph",()->104,()->34,event->renderPingGraph(event.graphics())),
                new me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState(me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.TOP_LEFT,8,150,false));
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component("radar","Radar",()->RADAR,()->RADAR,event->renderRadar(event.graphics())),
                new me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState(me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.TOP_RIGHT,8,120,true));
        // The list of modules hangs down in the same corner, and is as long as what is on.
        AgalarHackClient.HUD_LAYOUT.giveWay("radar", usual -> {
            var place = AgalarHackClient.HUD_LAYOUT.get("modules");
            var list = AgalarHackClient.moduleManager.getModule("ModuleList");
            boolean above = place.visible && place.anchor == me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.TOP_RIGHT && list != null && list.isToggled();
            return above ? Math.max(usual, place.offsetY + moduleList.height() + 6) : usual;
        });
        // And the lines under the keys are as many as there is to say.
        AgalarHackClient.HUD_LAYOUT.giveWay("keystrokes", usual -> {
            var place = AgalarHackClient.HUD_LAYOUT.get("info");
            boolean below = !infoLines.isEmpty() && place.visible && place.anchor == me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.BOTTOM_LEFT;
            return below ? Math.max(usual, AgalarHackClient.HUD_LAYOUT.offsetY("info") + infoHeight + 6) : usual;
        });
        AgalarHackClient.HUD_LAYOUT.giveWay("info", usual -> Math.max(usual,
                Math.max(me.mrhakan.agalarhack.skin.GameHud.lowerLeft(), besideHotbar() < NARROW ? OVER_HEARTS : 0)));
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component("keystrokes","Keystrokes",()->KEYS_WIDTH,()->KEYS_HEIGHT,event->renderKeystrokes(event.graphics())),
                new me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState(me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.BOTTOM_LEFT,8,60,true));
        textComponent("direction","Direction","Facing",()->Minecraft.getInstance().player==null?"Facing --":"Facing "+Minecraft.getInstance().player.getDirection());
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component(
                        "inventory", "Inventory", () -> INVENTORY_WIDTH, () -> INVENTORY_HEIGHT,
                        event -> renderInventory(event.graphics(), Minecraft.getInstance())),
                new me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState(
                        me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.BOTTOM_RIGHT, 8, 110, false));
    }
    /*
     * Last drawn size of the widgets whose size depends on their content. The HUD editor draws the
     * outline, snaps to sibling edges and reports overlaps from these, so a fixed guess put all three
     * somewhere the widget was not: a two-line Info block was outlined as 48 px tall. Each falls back
     * to its placeholder size while it has nothing to draw, so the editor still has something to grab.
     */
    private static final int INFO_WIDTH = 150, INFO_HEIGHT = 48, TARGET_WIDTH = 155, TARGET_HEIGHT = 120,
            MOVEMENT_WIDTH = 132, MOVEMENT_HEIGHT = 48;
    /** Half the hotbar and a little air. */
    private static final int HOTBAR = 97;
    /** With less than this beside the hotbar the lines go over it, clear of hearts and armour. */
    private static final int NARROW = 110, OVER_HEARTS = 62, OVER_HOTBAR = 50;

    private static int besideHotbar() { return AgalarHackClient.HUD_LAYOUT.logicalWidth(Minecraft.getInstance().getWindow().getGuiScaledWidth()) / 2 - HOTBAR; }
    private int infoWidth = INFO_WIDTH, infoHeight = INFO_HEIGHT;
    private int targetWidth = TARGET_WIDTH, targetHeight = TARGET_HEIGHT;
    private int movementWidth = MOVEMENT_WIDTH, movementHeight = MOVEMENT_HEIGHT;

    private static final int SLOT = 18;
    private static final int INVENTORY_WIDTH = 9 * SLOT + 8;
    /** Equipment row, a separator, then the three storage rows. */
    private static final int INVENTORY_HEIGHT = 4 * SLOT + 14;
    /** Armour top to bottom, then the offhand, which is how the inventory screen reads. */
    private static final EquipmentSlot[] WORN = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND
    };

    /**
     * The 27 storage slots, with worn equipment above them.
     *
     * <p>The hotbar is deliberately absent: vanilla already draws it, and repeating it would waste a
     * row of a widget whose whole point is showing what vanilla does not.
     *
     * <p>Decorations come from vanilla's own {@code itemDecorations}, so stack counts, durability
     * bars and cooldown sweeps all match the real inventory screen instead of being approximated.
     */
    private void renderInventory(GuiGraphicsExtractor g, Minecraft client) {
        // The HUD can be asked to measure or draw before a world exists.
        if (client.player == null) return;
        int x = AgalarHackClient.HUD_LAYOUT.resolveX("inventory", g.guiWidth(), INVENTORY_WIDTH);
        int y = AgalarHackClient.HUD_LAYOUT.resolveY("inventory", g.guiHeight(), INVENTORY_HEIGHT);
        ClientUiTheme.surface(g, x, y, INVENTORY_WIDTH, INVENTORY_HEIGHT, ClientUiTheme.PANEL, ClientUiTheme.BORDER);

        int wornY = y + 4;
        for (int index = 0; index < WORN.length; index++) {
            slot(g, client, client.player.getItemBySlot(WORN[index]), x + 4 + index * SLOT, wornY);
        }
        // Separator rather than a gap: without it the equipment row reads as part of the storage grid.
        int ruleY = wornY + SLOT + 2;
        g.fill(x + 4, ruleY, x + INVENTORY_WIDTH - 4, ruleY + 1, ClientUiTheme.BORDER);

        int storageY = ruleY + 4;
        for (int index = 9; index < 36; index++) {
            slot(g, client, client.player.getInventory().getItem(index),
                    x + 4 + (index - 9) % 9 * SLOT, storageY + (index - 9) / 9 * SLOT);
        }
    }

    /** An empty slot still gets its outline, so the grid stays readable when the pack is half full. */
    private void slot(GuiGraphicsExtractor g, Minecraft client, ItemStack item, int x, int y) {
        g.fill(x, y, x + SLOT - 2, y + SLOT - 2, ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x1C));
        if (item.isEmpty()) return;
        g.item(item, x, y);
        g.itemDecorations(client.font, item, x, y);
    }

    /**
     * The overworld clock, even in another dimension.
     *
     * <p>26.4 has no {@code getDayTime()}: it is {@code getOverworldClockTime()} and
     * {@code getDefaultClockTime()}. The overworld one is what a player actually wants - the local
     * sky in the nether says nothing, while "is it night back home" decides when to go through.
     */
    private static String timeLine() {
        var level=Minecraft.getInstance().level;
        if(level==null) return "Time --";
        long time=level.getOverworldClockTime();
        return me.mrhakan.agalarhack.services.WorldClock.formatted(time)
                + (me.mrhakan.agalarhack.services.WorldClock.isNight(time)?"  night":"");
    }

    /** The biome id the client already has for the block it is standing in. */
    private static String biomeLine() {
        var client=Minecraft.getInstance();
        if(client.level==null||client.player==null) return "Biome --";
        var biome=client.level.getBiome(client.player.blockPosition());
        return "Biome "+biome.unwrapKey()
                .map(key->key.identifier().getPath().replace('_',' '))
                .orElse("unknown");
    }

    /**
     * Block and sky light where the player is standing.
     *
     * <p>Block light is the half that matters for spawn-proofing, because it is the half a torch
     * changes; sky light is shown beside it so an open-air reading is not mistaken for a lit room.
     */
    private static String lightLine() {
        var client=Minecraft.getInstance();
        if(client.level==null||client.player==null) return "Light --";
        var pos=client.player.blockPosition();
        var engine=client.level.getLightEngine();
        int block=engine.getLayerListener(net.minecraft.world.level.LightLayer.BLOCK).getLightValue(pos);
        int sky=engine.getLayerListener(net.minecraft.world.level.LightLayer.SKY).getLightValue(pos);
        return "Light "+block+" block / "+sky+" sky";
    }

    /** Counted, not estimated: the client either received a packet or it did not. */
    private static String packetLine() {
        var info=serverInfo();
        if(info==null) return "Packets --";
        String line=info.packetRateLine();
        return line==null?"Packets off":line;
    }

    /** Reads only the client's own player state; it changes nothing and sends nothing. */
    private static String critLine() {
        var module=AgalarHackClient.moduleManager.getModule("CritInfo");
        return module instanceof me.mrhakan.agalarhack.module.combat.CritInfo info && info.isToggled()
                ? info.line() : "Crit --";
    }

    private static me.mrhakan.agalarhack.services.MovementStats movementStats() {
        return me.mrhakan.agalarhack.services.ClientServices.require(me.mrhakan.agalarhack.services.MovementStats.class);
    }

    /**
     * Measured from where the player ended up, not from the motion vector, which a collision zeroes
     * the moment you scrape a wall - exactly when the reading is being watched.
     */
    private static String speedLine() {
        var stats=movementStats();
        return stats.hasSamples()?String.format(Locale.ROOT,"Speed %.2f b/s",stats.horizontalSpeed()):"Speed --";
    }

    /** Horizontal and vertical speed, recent average and peak, plus acceleration while it is changing. */
    private void renderMovementStats(GuiGraphicsExtractor g, Minecraft client) {
        var stats=movementStats();
        var font=client.font;
        List<String> lines=new ArrayList<>(4);
        if(!stats.hasSamples()) lines.add("Movement --");
        else{
            lines.add(String.format(Locale.ROOT,"H %.2f b/s  V %+.2f",stats.horizontalSpeed(),stats.verticalSpeed()));
            lines.add(String.format(Locale.ROOT,"avg %.2f  peak %.2f",stats.averageHorizontalSpeed(),stats.peakHorizontalSpeed()));
            lines.add(String.format(Locale.ROOT,"accel %+.1f b/s2",stats.horizontalAcceleration()));
            double fall=stats.peakFallSpeed();
            lines.add(fall>0?String.format(Locale.ROOT,"peak fall %.2f b/s",fall):"peak fall --");
        }
        int width=MOVEMENT_WIDTH;
        for(String line:lines) width=Math.max(width,font.width(line)+10);
        int height=lines.size()*(font.lineHeight+2)+6;
        movementWidth=width; movementHeight=height;
        int x=AgalarHackClient.HUD_LAYOUT.resolveX("movement",g.guiWidth(),width);
        int y=AgalarHackClient.HUD_LAYOUT.resolveY("movement",g.guiHeight(),height);
        ClientUiTheme.surface(g,x,y,width,height,ClientUiTheme.PANEL,ClientUiTheme.BORDER);
        for(int index=0;index<lines.size();index++){
            g.text(font,lines.get(index),x+5,y+3+index*(font.lineHeight+2),ClientUiTheme.TEXT,true);
        }
    }

    private static final int RADAR = 80, KEY = 18, KEYS_WIDTH = KEY * 3 + 4, KEYS_HEIGHT = KEY * 3 + 16;

    /** North turns around the player, who always looks up. */
    private static void renderRadar(GuiGraphicsExtractor g) {
        var mc = Minecraft.getInstance();
        if (!(AgalarHackClient.moduleManager.getModule("Radar") instanceof me.mrhakan.agalarhack.module.render.Radar radar)
                || !radar.isToggled() || mc.player == null) return;
        int x = AgalarHackClient.HUD_LAYOUT.resolveX("radar", g.guiWidth(), RADAR), y = AgalarHackClient.HUD_LAYOUT.resolveY("radar", g.guiHeight(), RADAR);
        int cx = x + RADAR / 2, cy = y + RADAR / 2, reach = RADAR / 2 - 4;
        ClientUiTheme.surface(g, x, y, RADAR, RADAR, ClientUiTheme.PANEL, ClientUiTheme.BORDER);
        g.fill(cx, y + 4, cx + 1, y + RADAR - 4, ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x20));
        g.fill(x + 4, cy, x + RADAR - 4, cy + 1, ClientUiTheme.withAlpha(ClientUiTheme.TEXT, 0x20));
        double[] north = me.mrhakan.agalarhack.module.render.Radar.rotate(0, -1, mc.player.getYRot());
        g.text(mc.font, "N", cx - 2 + (int) Math.round(north[0] * (reach - 3)), cy - 3 + (int) Math.round(north[1] * (reach - 3)), ClientUiTheme.MUTED, false);
        for (var dot : radar.dots()) {
            int dx = cx + (int) Math.round(dot.x() * reach), dy = cy + (int) Math.round(dot.y() * reach);
            g.fill(dx - 1, dy - 1, dx + 1, dy + 1, dot.color());
        }
        ClientUiTheme.star(g, cx, cy, 2, ClientUiTheme.ACCENT);
    }

    private static void renderKeystrokes(GuiGraphicsExtractor g) {
        var mc = Minecraft.getInstance();
        if (!(AgalarHackClient.moduleManager.getModule("Keystrokes") instanceof me.mrhakan.agalarhack.module.render.Keystrokes keys)
                || !keys.isToggled() || mc.player == null) return;
        int x = AgalarHackClient.HUD_LAYOUT.resolveX("keystrokes", g.guiWidth(), KEYS_WIDTH);
        int y = AgalarHackClient.HUD_LAYOUT.resolveY("keystrokes", g.guiHeight(), KEYS_HEIGHT);
        key(g, x + KEY + 2, y, KEY, KEY, mc.options.keyUp, null);
        key(g, x, y + KEY + 2, KEY, KEY, mc.options.keyLeft, null);
        key(g, x + KEY + 2, y + KEY + 2, KEY, KEY, mc.options.keyDown, null);
        key(g, x + (KEY + 2) * 2, y + KEY + 2, KEY, KEY, mc.options.keyRight, null);
        int half = (KEYS_WIDTH - 2) / 2, row = y + (KEY + 2) * 2;
        if (keys.getBooleanSetting("mouse", true)) {
            key(g, x, row, half, KEY - 2, mc.options.keyAttack, "L " + keys.clicksPerSecond(true));
            key(g, x + half + 2, row, half, KEY - 2, mc.options.keyUse, "R " + keys.clicksPerSecond(false));
            row += KEY;
        }
        if (keys.getBooleanSetting("space", true)) key(g, x, row, KEYS_WIDTH, KEY - 6, mc.options.keyJump, "");
    }

    private static void key(GuiGraphicsExtractor g, int x, int y, int width, int height, net.minecraft.client.KeyMapping mapping, String label) {
        var font = Minecraft.getInstance().font;
        boolean down = mapping.isDown();
        ClientUiTheme.surface(g, x, y, width, height, down ? ClientUiTheme.ACCENT : ClientUiTheme.PANEL, down ? ClientUiTheme.ACCENT : ClientUiTheme.BORDER);
        String text = label != null ? label : ClientUiTheme.truncate(font, mapping.getTranslatedKeyMessage().getString(), width - 2);
        int ink = down ? ClientUiTheme.ON_ACCENT : ClientUiTheme.TEXT;
        if (text.isEmpty()) g.fill(x + width / 2 - 8, y + height / 2, x + width / 2 + 8, y + height / 2 + 1, ink);
        else g.text(font, text, x + (width - font.width(text) + 1) / 2, ClientUiTheme.textY(y, height), ink, false);
    }

    private static me.mrhakan.agalarhack.module.misc.ServerInfo serverInfo() {
        var module=AgalarHackClient.moduleManager.getModule("ServerInfo");
        return module instanceof me.mrhakan.agalarhack.module.misc.ServerInfo info && info.isToggled()?info:null;
    }

    /** Always labelled as an estimate: the client is never told the server's real tick rate. */
    private static String serverInfoLine() {
        var info=serverInfo();
        if(info==null||!info.tickEstimate().hasEstimate()) return "TPS --";
        var ticks=info.tickEstimate();
        return String.format(Locale.ROOT,"~%.1f tps (est, min %.1f)",ticks.average(),ticks.minimum());
    }

    private static void renderPingGraph(GuiGraphicsExtractor g) {
        var info=serverInfo();
        int x=AgalarHackClient.HUD_LAYOUT.resolveX("ping_graph",g.guiWidth(),104);
        int y=AgalarHackClient.HUD_LAYOUT.resolveY("ping_graph",g.guiHeight(),34);
        ClientUiTheme.surface(g,x,y,104,34,ClientUiTheme.PANEL,ClientUiTheme.BORDER);
        var mc=Minecraft.getInstance();
        if(info==null){g.text(mc.font,"Ping --",x+4,y+4,ClientUiTheme.TEXT,true);return;}
        var samples=info.pingSamples().snapshot();
        if(samples.length==0){g.text(mc.font,"Ping --",x+4,y+4,ClientUiTheme.TEXT,true);return;}
        double maximum=Math.max(50,info.pingSamples().maximum());
        int plotTop=y+14,plotBottom=y+32;
        // One column per sample, newest on the right; the bar height is relative to the window maximum.
        int columns=Math.min(100,samples.length);
        for(int i=0;i<columns;i++){
            double value=samples[samples.length-columns+i];
            int height=(int)Math.round((plotBottom-plotTop)*Math.min(1.0,value/maximum));
            int color=value>300?ClientUiTheme.DANGER:value>150?ClientUiTheme.WARNING:ClientUiTheme.SUCCESS;
            g.fill(x+2+i,plotBottom-height,x+3+i,plotBottom,color);
        }
        g.text(mc.font,String.format(Locale.ROOT,"Ping %d ms",Math.round(info.pingSamples().latest())),x+4,y+3,ClientUiTheme.TEXT,true);
    }

    /** Nearest visible waypoint in this dimension, with an arrow relative to where the player looks. */
    private static String nearestWaypointLine() {
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null) return "Waypoint --";
        var module=AgalarHackClient.moduleManager.getModule("Waypoints");
        if(module==null||!module.isToggled()) return "Waypoint --";
        String dimension=me.mrhakan.agalarhack.module.render.Waypoints.currentDimension(mc);
        var service=me.mrhakan.agalarhack.services.ClientServices.registry()==null?null
                :me.mrhakan.agalarhack.services.ClientServices.registry()
                        .find(me.mrhakan.agalarhack.services.WaypointService.class).orElse(null);
        if(service==null||dimension==null) return "Waypoint --";
        me.mrhakan.agalarhack.services.Waypoint nearest=null;
        double best=Double.MAX_VALUE;
        for(var point:service.visibleIn(dimension)){
            double distance=point.horizontalDistanceTo(mc.player.getX(),mc.player.getZ());
            if(distance<best){best=distance;nearest=point;}
        }
        if(nearest==null) return "Waypoint --";
        char arrow=me.mrhakan.agalarhack.services.WaypointCompass.arrow(
                me.mrhakan.agalarhack.services.WaypointCompass.relativeBearing(
                        mc.player.getX(),mc.player.getZ(),nearest.x()+0.5,nearest.z()+0.5,mc.player.getYRot()));
        return arrow+" "+nearest.name()+" "+Math.round(best)+"m";
    }

    private void register(String id,String title,java.util.function.IntSupplier width,java.util.function.IntSupplier height,java.util.function.BiConsumer<GuiGraphicsExtractor,Minecraft> render) {
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component(id,title,width,height,event->render.accept(event.graphics(),Minecraft.getInstance())),AgalarHackClient.HUD_LAYOUT.get(id).copy());
    }
    /** @param label the word the text starts with, which is drawn quieter so the reading stands out */
    private void textComponent(String id,String title,String label,java.util.function.Supplier<String> text) {
        registry.register(new me.mrhakan.agalarhack.ui.hud.HudRegistry.Component(id,title,()->Minecraft.getInstance().font.width(text.get()),()->Minecraft.getInstance().font.lineHeight,event->{
            var g=event.graphics();var font=Minecraft.getInstance().font;String value=text.get();
            int x=AgalarHackClient.HUD_LAYOUT.resolveX(id,g.guiWidth(),font.width(value));
            int y=AgalarHackClient.HUD_LAYOUT.resolveY(id,g.guiHeight(),font.lineHeight);
            ClientUiTheme.hudLine(g,x,y,font.width(value),font.lineHeight);
            if(!label.isEmpty()&&value.startsWith(label+" ")){
                g.text(font,label,x,y,ClientUiTheme.MUTED,true);
                x+=font.width(label+" ");
                value=value.substring(label.length()+1);
            }
            g.text(font,value,x,y,ClientUiTheme.TEXT,true);
        }),new me.mrhakan.agalarhack.managers.HudLayoutManager.WidgetState(me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.TOP_LEFT,8,90+registry.ids().size()*12,false));
    }

    private final List<HudLine> infoLines = new ArrayList<>();

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || AgalarHackClient.moduleManager == null) {
            return;
        }
        registry.render(new me.mrhakan.agalarhack.events.ClientEvents.HudRender(graphics));
    }

    private void renderBranding(GuiGraphicsExtractor graphics, Minecraft mc) {
        if (!AgalarHackClient.HUD_LAYOUT.get("branding").visible) return;
        Font font = mc.font;
        int x = AgalarHackClient.HUD_LAYOUT.resolveX("branding", graphics.guiWidth(), brandingWidth());
        int y = AgalarHackClient.HUD_LAYOUT.resolveY("branding", graphics.guiHeight(), BRANDING_HEIGHT);
        if (ClientUiTheme.look() != null) {
            ClientUiTheme.look().brand(graphics, font, AgalarHackClient.NAME, AgalarHackClient.VERSION, x, y, BRANDING_HEIGHT);
            return;
        }
        // The same star one pixel down and right, which is how the font draws its own shadow.
        ClientUiTheme.star(graphics, x + 6, y + 6, 5, ClientUiTheme.withAlpha(0, 0x80));
        ClientUiTheme.mark(graphics, x + 5, y + 5, 5);
        graphics.text(font, AgalarHackClient.NAME, x + 15, y + 2, ClientUiTheme.TEXT, true);
        graphics.text(font, AgalarHackClient.VERSION, x + 20 + font.width(AgalarHackClient.NAME), y + 2, ClientUiTheme.MUTED, true);
    }

    private static final int BRANDING_HEIGHT = 12;

    private static int brandingWidth() {
        Font font = Minecraft.getInstance().font;
        return 20 + font.width(AgalarHackClient.NAME) + font.width(AgalarHackClient.VERSION);
    }


    private void renderInfo(GuiGraphicsExtractor graphics, Minecraft mc) {
        if (!AgalarHackClient.HUD_LAYOUT.get("info").visible) return;
        Font font = mc.font;
        infoLines.clear();
        for (Module mod : AgalarHackClient.moduleManager.getModuleList()) {
            if (mod.isToggled() && mod instanceof HudInfoProvider provider) infoLines.addAll(provider.getHudLines());
        }
        if (infoLines.isEmpty()) {
            infoWidth = INFO_WIDTH; infoHeight = INFO_HEIGHT;
            return;
        }
        // Beside the hotbar and not over it, for as long as it is down there.
        var place = AgalarHackClient.HUD_LAYOUT.get("info");
        boolean low = place.anchor == me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.BOTTOM_LEFT || place.anchor == me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.BOTTOM_RIGHT;
        boolean over = AgalarHackClient.HUD_LAYOUT.offsetY("info") >= OVER_HOTBAR;
        int limit = !low ? Integer.MAX_VALUE : over ? AgalarHackClient.HUD_LAYOUT.logicalWidth(graphics.guiWidth()) / 2 : besideHotbar() - place.offsetX;
        for (int i = infoLines.size() - 1; i >= 0; i--) {
            HudLine line = infoLines.get(i);
            List<String> parts = me.mrhakan.agalarhack.ui.hud.HudText.parts(line.text(), limit, font::width);
            if (parts.size() == 1) continue;
            infoLines.remove(i);
            for (int part = parts.size() - 1; part >= 0; part--) infoLines.add(i, new HudLine(parts.get(part), line.color()));
        }
        int width = 0;
        for (HudLine line : infoLines) width = Math.max(width, font.width(line.text()));
        int height = infoLines.size() * font.lineHeight;
        infoWidth = Math.max(1, width); infoHeight = height;
        int x = AgalarHackClient.HUD_LAYOUT.resolveX("info", graphics.guiWidth(), width);
        int y = AgalarHackClient.HUD_LAYOUT.resolveY("info", graphics.guiHeight(), height);
        boolean right = place.anchor == me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.BOTTOM_RIGHT || place.anchor == me.mrhakan.agalarhack.managers.HudLayoutManager.Anchor.TOP_RIGHT;
        for (HudLine line : infoLines) {
            int own = font.width(line.text()), at = right ? x + width - own : x;
            ClientUiTheme.hudLine(graphics, at, y, own, font.lineHeight);
            graphics.text(font, line.text(), at, y, line.color(), true);
            y += font.lineHeight;
        }
    }

    /** Eased bar state; reset when the target changes so the bar never slides between players. */
    private double displayedHealth;
    private String barTargetName;

    /**
     * Face plus hat layer, from the skin the client already has for that player.
     *
     * <p>The hat layer is not optional in practice: skipping it leaves a bald head for anyone whose
     * skin puts hair, a hood or glasses on it, which is most of them.
     */
    private void renderFace(GuiGraphicsExtractor graphics, net.minecraft.client.player.AbstractClientPlayer player, int x, int y) {
        var skin = player.getSkin();
        if (skin == null || skin.body() == null) return;
        int[] face = lastFace;
        if (face == null || face[0] != x || face[1] != y) {
            lastFace = new int[] { x, y, me.mrhakan.agalarhack.ui.hud.PlayerFace.DRAWN_SIZE };
        }
        var texture = skin.body().texturePath();
        int size = me.mrhakan.agalarhack.ui.hud.PlayerFace.DRAWN_SIZE;
        int patch = me.mrhakan.agalarhack.ui.hud.PlayerFace.PATCH;
        graphics.blit(GuiPipeline.TEXTURED, texture, x, y,
                me.mrhakan.agalarhack.ui.hud.PlayerFace.FACE_U, me.mrhakan.agalarhack.ui.hud.PlayerFace.FACE_V,
                size, size, patch, patch,
                me.mrhakan.agalarhack.ui.hud.PlayerFace.SKIN_WIDTH, me.mrhakan.agalarhack.ui.hud.PlayerFace.SKIN_HEIGHT,
                ARGB.white(1.0f));
        graphics.blit(GuiPipeline.TEXTURED, texture, x, y,
                me.mrhakan.agalarhack.ui.hud.PlayerFace.HAT_U, me.mrhakan.agalarhack.ui.hud.PlayerFace.HAT_V,
                size, size, patch, patch,
                me.mrhakan.agalarhack.ui.hud.PlayerFace.SKIN_WIDTH, me.mrhakan.agalarhack.ui.hud.PlayerFace.SKIN_HEIGHT,
                ARGB.white(1.0f));
    }

    /** Where the target card last drew a face, in HUD coordinates: x, y and size. Null until it has. */
    private static volatile int[] lastFace;

    /**
     * For the visual acceptance test, which checks that the face patch really holds a skin. HUD
     * coordinates; multiply by the HUD scale and the window's GUI scale for framebuffer pixels.
     */
    public static int[] lastFaceBounds() {
        int[] face = lastFace;
        return face == null ? null : face.clone();
    }

    private void renderTarget(GuiGraphicsExtractor graphics, Minecraft mc) {
        Module targetHud = AgalarHackClient.moduleManager.getModule("TargetHUD");
        if (targetHud == null || !targetHud.isToggled() || !AgalarHackClient.HUD_LAYOUT.get("target").visible) return;
        LivingEntity target = AgalarHackClient.TARGET_TRACKER.get(targetHud.getNumberSetting("timeout", 3.0));
        if (target == null) {
            targetWidth = TARGET_WIDTH; targetHeight = TARGET_HEIGHT;
            return;
        }

        Font font = mc.font;
        var layout = me.mrhakan.agalarhack.ui.hud.TargetHudModel.Layout.parse(targetHud.getStringSetting("layout", "compact"));
        boolean healthBar = targetHud.getBooleanSetting("healthBar", true);
        boolean showEquipment = targetHud.getBooleanSetting("showEquipment", true)
                && me.mrhakan.agalarhack.ui.hud.TargetHudModel.showsIcons(layout);
        boolean showEffects = targetHud.getBooleanSetting("showEffects", true)
                && me.mrhakan.agalarhack.ui.hud.TargetHudModel.showsIcons(layout);

        boolean friend = targetHud.getBooleanSetting("friendMarker", true) && target instanceof Player
                && AgalarHackClient.FRIEND_MANAGER != null
                && AgalarHackClient.FRIEND_MANAGER.isFriend(target.getName().getString());
        int ping = -1;
        if (target instanceof Player && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(target.getUUID());
            if (info != null) ping = info.getLatency();
        }
        var model = new me.mrhakan.agalarhack.ui.hud.TargetHudModel.Target(
                target.getName().getString(), target.getHealth(), target.getMaxHealth(),
                target.getAbsorptionAmount(), mc.player.distanceTo(target), target.getArmorValue(),
                ping, target instanceof Player, friend,
                targetHud.getBooleanSetting("hurtIndicator", true) && target.hurtTime > 0);

        me.mrhakan.agalarhack.ui.hud.TargetHudModel.linesInto(targetLines, layout, model,
                targetHud.getBooleanSetting("showHealth", true),
                targetHud.getBooleanSetting("healthPercent", true),
                targetHud.getBooleanSetting("showDistance", true),
                targetHud.getBooleanSetting("showArmor", true));
        List<String> lines = targetLines;

        targetEquipment.clear();
        List<ItemStack> equipment = targetEquipment;
        if (showEquipment) {
            for (EquipmentSlot slot : TARGET_EQUIPMENT) {
                ItemStack item = target.getItemBySlot(slot);
                if (!item.isEmpty()) equipment.add(item);
            }
        }
        targetEffects.clear();
        List<MobEffectInstance> effects = targetEffects;
        if (showEffects) {
            int limit = (int) Math.round(targetHud.getNumberSetting("maxEffects", 6.0));
            for (MobEffectInstance effect : target.getActiveEffects()) {
                if (effects.size() >= limit) break;
                effects.add(effect);
            }
        }

        // Only players have a skin, so a mob card keeps exactly its previous layout.
        boolean showFace = targetHud.getBooleanSetting("showFace", true)
                && target instanceof net.minecraft.client.player.AbstractClientPlayer;
        int indent = me.mrhakan.agalarhack.ui.hud.PlayerFace.textIndent(showFace);

        int contentWidth = 80;
        for (String line : lines) contentWidth = Math.max(contentWidth, font.width(line));
        contentWidth += indent;
        int iconWidth = Math.max(equipment.size(), effects.size()) * 18;
        int boxWidth = Math.max(132, Math.max(contentWidth + 12, iconWidth + 12));
        int textHeight = Math.max(lines.size() * font.lineHeight,
                me.mrhakan.agalarhack.ui.hud.PlayerFace.minimumContentHeight(showFace));
        int boxHeight = textHeight + 10;
        if (healthBar) {
            boxHeight += 7;
        }
        if (!equipment.isEmpty()) {
            boxHeight += 18;
        }
        if (!effects.isEmpty()) {
            boxHeight += 20;
        }

        targetWidth = boxWidth; targetHeight = boxHeight;
        int x = AgalarHackClient.HUD_LAYOUT.resolveX("target", graphics.guiWidth(), boxWidth);
        int y = AgalarHackClient.HUD_LAYOUT.resolveY("target", graphics.guiHeight(), boxHeight);
        int state = friend ? ClientUiTheme.SUCCESS : ClientUiTheme.category("combat");
        ClientUiTheme.surface(graphics, x, y, boxWidth, boxHeight, ClientUiTheme.PANEL, ClientUiTheme.BORDER);
        graphics.fill(x + 1, y + 4, x + 3, y + boxHeight - 4, state);

        int cursorY = y + 5;
        if (showFace) renderFace(graphics, (net.minecraft.client.player.AbstractClientPlayer) target, x + 7, cursorY);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), x + 7 + indent, cursorY, i == 0 ? ClientUiTheme.TEXT : ClientUiTheme.MUTED, true);
            cursorY += font.lineHeight;
        }
        // The bar and icons below start under whichever is taller, the text or the face.
        cursorY = Math.max(cursorY, y + 5 + me.mrhakan.agalarhack.ui.hud.PlayerFace.minimumContentHeight(showFace));

        if (healthBar) {
            double actual = me.mrhakan.agalarhack.ui.hud.TargetHudModel.healthFraction(model);
            // Reduced motion and the theme's animation switch both override the module's own toggle.
            boolean animate = targetHud.getBooleanSetting("animateHealth", true)
                    && me.mrhakan.agalarhack.services.ClientServices.registry()
                        .find(me.mrhakan.agalarhack.services.ThemeService.class)
                        .map(themes -> themes.current().motionEnabled()).orElse(true);
            if (!target.getName().getString().equals(barTargetName)) {
                // A new target starts from its true value rather than sliding up from the old one.
                barTargetName = target.getName().getString();
                displayedHealth = actual;
            }
            displayedHealth = me.mrhakan.agalarhack.ui.hud.TargetHudModel.easeToward(displayedHealth, actual,
                    targetHud.getNumberSetting("animationSpeed", 0.25), animate);
            int barX = x + 7;
            int barWidth = boxWidth - 14;
            graphics.fill(barX, cursorY + 1, barX + barWidth, cursorY + 5, ClientUiTheme.FIELD);
            int filled = (int) Math.round(barWidth * displayedHealth);
            int barColor = me.mrhakan.agalarhack.ui.hud.TargetHudModel.barColor(actual, model.hurt());
            if (filled > 0) {
                graphics.fill(barX, cursorY + 1, barX + filled, cursorY + 5, barColor);
            }
            cursorY += 7;
        }
        if (!equipment.isEmpty()) {
            int itemX = x + 7;
            for (ItemStack item : equipment) { graphics.item(item, itemX, cursorY); itemX += 18; }
            cursorY += 18;
        }
        if (!effects.isEmpty()) {
            int effectX = x + 7;
            for (MobEffectInstance effect : effects) {
                graphics.blitSprite(GuiPipeline.TEXTURED, net.minecraft.client.gui.Hud.getMobEffectSprite(effect.getEffect()), effectX, cursorY + 1, 18, 18, ARGB.white(1.0f));
                effectX += 18;
            }
        }
    }

    public static int rainbow(int delay) {
        var themes = me.mrhakan.agalarhack.services.ClientServices.registry().find(me.mrhakan.agalarhack.services.ThemeService.class);
        return rainbow(delay, themes.map(me.mrhakan.agalarhack.services.ThemeService::current).orElse(null));
    }

    /**
     * For callers that already hold the theme. The Module List asks once per row per frame, which
     * used to cost a service {@code Optional} and a {@code Color} object every time; this costs neither.
     */
    public static int rainbow(int delay, me.mrhakan.agalarhack.services.ThemeService.Theme theme) {
        if (theme != null && (!theme.motionEnabled() || theme.highContrast)) return ClientUiTheme.ACCENT;
        double rainbowState = Math.ceil((System.currentTimeMillis() + delay) / 25.0) % 360;
        // Glazed rather than neon: full saturation is painful to read against a bright sky.
        return Color.HSBtoRGB((float) (rainbowState / 360.0f), 0.55f, 1f);
    }
}
