#!/usr/bin/env bash
#
# Runs the client game tests and checks the mixins they loaded.
#
# `./gradlew build` passes whether or not the client can start. A mixin target is
# named in an annotation string, so a missing one compiles fine and fails at launch;
# a null dereference during client initialisation is a crash no unit test reaches;
# and a module that throws on its first tick in a real world does neither. This is
# the check for all three.
#
# The client drives itself here: it creates a world, opens every screen, toggles
# every module and shuts itself down. Gradle's exit code is therefore the verdict
# on the game tests, and the timeout below is a genuine failure rather than the
# normal way the run ends.
set -uo pipefail

cd "$(dirname "$0")/.."

LOG="${SMOKE_LOG:-build/smoke-client.log}"
# Anything that ends a run, not just a failed assertion. A scenario that throws an NPE, a client that
# dies in the renderer and a JVM that runs out of memory all used to report "(no assertion)".
FAILURE_PATTERN='AssertionError|Game crashed|FormattedException|Exception in thread|OutOfMemoryError|A fatal error has been detected'
TIMEOUT="${SMOKE_TIMEOUT:-2700}"
RUN_DIR=build/run/clientGameTest
mkdir -p "$(dirname "$LOG")"

# Minecraft 26.4 tries Vulkan first and falls back to OpenGL, which needs a 3.3 core context.
# Asking llvmpipe for less makes window creation fail with a misleading error, so these are not
# optional. Neither is EGL: 26.3 replaced GLFW with SDL, and SDL finds no usable GLX visual on Xvfb.
export SDL_VIDEO_FORCE_EGL="${SDL_VIDEO_FORCE_EGL:-1}"
export MESA_GL_VERSION_OVERRIDE="${MESA_GL_VERSION_OVERRIDE:-4.5}"
export MESA_GLSL_VERSION_OVERRIDE="${MESA_GLSL_VERSION_OVERRIDE:-450}"
export GALLIUM_DRIVER="${GALLIUM_DRIVER:-llvmpipe}"
export LIBGL_ALWAYS_SOFTWARE="${LIBGL_ALWAYS_SOFTWARE:-1}"

INIT_SCRIPT="$(mktemp -t mixindbg-XXXXXX.gradle)"
trap 'rm -f "$INIT_SCRIPT"' EXIT
cat > "$INIT_SCRIPT" <<'GRADLE'
gradle.projectsLoaded {
    rootProject {
        afterEvaluate {
            tasks.matching { it.name == 'runClientGameTest' }.configureEach {
                jvmArgs '-Dmixin.debug.export=true'
            }
        }
    }
}
GRADLE

echo "Running the client game tests headless (timeout ${TIMEOUT}s); log: $LOG"
# A previous successful run must not supply transformed classes for a failed/current launch.
python3 - <<'PY'
from pathlib import Path
import shutil
exports = Path('build/run/clientGameTest/.mixin.out')
if exports.exists():
    shutil.rmtree(exports)
PY
if [ "$?" -ne 0 ]; then
    echo 'FAIL: could not clear stale mixin exports'
    exit 1
fi
# Opt-in, and deliberately explicit: the dedicated-server scenarios cannot run until Minecraft's
# server EULA is accepted, and that is the repository owner's call rather than a test's. Read from
# the environment here, where it is always current, and passed to Gradle as a property, because a
# daemon started before the variable was exported would not see it.
EULA_FLAG=()
if [ "${AGALARHACK_ACCEPT_SERVER_EULA:-}" = "true" ]; then
    echo "Server EULA accepted by AGALARHACK_ACCEPT_SERVER_EULA; dedicated-server scenarios will run"
    EULA_FLAG=(-PacceptServerEula=true)
fi

# One group of the tests, as CI runs them side by side; see gameTestGroups in build.gradle.
GROUP_FLAG=()
if [ -n "${SMOKE_GROUP:-}" ]; then
    echo "Only the ${SMOKE_GROUP} group"
    GROUP_FLAG=(-PgameTests="$SMOKE_GROUP")
fi

# Other people's renderers beside the client, such as sodium,iris; see renderMods in build.gradle.
if [ -n "${SMOKE_RENDER_MODS:-}" ]; then
    echo "With ${SMOKE_RENDER_MODS} beside it"
    GROUP_FLAG+=(-PrenderMods="$SMOKE_RENDER_MODS")
fi

timeout "$TIMEOUT" xvfb-run -a --server-args="-screen 0 1280x720x24" \
    ./gradlew runClientGameTest --init-script "$INIT_SCRIPT" "${EULA_FLAG[@]+"${EULA_FLAG[@]}"}" "${GROUP_FLAG[@]+"${GROUP_FLAG[@]}"}" > "$LOG" 2>&1
status=$?

failed=0
note() { echo "FAIL: $*"; failed=1; }

if [ "$status" -eq 124 ]; then
    note "the client game tests did not finish within ${TIMEOUT}s"
elif [ "$status" -ne 0 ]; then
    note "the client game tests failed (gradle exit $status)"
    # The failure, not the 40 lines of loader plumbing wrapped around it.
    grep -A6 -m2 -E "$FAILURE_PATTERN" "$LOG" | head -30
fi

if grep -qiE 'mixin.*(error applying|failed to apply)' "$LOG"; then
    note "a mixin failed to apply"
    grep -iE 'mixin.*(error applying|failed to apply)' "$LOG" | head
fi

# Every mixin listed in the config must have produced a transformed class. A class
# that is never loaded produces no export, which is why the config is the source of
# truth here rather than a hand-kept list.
OUT="$RUN_DIR/.mixin.out/class"
while read -r target; do
    [ -z "$target" ] && continue
    # Sodium builds the meshes of the world itself and never loads the game's way of doing it. Xray hangs on that one, and does
    # nothing with Sodium installed.
    if [ -n "${SMOKE_RENDER_MODS:-}" ] && [ "$target" = "net/minecraft/client/renderer/chunk/SectionCompiler" ]; then
        echo "not loaded beside ${SMOKE_RENDER_MODS}: $target"
        continue
    fi
    if [ ! -f "$OUT/$target.class" ]; then
        note "$target was never transformed"
        continue
    fi
    if ! javap -p -c "$OUT/$target.class" 2>/dev/null | grep -q 'agalarhack'; then
        note "$target was transformed but carries no agalarhack injection"
    else
        echo "ok: $target"
    fi
done < <(python3 - <<'PY'
import json, pathlib, re
config = json.load(open("src/main/resources/agalarhack.mixins.json"))
for name in config["client"]:
    source = pathlib.Path("src/main/java/me/mrhakan/agalarhack/mixin", name + ".java").read_text()
    target = re.search(r"@Mixin\(\s*(\w+)\.class", source).group(1)
    imported = re.search(r"import ([\w.]+\." + target + ");", source).group(1)
    # Packages are written small and classes are not. A class within a class is exported as Outer$Inner.
    parts = imported.split(".")
    first = next(i for i, part in enumerate(parts) if part[0].isupper())
    print("/".join(parts[:first] + ["$".join(parts[first:])]))
PY
)

# What the game tests themselves reported, so a passing CI log says what was covered
# rather than only that nothing blew up.
grep -F '(agalarhack-gametest)' "$LOG" | grep -vE ' ok$' | sed 's/.*(agalarhack-gametest) /  /'

if [ "$failed" -ne 0 ]; then
    # Repeated last, deliberately. A failing job's log ends with several hundred lines of runner
    # cleanup, and GitHub's log API returns the tail, so an assertion printed when it happened sits
    # out of reach and costs a full log download to read. Here it is the last thing in the step.
    echo
    echo "=== what failed ==="
    if ! grep -m1 -A4 -E "$FAILURE_PATTERN" "$LOG" | sed 's/^/  /' | grep -q .; then
        # A scenario that threw something unexpected used to land here as "(no assertion)", which is
        # the least useful thing a failing check can say. The tail is not pretty, but it always
        # contains whatever actually happened.
        echo "  No recognised failure line. The last 40 lines of $LOG were:"
        tail -40 "$LOG" | sed 's/^/  | /'
    fi
    echo "Smoke check FAILED; see $LOG"
    exit 1
fi
echo "Smoke check passed: the client runs, every module survives a world, and every mixin is applied."
