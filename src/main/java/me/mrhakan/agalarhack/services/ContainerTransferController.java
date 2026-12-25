package me.mrhakan.agalarhack.services;

import java.util.Objects;
import me.mrhakan.agalarhack.managers.UtilityActionManager;

/**
 * Executes owned vanilla-container click sequences, one click per tick.
 *
 * <p>Only one owner holds the channel at a time. Plans start with an empty cursor and a valid
 * player or station menu; losing that menu drops the untrusted remainder and recovers a carried
 * stack through the player's inventory when it is safe. Priority preemption never strands a cursor
 * stack, and a full inventory holds recovery rather than dropping an item. The click plan itself is
 * bounded and unit tested without a running client.
 */
public final class ContainerTransferController {
    /** Minecraft-facing operations; every method is called on the client thread. */
    public interface Controls {
        /** Play state is normal: world and living player, own inventory menu present, and the player not in it. */
        boolean ready();
        /** Whether this one may start clicking now. With a screen open that is only for whoever works on behind it. */
        default boolean lets(String owner) { return true; }
        /** Whether what this one started may be finished now. */
        default boolean finishes(String owner) { return lets(owner); }
        /** Menu-bound validation; ordinary inventory clients retain the old 0..45 boundary. */
        default boolean validSlot(int containerId, int slot) { return slot >= 0 && slot <= InventoryTransfers.MENU_OFFHAND; }
        /** Whether the mouse cursor currently carries a stack. */
        boolean cursorEmpty();
        /** Menu slot id of an empty storage slot, or -1 when the inventory is full. */
        int emptyStorageMenuSlot();
        /** A vanilla left-click PICKUP on a menu slot. */
        void pickup(int menuSlot);
        /** A vanilla SWAP click exchanging a menu slot with a hotbar index 0..8. */
        void swap(int menuSlot, int hotbarIndex);
        /** A vanilla THROW click dropping one item, or the whole stack, out of a menu slot. */
        void drop(int menuSlot, boolean wholeStack);

        /** Whether a captured non-player menu is still the active, expected click target. */
        default boolean ready(int containerId) { return ready(); }
        /** Whether that menu's carried stack is empty. */
        default boolean cursorEmpty(int containerId) { return cursorEmpty(); }
        /** Clickable player-inventory slot for cursor recovery, or -1 when none is safe. */
        default int returnStorageMenuSlot(int containerId) { return emptyStorageMenuSlot(); }
        /** One left/right vanilla PICKUP click in the bound menu. */
        default void pickup(int containerId, int menuSlot, int button) {
            if (button != 0) throw new UnsupportedOperationException("right-click pickup is not supported by this control");
            pickup(menuSlot);
        }
    }

    /** Existing equipment transfers stay short; crafting layouts use a separately bounded queue. */
    private static final int MAX_PLAN = 3;
    private static final int MAX_CLICK_PLAN = 256;
    /**
     * Container clicks are applied optimistically on the client. Keep recipe/station ownership for
     * a few empty-cursor observations so a late server correction can still enter safe recovery.
     */
    private static final int SERVER_CONFIRM_TICKS = 3;
    /** How long a stack may lie on the cursor with nobody to answer for it: long enough for a click under way to land. */
    private static final int STRANDED_TICKS = 10;
    private static final String STRANDED = "stranded cursor";

    /** A vanilla PICKUP click. Button 0 takes/places a stack; button 1 places one item. */
    public record Click(int menuSlot, int button) {
        public Click {
            if (menuSlot < 0 || menuSlot > 89) {
                throw new IllegalArgumentException("Menu slot must be 0..89, got " + menuSlot);
            }
            if (button < 0 || button > 1) throw new IllegalArgumentException("Pickup button must be 0 or 1");
        }
    }

    private final Controls controls;
    private final UtilityActionManager actions;
    private String owner;
    private int priority;
    private Click[] plan = new Click[0];
    private int step;
    /** -1 means the ordinary player inventory menu. */
    private int containerId = -1;
    private int cooldown;
    private int delay = 1;
    private int planDelay = 1;
    private boolean confirmServer;
    private boolean awaitingConfirmation;
    private int emptyConfirmTicks;
    private boolean recovering;
    /** True only when cursor recovery cannot make progress without an external change. */
    private boolean recoveryBlocked;
    // Ownership may end or change after a click; neither gives the current tick another click.
    private boolean clickedThisTick;
    private int strandedTicks;

    public ContainerTransferController(Controls controls, UtilityActionManager actions) {
        this.controls = Objects.requireNonNull(controls);
        this.actions = Objects.requireNonNull(actions);
    }

    private boolean canPreempt(String owner, int priority) {
        if (busy() && !(priority > this.priority && !recovering)) return false;
        return actions.claimContainer(owner, priority);
    }

    public void setDelay(int ticks) { this.delay = clampDelay(ticks); }
    private static int clampDelay(int ticks) { return Math.max(0, Math.min(20, ticks)); }
    public boolean busy() { return owner != null; }
    public boolean owns(String owner) { return this.owner != null && this.owner.equals(owner); }

    /** Queues a short plan of ordinary left-click inventory transfers. */
    public boolean begin(String owner, int priority, int[] menuSlots) {
        return begin(owner, priority, menuSlots, delay);
    }

    /** Queues a short plan paced by its owner rather than another module's last setting. */
    public boolean begin(String owner, int priority, int[] menuSlots, int delayTicks) {
        if (menuSlots == null || menuSlots.length == 0 || menuSlots.length > MAX_PLAN) return false;
        Click[] clicks = new Click[menuSlots.length];
        try {
            for (int i = 0; i < menuSlots.length; i++) clicks[i] = new Click(menuSlots[i], 0);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        return beginClicks(owner, priority, -1, clicks, delayTicks, false);
    }

    /**
     * Queues a bounded recipe or container transfer in a captured vanilla menu. The same ownership,
     * cursor checks, one-click-per-tick budget, and recovery path used by inventory modules apply.
     */
    public boolean beginClicks(String owner, int priority, int containerId, Click[] clicks, int delayTicks) {
        return beginClicks(owner, priority, containerId, clicks, delayTicks, true);
    }

    private boolean beginClicks(String owner, int priority, int containerId, Click[] clicks,
            int delayTicks, boolean confirmServer) {
        if (owner == null || owner.isBlank() || containerId < -1 || clicks == null
                || clicks.length == 0 || clicks.length > MAX_CLICK_PLAN) return false;
        for (Click click : clicks) if (click == null || !controls.validSlot(containerId, click.menuSlot())) return false;
        if (!controls.lets(owner) || !controls.ready(containerId) || !controls.cursorEmpty(containerId)) return false;
        if (!canPreempt(owner, priority)) return false;
        this.owner = owner;
        this.priority = priority;
        this.plan = clicks.clone();
        this.step = 0;
        this.containerId = containerId;
        this.cooldown = 0;
        this.planDelay = clampDelay(delayTicks);
        this.confirmServer = confirmServer;
        this.awaitingConfirmation = false;
        this.emptyConfirmTicks = 0;
        this.recovering = false;
        this.recoveryBlocked = false;
        return true;
    }

    /** One atomic hotbar swap that never touches the cursor. */
    public boolean swapHotbar(String owner, int priority, int menuSlot, int hotbarIndex) {
        if (clickedThisTick || owner == null || owner.isBlank()
                || hotbarIndex < 0 || hotbarIndex >= InventoryTransfers.HOTBAR_SIZE
                || menuSlot < 0 || menuSlot > InventoryTransfers.MENU_OFFHAND) return false;
        if (!controls.lets(owner) || !controls.ready() || !controls.cursorEmpty() || !canPreempt(owner, priority)) return false;
        finish();
        clickedThisTick = true;
        controls.swap(menuSlot, hotbarIndex);
        return true;
    }

    /** One atomic THROW click that never involves the cursor. */
    public boolean dropSlot(String owner, int priority, int menuSlot, boolean wholeStack) {
        if (clickedThisTick || owner == null || owner.isBlank()
                || menuSlot < 0 || menuSlot > InventoryTransfers.MENU_OFFHAND) return false;
        if (!controls.lets(owner) || !controls.ready() || !controls.cursorEmpty() || !canPreempt(owner, priority)) return false;
        finish();
        clickedThisTick = true;
        controls.drop(menuSlot, wholeStack);
        return true;
    }

    /** Starts the click budget and advances a plan. Call once per client tick, before modules. */
    public void tick() {
        clickedThisTick = false;
        if (owner == null && !pickUpWhatIsStranded()) return;
        if (!controls.finishes(owner) || !controls.ready(containerId)) {
            // Drop the untrusted remainder and recover only after the ordinary player menu returns.
            plan = new Click[0];
            step = 0;
            recovering = true;
            recoveryBlocked = true;
            containerId = -1;
            return;
        }
        if (cooldown > 0) { cooldown--; return; }
        if (step < plan.length) {
            Click click = plan[step++];
            clickedThisTick = true;
            controls.pickup(containerId, click.menuSlot(), click.button());
            if (confirmServer && step == plan.length) {
                awaitingConfirmation = true;
                emptyConfirmTicks = 0;
            }
            cooldown = planDelay;
            return;
        }
        if (!controls.cursorEmpty(containerId)) {
            emptyConfirmTicks = 0;
            int destination = controls.returnStorageMenuSlot(containerId);
            if (destination >= 0) {
                clickedThisTick = true;
                controls.pickup(containerId, destination, 0);
                awaitingConfirmation = confirmServer;
                cooldown = planDelay;
                recovering = true;
                recoveryBlocked = false;
                return;
            }
            // A full inventory holds the channel rather than dropping a carried item.
            recovering = true;
            recoveryBlocked = true;
            return;
        }
        if (awaitingConfirmation && ++emptyConfirmTicks < SERVER_CONFIRM_TICKS) return;
        finish();
    }

    /**
     * A server that runs behind can correct a click long after its plan was done, and leaves a stack on
     * the cursor that nobody owns. Every plan starts with an empty cursor, so nothing would ever move
     * again. With no screen open the player cannot be holding it either: it goes back into the pack.
     */
    private boolean pickUpWhatIsStranded() {
        if (!controls.finishes(STRANDED) || !controls.ready(-1) || controls.cursorEmpty(-1)) { strandedTicks = 0; return false; }
        if (++strandedTicks < STRANDED_TICKS) return false;
        strandedTicks = 0;
        owner = STRANDED;
        priority = Integer.MAX_VALUE;
        planDelay = 1;
        confirmServer = true;
        recovering = true;
        return true;
    }

    public boolean recovering() { return recovering; }
    public boolean recoveryBlocked() { return recovering && recoveryBlocked; }

    /** Releases ownership unless a cursor stack still needs safe recovery. */
    public void release(String owner) {
        if (!owns(owner)) return;
        if (!controls.ready(containerId) || !controls.cursorEmpty(containerId)) {
            plan = new Click[0];
            step = 0;
            recovering = true;
            recoveryBlocked = !controls.ready(containerId)
                    || (!controls.cursorEmpty(containerId) && controls.returnStorageMenuSlot(containerId) < 0);
            if (!controls.ready(containerId)) containerId = -1;
            return;
        }
        if (awaitingConfirmation && emptyConfirmTicks < SERVER_CONFIRM_TICKS) return;
        finish();
    }

    /** Unconditional teardown for world changes and player replacement. */
    public void clear() {
        owner = null; priority = 0; plan = new Click[0]; step = 0; containerId = -1;
        cooldown = 0; confirmServer = false; awaitingConfirmation = false; emptyConfirmTicks = 0;
        recovering = false; recoveryBlocked = false; clickedThisTick = false;
    }

    private void finish() {
        owner = null; priority = 0; plan = new Click[0]; step = 0; containerId = -1;
        confirmServer = false; awaitingConfirmation = false; emptyConfirmTicks = 0;
        recovering = false; recoveryBlocked = false;
    }
}
