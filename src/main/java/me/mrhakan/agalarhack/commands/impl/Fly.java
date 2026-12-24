package me.mrhakan.agalarhack.commands.impl;

/** {@code .goto} on elytra, however near it is. */
public final class Fly extends Goto {
    public Fly() { super("fly", "Flies you to a position or a waypoint on elytra and lands there", "fly <x> <z> | fly <x> <y> <z> | fly <waypoint> | fly stop"); }
    @Override protected boolean insists() { return true; }
}
