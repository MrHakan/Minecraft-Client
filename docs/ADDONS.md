# Writing an addon

An addon is an ordinary Fabric mod that declares one extra entrypoint. There is no addon folder, no
jar scanner and no separate class loader: discovery is the Fabric loader's job, so dependency
versions, load order and mod metadata all work the way they already do for every other mod.

This document describes API version `2`, which came with 2.2.00 — see
[What is published, and what is not](#what-is-published-and-what-is-not).

## The shortest addon that does something

`fabric.mod.json`:

```json
{
  "schemaVersion": 1,
  "id": "my-addon",
  "version": "1.0.0",
  "name": "My Addon",
  "environment": "client",
  "entrypoints": {
    "agalarhack": ["com.example.MyAddon"]
  },
  "depends": {
    "agalarhack": ">=2.2.00"
  }
}
```

The `depends` entry is what makes a missing client a clean refusal instead of a crash: the loader
declines to start and says which mod is absent, rather than letting your classes load and fail on
the first `AddonContext` they touch. It is not needed for ordering — this client asks the loader for
its addon entrypoints itself, so your entrypoint is called when it is ready, whatever order the mods
initialised in.

`MyAddon.java`:

```java
public class MyAddon implements AgalarHackAddon {
    @Override
    public void onAgalarHackReady(AddonContext context) {
        if (!AgalarHackApi.supports(2)) {
            context.logger().warn("built against API 2, found {}; not registering",
                    AgalarHackApi.version());
            return;
        }
        context.addModule(new MyModule());
        context.addCommand(new MyCommand());
        context.addWidget(new MyWidget());
        context.events().onChat(chat -> {
            if (chat.text().contains("restarting")) context.notify(AddonContext.Notice.WARNING, "The server is about to restart");
        });
    }
}
```

`onAgalarHackReady` is called exactly once, during client startup, on the client thread. There is no
world and no player yet, so do your registering here and leave anything that needs a world to the
module's own `onEnable` and tick callbacks.

## Building against it

This client is not on a Maven repository, so depend on the jar you have:

```gradle
dependencies {
    modImplementation files("libs/agalarhack-2.2.00.jar")
}
```

Use the same Minecraft version, the same mappings and the same Java release as this project —
Minecraft 26.4.1, Mojang mappings, Java 25. A module compiled against different mappings will not
resolve the Minecraft types it inherits.

## What you get

`AddonContext` is the whole surface:

| Method | What it gives you |
| --- | --- |
| `id()`, `name()`, `version()` | your own mod metadata, as the loader read it |
| `logger()` | an SLF4J logger named `agalarhack-addon/<your id>`, so your output is attributable |
| `addModule(Module)` | a module that appears in the ClickGUI, the module list and the config like any other |
| `addCommand(Command)` | a command under this client's prefix |
| `addWidget(AddonWidget)` | something on the HUD, which the player can move, hide and layer in the HUD editor (API 2) |
| `events()` | `onTick`, `onWorldJoined`, `onWorldLeft` and `onChat`, each giving back a subscription you can close (API 2) |
| `notify(Notice, String)` | a short message where the client shows its own (API 2) |

A module you register is a first-class one: it gets a keybind setting, a HUD toggle, saved settings
and a ClickGUI entry, because it goes through the same `ModuleManager.register` every built-in module
does. Register settings in `selfSettings()` as usual: `addBooleanSetting`, `addNumberSetting` and
`addChoiceSetting` on the module, `settings.addStringSetting` for free text. The menu draws the right
control for each, checks what is typed into it, and saves it.

A widget draws with its own top left corner at 0, 0 and says how big it is. Its id is put behind your mod
id, so two addons may both call theirs `clock`. The position the player gives it is saved with the layout.

## Rules the loader enforces

- **One turn each, in a guard.** If your addon throws, the exception is logged against your mod id,
  your registrations stop there, and the client and every other addon carry on. You will not take
  anybody down, and you will not be told nicely — check the log.
- **What fails is switched off.** If a listener of yours throws later on, it is logged against your mod
  id, the player is told, and all your listeners and widgets stop until the next start. Your modules and
  commands stay, each in the same guard as the built-in ones.
- **Names are unique.** A module name or a command name or alias that is already taken is refused
  with an `IllegalStateException`. Prefix yours if you are worried; `.addons` and the log will tell
  you which one collided.
- **Ordering is fixed.** Addons load after commands are registered and before saved settings are
  applied, so an addon module receives its saved settings on the very first launch after it is
  installed. This is load-bearing and documented at the call site in `AgalarHackClient`.

## Checking what loaded

`.addons` lists every addon the loader called, its version, how many modules and commands it
registered, and the failure text for any that threw.

## What is published, and what is not

Published: `AgalarHackApi`, `AgalarHackAddon`, `AddonContext`, `AddonEvents`, `AddonWidget`, and — stated
plainly because it is a real commitment — the existing `Module` and `Command` classes, which two of the
`add` methods take.

Not published, deliberately: the event bus itself, the service registry, the scan scheduler, the rotation
service, the HUD layout manager, the config codecs. Every one of those would be frozen the day an
addon touched it, and they are still moving. If you need one, say which and why — that is how
version 3 gets decided, rather than by guessing.

`AgalarHackApi.version()` goes up whenever something is added that an addon has to be able to ask for, or
changed. `supports(n)` says whether an addon written for version `n` finds all it needs here: today that is
1 and 2. Ask it and refuse to register when the answer is no, as in the example above — a module that
half-loads is worse than one that says why it did not. An addon from before 2.2.00 that compares
`version()` with 1 has to be changed to ask `supports(1)`, which needs this version to build against.

It is a method rather than a constant for a reason worth knowing, because the obvious design is
broken: a `public static final int` is a compile-time constant, so javac would bake the value into
your addon and your own version check would compare the literal against itself and always pass. Read
it through `version()` and nothing gets inlined.

## How this is tested

The game test mod declares its own `agalarhack` entrypoint (`TestAddon`) and the
`ModuleBehaviourGameTest` `addonLoaded` scenario asserts that the real Fabric loader called it, that
its module and command are actually registered and findable, and that the loader's record names the
addon's own mod id rather than this client's. That is the same path a third-party addon takes; a unit
test with a hand-made context would only prove the hand-made context works.

`ExternalAddonGameTest` additionally checks two separately compiled fixture jars outside the client
package: jar-origin loading (with the client itself as a negative control), module/command registration,
settings, events, the widget's place on the screen, notices, being switched off after a failure, and
collision/failure containment. They enter the development launch through its classpath.

CI also runs `productionAddonInstallationTest` with Loom's production client launcher. Minecraft
Minecraft since 26.1 uses Loom's non-obfuscated plugin, so the production `jar` and the separately packaged addon
and monitor fixtures need no remapping ([Loom documentation](https://docs.fabricmc.net/develop/loom/)).
The test puts those jars and Fabric API in an isolated real `mods/` directory, then performs three
launches with the same game directory:

1. With the addon installed, change one addon setting and one built-in setting and write the real
   config file.
2. Restart with the addon still installed and assert both values were restored.
3. Remove the addon jar, restart again, and assert the built-in setting still loads and the client
   reaches the title screen.

Each launch has a 120-second startup watchdog. If the title screen is not reached, the production
monitor writes every JVM thread stack to the marker directory and exits nonzero; the workflow also
caps the complete three-launch step at 15 minutes.

**Still manual:** whether a third-party addon's missing external dependency is reported clearly by
Fabric Loader. The production test uses a controlled fixture and does not claim to cover every
third-party mod or loader error path.
