package rtx.kimiko.utils.crash;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Privacy-build stub: crash telemetry reporting is intentionally disabled.
 */
public final class CrashReporter {
    @NotNull
    public static final CrashReporter INSTANCE = new CrashReporter();

    private CrashReporter() {
    }

    public static void report(@Nullable String title, @Nullable Throwable throwable) {
    }
}
