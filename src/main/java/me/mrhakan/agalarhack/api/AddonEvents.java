package me.mrhakan.agalarhack.api;

import java.util.function.Consumer;

/**
 * Things that happen in the game, for an addon that wants to be told. All of it runs on the client
 * thread.
 *
 * <p>Subscriptions belong to the addon that made them. One that throws is reported against the
 * addon's id, and then everything that addon listens to and draws is switched off; nothing else is.
 */
public interface AddonEvents {
    /** Ends a subscription. Closing it twice does nothing. */
    interface Subscription extends AutoCloseable {
        @Override void close();
    }

    /** What came in over chat. Hiding it hides it from the player and from nobody else. */
    interface Chat {
        String text();
        /** True for what the game itself says, false for what a player does. */
        boolean fromGame();
        void hide();
    }

    /** After every client tick with a world and a player in it. */
    Subscription onTick(Runnable listener);

    /** A world is there to be played in: after joining, and after every change of dimension. Not after a death. */
    Subscription onWorldJoined(Runnable listener);

    /** The world is gone: after leaving a server, and after a change of dimension, right before the next one is joined. */
    Subscription onWorldLeft(Runnable listener);

    Subscription onChat(Consumer<Chat> listener);
}
