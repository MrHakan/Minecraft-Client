package me.mrhakan.agalarhack.services;

/** The other half of {@link AutoGrindLifeGameTest}: what gets in the way of the work itself, and not of whoever does it. */
public final class AutoGrindWorkGameTest extends AutoGrindLifeGameTest {
    @Override void scenes() { work(); }
}
