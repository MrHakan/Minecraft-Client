package me.mrhakan.agalarhack.services;

import me.mrhakan.agalarhack.services.GitHubUpdateChecker.Standing;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitHubUpdateCheckerTest {
    private static final String INSTALLED = "0123456789abcdef0123456789abcdef01234567";
    private static final String LATEST = "89abcdef0123456789abcdef0123456789abcdef";

    @Test
    void parsesVersionAndFullCommitFromStableReleaseName() {
        var release = GitHubUpdateChecker.parseLatestRelease("""
                {"name":"Agalar Hack v26.2.5+89abcdef0123456789abcdef0123456789abcdef"}
                """);

        assertNotNull(release);
        assertEquals("26.2.5", release.version());
        assertEquals(LATEST, release.commit());
    }

    @Test
    void keepsTheTwoDigitUpdateOfA2xyyReleaseName() {
        // The notification prints this string, so "2.0.01" must not come back as "2.0.1".
        var release = GitHubUpdateChecker.parseLatestRelease("""
                {"name":"Agalar Hack v2.0.01+89abcdef0123456789abcdef0123456789abcdef"}
                """);

        assertNotNull(release);
        assertEquals("2.0.01", release.version());
        assertEquals(LATEST, release.commit());
    }

    @Test
    void readsTheMinecraftVersionFromTheNotes() {
        var release = GitHubUpdateChecker.parseLatestRelease("""
                {"name":"Agalar Hack v2.1.00+89abcdef0123456789abcdef0123456789abcdef",
                 "body":"**Minecraft 26.4.1** with Fabric Loader 0.20.1\\n\\n### Changed\\n- Not Minecraft 1.12.2"}
                """);

        assertEquals(new GitHubUpdateChecker.Release("2.1.00", LATEST, "26.4.1"), release);
    }

    @Test
    void ordersVersionsAsNumbers() {
        for (String[] pair : new String[][] {{"2.0.09", "2.0.10"}, {"2.0.13", "2.1.00"}, {"2.9.99", "2.10.00"}}) {
            assertEquals(Standing.NEWER, GitHubUpdateChecker.compare(pair[0], INSTALLED, release(pair[1], LATEST)), pair[1]);
            assertEquals(Standing.OLDER, GitHubUpdateChecker.compare(pair[1], INSTALLED, release(pair[0], LATEST)), pair[0]);
        }
        assertEquals(Standing.SAME, GitHubUpdateChecker.compare("2.1.00", INSTALLED, release("2.1.00", INSTALLED)));
        assertEquals(Standing.OTHER_BUILD, GitHubUpdateChecker.compare("2.1.00", INSTALLED, release("2.1.00", LATEST)));
        // Without both commits there is no telling two builds apart, so nothing is claimed.
        assertEquals(Standing.SAME, GitHubUpdateChecker.compare("2.1.00", "unknown", release("2.1.00", LATEST)));
        assertEquals(Standing.SAME, GitHubUpdateChecker.compare("2.1.00", INSTALLED, release("2.1.00", "")));
        assertEquals(Standing.UNKNOWN, GitHubUpdateChecker.compare("dev", INSTALLED, release("2.1.00", LATEST)));
        assertEquals(Standing.UNKNOWN, GitHubUpdateChecker.compare("2.1.00", INSTALLED, null));
    }

    @Test
    void interruptsOnlyWhenThereIsSomethingToDo() {
        assertEquals("Agalar Hack 2.1.01 is out; you have 2.1.00",
                GitHubUpdateChecker.message("2.1.00", INSTALLED, "26.4.1", new GitHubUpdateChecker.Release("2.1.01", LATEST, "26.4.1")));
        assertEquals("Agalar Hack 2.2.00 is out; you have 2.1.00. It needs Minecraft 26.5",
                GitHubUpdateChecker.message("2.1.00", INSTALLED, "26.4.1", new GitHubUpdateChecker.Release("2.2.00", LATEST, "26.5")));
        assertEquals("Agalar Hack 2.1.01 is out; you have 2.1.00",
                GitHubUpdateChecker.message("2.1.00", INSTALLED, "26.4.1", release("2.1.01", LATEST)));
        // A build made after the last release is ahead of it, not out of date.
        assertNull(GitHubUpdateChecker.message("2.1.01", INSTALLED, "26.4.1", release("2.1.00", LATEST)));
        assertNull(GitHubUpdateChecker.message("2.1.00", INSTALLED, "26.4.1", release("2.1.00", INSTALLED)));
        assertNull(GitHubUpdateChecker.message("2.1.00", INSTALLED, "26.4.1", null));
    }

    private static GitHubUpdateChecker.Release release(String version, String commit) {
        return new GitHubUpdateChecker.Release(version, commit, "");
    }

    @Test
    void respectsUserAndRuntimeUpdateCheckOptOuts() {
        assertFalse(GitHubUpdateChecker.shouldSkipCheck(true, false, false));
        assertTrue(GitHubUpdateChecker.shouldSkipCheck(false, false, false));
        assertTrue(GitHubUpdateChecker.shouldSkipCheck(true, true, false));
        assertTrue(GitHubUpdateChecker.shouldSkipCheck(true, false, true));
    }

    @Test
    void ignoresReleasesItCannotRead() {
        for (String raw : new String[] {null, "", "not-json", "[]", "{\"tag_name\":\"2.1.00\"}", "{\"name\":7}", "{\"name\":\"Nightly\"}"}) {
            assertNull(GitHubUpdateChecker.parseLatestRelease(raw), String.valueOf(raw));
        }
        assertEquals("", GitHubUpdateChecker.parseLatestRelease("{\"name\":\"Agalar Hack v2.1.00\"}").commit());
    }
}
