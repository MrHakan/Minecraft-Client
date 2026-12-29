package me.mrhakan.agalarhack.services.nav;

import java.util.List;
import java.util.function.Supplier;
import me.mrhakan.agalarhack.services.OpenScreens;
import me.mrhakan.agalarhack.services.InventoryService;
import me.mrhakan.agalarhack.services.InventoryTransfers;
import me.mrhakan.agalarhack.services.PlayerInputOverrides;
import me.mrhakan.agalarhack.services.RotationService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Takes the player somewhere on elytra, and lets the {@link Navigator} walk the last stretch.
 *
 * <p>Puts the elytra on, walks out from under a roof, takes off, flies, swaps a worn elytra for a fresh
 * one on the way, comes down gently and puts the armour back on. Whatever goes wrong on the ground ends
 * in walking there instead.
 */
public final class Flyer {
    public enum State { IDLE, PREPARING, WALKING_OUT, TAKING_OFF, FLYING, LANDING }

    private static final Logger LOGGER = LoggerFactory.getLogger("agalarhack-nav");
    private static final String OWNER = "flyer";
    private static final int PRIORITY = 72;
    private static final int CHEST = InventoryTransfers.ArmorPiece.CHEST.menuSlot();
    /** Uses left at which an elytra is taken off. One use is a second in the air. */
    private static final int WORN = 12;
    /** Height kept above the highest ground on the way. */
    private static final int ABOVE = 25;

    private final Minecraft mc;
    private final Navigator navigator;
    private final InventoryService inventory;
    private final RotationService rotations;

    private State state = State.IDLE;
    private String owner;
    private Goal then;
    private Supplier<SearchPattern.Corner> legs;
    private SearchPattern.Corner upNext;
    /** On the last leg, and allowed to land. */
    private boolean ending;
    private double toX, toZ;
    /** Where it is headed right now: there, or a place to land close to there. */
    private double aimX, aimZ;
    private ClientLevel world;
    private int ticks, attempts, lit, stuck;
    private double nearest;
    private Pilot pilot;
    private LiveTerrain terrain;
    private int terrainAge;
    private BlockPos spot;
    private AirSearch search;
    private List<AirSearch.Point> way;
    private boolean wayDone;
    /** What came off to put the elytra on. */
    private ItemStack armour = ItemStack.EMPTY;

    public Flyer(Minecraft mc, Navigator navigator, InventoryService inventory, RotationService rotations) {
        this.mc = mc; this.navigator = navigator; this.inventory = inventory; this.rotations = rotations;
    }

    // ---------------------------------------------------------------- asking for it

    /** Why it cannot fly right now, or null when it can. */
    public String lacking() {
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) return "you are not in a world";
        if (!wearing() && spareElytra() < 0) return "you have no elytra with any use left in it";
        if (rockets() < 2) return "you have fewer than two rockets";
        return null;
    }

    /**
     * Sets off.
     *
     * @param then where to walk to after landing, or null to stay there
     */
    public boolean go(String owner, double x, double z, Goal then) { return go(owner, x, z, then, () -> null); }

    /**
     * Sets off on a trip with several legs.
     *
     * @param legs asked for the next point shortly before each is reached. Null ends the trip there
     */
    public boolean go(String owner, double x, double z, Goal then, Supplier<SearchPattern.Corner> legs) {
        if (lacking() != null) return false;
        stop();
        navigator.stop();
        this.owner = owner; this.then = then;
        toX = aimX = inside(x, true); toZ = aimZ = inside(z, false);
        this.legs = legs;
        upNext = null;
        ending = turnedBack = false;
        haven = null;
        world = mc.level;
        attempts = 0;
        givenUp = false;
        nearest = Double.MAX_VALUE;
        change(State.PREPARING);
        return true;
    }

    /** As near to where it is meant to go as the world goes. Its border stops a glider like a wall. */
    private double inside(double at, boolean eastwards) {
        var border = mc.level.getWorldBorder();
        double from = (eastwards ? border.getMinX() : border.getMinZ()) + FROM_THE_BORDER, to = (eastwards ? border.getMaxX() : border.getMaxZ()) - FROM_THE_BORDER;
        return from < to ? Math.clamp(at, from, to) : (from + to) / 2;
    }
    private static final double FROM_THE_BORDER = 24;

    public State state() { return state; }
    public boolean active() { return state != State.IDLE; }
    public boolean owns(String owner) { return active() && owner.equals(this.owner); }
    /** Blocks still to go. */
    public double left() { return mc.player == null ? 0 : Math.hypot(toX - mc.player.getX(), toZ - mc.player.getZ()); }

    /** Stops at once. In the air that means gliding on with nobody at the controls. */
    public void stop() {
        if (!active()) return;
        navigator.cancel(OWNER);
        letGo();
        state = State.IDLE;
    }

    private void letGo() {
        rotations.release(OWNER);
        inventory.release(OWNER);
        inventory.transfers().release(OWNER);
        pilot = null; terrain = null; search = null; way = null; spot = null;
    }

    private void change(State next) {
        LOGGER.debug("Flyer: {} at {}, {} after {} ticks", next, mc.player.blockPosition().toShortString(), state, ticks);
        state = next;
        ticks = 0;
    }

    /** Somebody has asked for another journey. That one is wanted now, and from the air it begins with coming down. */
    private void giveUp() {
        if (!mc.player.isFallFlying()) { stop(); return; }
        givenUp = true;
        then = null;
        toX = aimX = mc.player.getX(); toZ = aimZ = mc.player.getZ();
        spot = null;
        change(State.LANDING);
    }
    private boolean givenUp;

    /** Down again, or never up. The rest is walked. */
    private void walkOn() {
        letGo();
        String whose = owner;
        Goal goal = then;
        state = State.IDLE;
        if (goal != null) navigator.go(whose, goal);
    }

    // ---------------------------------------------------------------- tick by tick

    public void tick() {
        if (!active()) { putArmourBack(); return; }
        if (mc.player == null || mc.level != world || !mc.player.isAlive()) { letGo(); state = State.IDLE; armour = ItemStack.EMPTY; return; }
        // Time stands still for the player, and so it does for whatever is counted here.
        if (OpenScreens.paused(mc)) return;
        if (navigator.active() && !navigator.owns(OWNER) && !givenUp) giveUp();
        if (!active()) return;
        ticks++;
        if (lit > 0) lit--;
        try {
            switch (state) {
                case PREPARING -> prepare();
                case WALKING_OUT -> walkOut();
                case TAKING_OFF -> takeOff();
                case FLYING -> fly();
                case LANDING -> land();
                default -> { }
            }
        } catch (RuntimeException failure) {
            LOGGER.error("Flyer failed", failure);
            stop();
        }
    }

    // ---------------------------------------------------------------- on the ground

    private boolean wearing() { return usable(mc.player.getItemBySlot(EquipmentSlot.CHEST), WORN); }

    private static int usesLeft(ItemStack stack) { return stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : Integer.MAX_VALUE; }
    private static boolean usable(ItemStack stack, int least) { return stack.has(DataComponents.GLIDER) && usesLeft(stack) > least; }

    /** Where the elytra with most use left in it is, or -1. */
    private int spareElytra() {
        int best = -1, most = WORN * 3;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (usable(stack, most)) { most = usesLeft(stack); best = slot; }
        }
        return best;
    }

    /** One without a star in it. The others go off in the face of whoever they pull. */
    private static boolean isRocket(ItemStack stack) {
        if (!stack.is(Items.FIREWORK_ROCKET)) return false;
        var fireworks = stack.get(DataComponents.FIREWORKS);
        return fireworks == null || fireworks.explosions().isEmpty();
    }

    private int rockets() {
        int count = isRocket(mc.player.getOffhandItem()) ? mc.player.getOffhandItem().getCount() : 0;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE; slot++) if (isRocket(mc.player.getInventory().getItem(slot))) count += mc.player.getInventory().getItem(slot).getCount();
        return count;
    }

    private void prepare() {
        var transfers = inventory.transfers();
        if (OpenScreens.packTaken(mc) || transfers.busy()) { if (ticks > 200) walkOn(); return; }
        if (!wearing()) {
            int from = spareElytra();
            if (from < 0) { walkOn(); return; }
            ItemStack worn = mc.player.getItemBySlot(EquipmentSlot.CHEST).copy();
            if (transfers.begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(from, CHEST), 1) && armour.isEmpty() && !worn.has(DataComponents.GLIDER)) armour = worn;
            return;
        }
        if (!rocketsAtHand()) return;
        BlockPos feet = mc.player.blockPosition();
        if (sky() ? openSky(feet.getX(), feet.getY(), feet.getZ()) : new AirSearch(look(), mc.player.getX(), mc.player.getY() + 3, mc.player.getZ(), toX, toZ).status() != AirSearch.Status.UNREACHABLE) {
            change(State.TAKING_OFF);
            return;
        }
        navigator.go(OWNER, inTheOpen(navigator.look()));
        change(State.WALKING_OUT);
    }

    /** Any place to take off from. Under the ground the way there leads up, and whoever only looks round about digs in all directions. */
    private Goal inTheOpen(LiveTerrain ground) {
        return new Goal() {
            @Override public boolean reached(int x, int y, int z) { return RouteSearch.stand(ground, x, y, z) >= 0 && (ground.at(x, y, z) & Terrain.WATER) == 0 && roomy(ground, x, y, z); }
            @Override public double estimate(int x, int y, int z) {
                if (!sky()) return 0;
                int top = mc.level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null ? mc.level.getSeaLevel() : height(x, z);
                return Costs.between(0, Math.max(0, top - y), 0);
            }
        };
    }

    /** Whether rockets are where they can be used from. Fetches them otherwise. */
    private boolean rocketsAtHand() {
        if (isRocket(mc.player.getOffhandItem()) || inventory.findHotbar(Flyer::isRocket) >= 0) return true;
        int from = inventory.findInventory(Flyer::isRocket);
        if (from < 0) return true;
        int free = -1;
        for (int slot = 0; slot < InventoryTransfers.HOTBAR_SIZE && free < 0; slot++) if (inventory.stackAt(slot).isEmpty()) free = slot;
        inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(from, InventoryTransfers.menuSlot(free < 0 ? inventory.selectedSlot() : free)), 1);
        return false;
    }

    /** Whether this is a dimension with a sky to fly in rather than a roof to fly under. */
    private boolean sky() { return !mc.level.dimensionType().hasCeiling(); }

    /** Nothing overhead for three blocks around, and nothing in the way of climbing out towards where it is going. */
    private boolean openSky(int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (height(x + dx, z + dz) > y + 1) return false;
        double length = Math.max(1, Math.hypot(toX - x, toZ - z));
        for (int ahead = 4; ahead <= 28; ahead += 2)
            if (height((int) Math.floor(x + (toX - x) / length * ahead), (int) Math.floor(z + (toZ - z) / length * ahead)) > y + ahead * 0.6) return false;
        return true;
    }

    private int height(int x, int z) { return mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z); }

    private boolean roomy(Terrain ground, int x, int y, int z) {
        if (sky()) return openSky(x, y, z);
        for (int up = 0; up < 8; up++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (up > 0 && !Terrain.open(ground.at(x + dx, y + up, z + dz))) return false;
        return true;
    }

    private void walkOut() {
        if (navigator.active() && navigator.owns(OWNER)) {
            // By now it would be on its way on foot already.
            if (ticks > LONGEST_WAY_OUT) { navigator.cancel(OWNER); walkOn(); }
            return;
        }
        if (navigator.state() == Navigator.State.ARRIVED) change(State.PREPARING);
        else walkOn();
        // Out there and still not free to go: then this is no place to fly from.
        if (++attempts > 6) walkOn();
    }

    private static final int LONGEST_WAY_OUT = 1800;

    /** A jump, and then the jump key again in the air, which is what opens the wings. */
    private void takeOff() {
        if (OpenScreens.stops(mc)) return;
        if (mc.player.isFallFlying()) {
            // It went up from here, so it can come down here as well.
            if (haven == null) haven = mc.player.blockPosition();
            pilot = new Pilot(look());
            change(State.FLYING);
            return;
        }
        if (ticks > 60) { if (++attempts > 3) walkOn(); else change(State.PREPARING); return; }
        aim(bearing(), -50);
        if (mc.player.onGround() ? ticks % 10 == 1 : ticks % 2 == 0) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP);
    }

    private float bearing() { return (float) (Math.toDegrees(Math.atan2(toZ - mc.player.getZ(), toX - mc.player.getX())) - 90); }

    // ---------------------------------------------------------------- in the air

    private LiveTerrain look() {
        if (terrain == null || --terrainAge <= 0) { terrain = navigator.look(); terrainAge = 8; }
        return terrain;
    }

    private Glider body() {
        Vec3 at = mc.player.position(), going = mc.player.getDeltaMovement();
        return new Glider(at.x, at.y, at.z, going.x, going.y, going.z, burning());
    }

    /** Ticks a rocket will still push for, as far as can be told. */
    private int burning() {
        if (lit > 0) return lit;
        // One that pulls the player stays with them. Anybody else's is gone in a moment.
        return mc.level.getEntitiesOfClass(FireworkRocketEntity.class, mc.player.getBoundingBox().inflate(1.5)).isEmpty() ? 0 : 3;
    }

    private void fly() {
        if (!mc.player.isFallFlying() || mc.player.isInWater()) { down(); return; }
        keepElytra();
        Glider body = body();
        double left = Math.hypot(aimX - body.x(), aimZ - body.z());
        if (left < nearest - 4) { nearest = left; stuck = 0; } else if (++stuck > 1200) { change(State.LANDING); return; }
        if (!ending && left < 150) {
            if (upNext == null && (upNext = legs.get()) == null) ending = true;
            else if (left < 40) {
                toX = aimX = inside(upNext.x(), true); toZ = aimZ = inside(upNext.z(), false);
                upNext = null; way = null; search = null; wayDone = false;
                nearest = Double.MAX_VALUE; attempts = 0;
                return;
            }
        }
        // Looked for as soon as the ground there can be seen, so that the way leads to it and not past it.
        if (ending && spot == null && left < 110 && ticks % 10 == 0) {
            spot = landingSpot(toX, toZ, 48);
            if (spot != null) {
                aimX = spot.getX() + 0.5; aimZ = spot.getZ() + 0.5;
                way = null; search = null; wayDone = false;
                nearest = Double.MAX_VALUE;
            }
        }
        if (ticks % 20 == 0 && turnsBack(body)) return;
        double height = spot == null ? 40 : body.y() - spot.getY();
        if (ending && left < Math.min(16 + body.across() * 10, 6 + height) && (spot != null || stuck > 200)) { change(State.LANDING); return; }
        pilot = pilot.over(look());
        Pilot.Order order = sky() ? overLand(body) : underTheRoof(body);
        aim(order.yaw(), order.pitch());
        if (order.rocket() && !light() && rockets() == 0 && body.y() < floor() - ABOVE / 2.0) change(State.LANDING);
    }

    /** The last place that was seen where one could come down unhurt. */
    private BlockPos haven;
    private boolean turnedBack;
    /** How far a rocket gets one and what a block of height is worth, both in blocks, and what is kept back of that. In the open it is twice as far, but it is this that has to last. */
    private static final double PER_ROCKET = 70, PER_HEIGHT = 4, SPARE = 80;

    /**
     * Over a sea of lava or over nothing at all there is no coming down. So the last place to land is kept in mind, and before the rockets
     * are too few to get back there it turns round, unless there is another one in sight by then.
     */
    private boolean turnsBack(Glider body) {
        if (turnedBack) return false;
        BlockPos near = landingSpot(body.x(), body.z(), 12);
        if (near != null) { haven = near; return false; }
        if (haven == null || harmless(body)) return false;
        double back = Math.hypot(haven.getX() - body.x(), haven.getZ() - body.z());
        if (rockets() * PER_ROCKET + Math.max(0, body.y() - haven.getY()) * PER_HEIGHT > back + SPARE) return false;
        LOGGER.debug("Flyer: turns back with {} rockets left and {} blocks to go to {}", rockets(), (int) back, haven.toShortString());
        backTo(haven);
        return true;
    }

    private void backTo(BlockPos place) {
        turnedBack = ending = true;
        spot = place;
        aimX = place.getX() + 0.5; aimZ = place.getZ() + 0.5;
        way = null; search = null; wayDone = false;
        nearest = Double.MAX_VALUE; stuck = 0;
        if (state != State.FLYING) { pilot = new Pilot(look()); change(State.FLYING); }
    }

    /** Whether whoever comes down right here comes down on something, or in water. */
    private boolean harmless(Glider body) {
        int x = (int) Math.floor(body.x()), z = (int) Math.floor(body.z()), y = surface(look(), x, z, (int) body.y());
        return y != Integer.MIN_VALUE && (look().at(x, y - 1, z) & (Terrain.LAVA | Terrain.HURTS | Terrain.HOT)) == 0;
    }

    private Pilot.Order overLand(Glider body) {
        double low = floor();
        return pilot.fly(body, aimX, aimZ, low, low + Pilot.SWING + 15);
    }

    /** The height to stay above: over the highest ground for a good way ahead, as far as it is loaded. */
    private double floor() {
        double x = mc.player.getX(), z = mc.player.getZ(), length = Math.max(1, Math.hypot(aimX - x, aimZ - z)), dx = (aimX - x) / length, dz = (aimZ - z) / length;
        int highest = mc.level.getSeaLevel();
        for (int ahead = -16; ahead <= 176; ahead += 6) for (int aside = -12; aside <= 12; aside += 6) {
            int bx = (int) Math.floor(x + dx * ahead - dz * aside), bz = (int) Math.floor(z + dz * ahead + dx * aside);
            if (mc.level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) != null) highest = Math.max(highest, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz));
        }
        return highest + ABOVE;
    }

    /** By a way found beforehand, and the next stretch of it looked for before this one ends. */
    private Pilot.Order underTheRoof(Glider body) {
        AirSearch.Point end = way == null ? null : way.getLast();
        boolean ending = end == null || !wayDone && end.to(body.x(), body.y(), body.z()) < 70;
        if (search == null && ending) {
            search = end == null ? new AirSearch(navigator.look(), body.x(), body.y(), body.z(), aimX, aimZ) : new AirSearch(navigator.look(), end.x(), end.y(), end.z(), aimX, aimZ);
        }
        if (search != null && search.advance(3_000_000) != AirSearch.Status.RUNNING) {
            if (search.status() != AirSearch.Status.UNREACHABLE) {
                List<AirSearch.Point> all = new java.util.ArrayList<>(way == null ? List.of() : way);
                all.addAll(search.way());
                way = List.copyOf(all.subList(Math.max(0, all.size() - 400), all.size()));
                wayDone = search.status() == AirSearch.Status.FOUND;
            }
            search = null;
        }
        Pilot.Order order = way == null ? null : pilot.follow(body, way);
        // Nothing to follow yet. Round and round where it is, which costs little height.
        return order != null ? order : pilot.fly(body, end == null ? body.x() + 6 : end.x(), end == null ? body.z() + 6 : end.z(), body.y() - 3, body.y() + 6);
    }

    /** Lights a rocket. False when there is none, or not yet another one. */
    private boolean light() {
        if (lit > 0) return true;
        ItemStack rocket = mc.player.getOffhandItem();
        InteractionHand hand = InteractionHand.OFF_HAND;
        if (!isRocket(rocket)) {
            int slot = inventory.findHotbar(Flyer::isRocket);
            if (slot < 0) { if (!OpenScreens.packTaken(mc) && !inventory.transfers().busy()) rocketsAtHand(); return rockets() > 0; }
            if (!inventory.select(OWNER, PRIORITY, slot, false, true)) return true;
            rocket = mc.player.getInventory().getItem(slot);
            hand = InteractionHand.MAIN_HAND;
        }
        var fireworks = rocket.get(DataComponents.FIREWORKS);
        lit = 10 * (1 + (fireworks == null ? 1 : fireworks.flightDuration())) + 2;
        mc.gameMode.useItem(mc.player, hand);
        return true;
    }

    /** Swaps an elytra that is about to give out for a fresh one, in one click so that the flight goes on. */
    private void keepElytra() {
        if (usesLeft(mc.player.getItemBySlot(EquipmentSlot.CHEST)) > WORN || OpenScreens.packTaken(mc) || inventory.transfers().busy()) return;
        int fresh = spareElytra();
        if (fresh < 0) { if (state == State.FLYING) change(State.LANDING); return; }
        if (InventoryTransfers.isHotbarIndex(fresh)) inventory.transfers().swapHotbar(OWNER, PRIORITY, CHEST, fresh);
        else inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(fresh, InventoryTransfers.menuSlot((inventory.selectedSlot() + 1) % 9)), 0);
    }

    private void land() {
        if (!mc.player.isFallFlying() || mc.player.isInWater()) { down(); return; }
        keepElytra();
        Glider body = body();
        if (spot == null || Math.hypot(spot.getX() - body.x(), spot.getZ() - body.z()) > 40) {
            spot = landingSpot(body.x(), body.z(), 32);
            // Lava all round, or nothing at all. Water would do, or anything else that is hard. Otherwise it is back to where there was ground last.
            if (spot == null && haven != null && !harmless(body) && Math.hypot(haven.getX() - body.x(), haven.getZ() - body.z()) > 40) { backTo(haven); return; }
            if (spot == null) { int y = surface(look(), mc.player.getBlockX(), mc.player.getBlockZ(), (int) body.y()); spot = new BlockPos(mc.player.getBlockX(), y == Integer.MIN_VALUE ? mc.level.getSeaLevel() : y, mc.player.getBlockZ()); }
        }
        Pilot.Order order = new Pilot(look()).descend(body, spot.getX() + 0.5, spot.getZ() + 0.5, spot.getY());
        aim(order.yaw(), order.pitch());
        if (order.rocket()) light();
    }

    /** The nearest place to a point that is level and solid all round, and open from this height down. Null when there is none. */
    private BlockPos landingSpot(double x, double z, int radius) {
        LiveTerrain ground = navigator.look();
        int cx = (int) Math.floor(x), cz = (int) Math.floor(z), from = (int) Math.floor(mc.player.getY());
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double far = Math.hypot(dx, dz);
            if (far >= least || far > radius) continue;
            int y = surface(ground, cx + dx, cz + dz, from);
            if (y == Integer.MIN_VALUE || y >= from - 1) continue;
            boolean good = true;
            for (int sx = -1; sx <= 1 && good; sx++) for (int sz = -1; sz <= 1 && good; sz++) {
                int beside = surface(ground, cx + dx + sx, cz + dz + sz, from);
                good = beside != Integer.MIN_VALUE && Math.abs(beside - y) <= 1 && Terrain.floor(ground.at(cx + dx + sx, beside - 1, cz + dz + sz));
            }
            if (good) { least = far; best = new BlockPos(cx + dx, y, cz + dz); }
        }
        return best;
    }

    /** The first cell above ground, going straight down from a height. */
    private int surface(Terrain ground, int x, int z, int from) {
        // Down to the highest there is at all there is nothing to look at.
        if (sky() && mc.level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) from = Math.min(from, height(x, z) + 1);
        for (int y = Math.min(from, mc.level.getMaxY()); y >= mc.level.getMinY(); y--) {
            int cell = ground.at(x, y, z);
            if ((cell & Terrain.UNKNOWN) != 0) return Integer.MIN_VALUE;
            if (!Terrain.open(cell) || (cell & Terrain.WATER) != 0) return y + 1;
        }
        return Integer.MIN_VALUE;
    }

    /** On the ground, or in water, meant or not. */
    private void down() {
        if (!mc.player.onGround() && !mc.player.isInWater() && ticks < 40) { if (ticks % 2 == 0) PlayerInputOverrides.hold(PlayerInputOverrides.Key.JUMP); return; }
        if (!turnedBack && left() > 120 && attempts++ < 6 && lacking() == null) {
            letGo();
            aimX = toX; aimZ = toZ;
            nearest = Double.MAX_VALUE;
            change(State.PREPARING);
        } else walkOn();
    }

    private void aim(float yaw, float pitch) {
        rotations.request(new RotationService.Request(OWNER, PRIORITY, RotationService.Mode.CLIENT, yaw, Math.clamp(pitch, -90, 90), 720, 180, 180, false));
    }

    /** The chestplate goes back on once there is ground underfoot. */
    private void putArmourBack() {
        if (armour.isEmpty() || mc.player == null) return;
        if (!mc.player.isAlive()) { armour = ItemStack.EMPTY; return; }
        if (!mc.player.onGround() || OpenScreens.packTaken(mc) || inventory.transfers().busy()) return;
        int from = -1;
        for (int slot = 0; slot < InventoryTransfers.INVENTORY_SIZE && from < 0; slot++) if (ItemStack.isSameItemSameComponents(mc.player.getInventory().getItem(slot), armour)) from = slot;
        if (from < 0 || inventory.transfers().begin(OWNER, PRIORITY, InventoryTransfers.equipPlan(from, CHEST), 1)) armour = ItemStack.EMPTY;
    }
}
