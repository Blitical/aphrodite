package dev.blitical.aphrodite.reactive.time;

import java.time.Duration;
import org.jetbrains.annotations.NotNull;

/// A unit of time used by [RelativeTime] and [RelativeTimeFormat].
///
/// [RelativeUnit#MONTH] uses a fixed 30-day approximation and [RelativeUnit#YEAR] uses a fixed 365-day approximation
/// (so 360–364 days resolves as 12 months).
public enum RelativeUnit {

    SECOND(Duration.ofSeconds(1), "second", "seconds", "s"),
    MINUTE(Duration.ofMinutes(1), "minute", "minutes", "m"),
    HOUR(Duration.ofHours(1), "hour", "hours", "h"),
    DAY(Duration.ofDays(1), "day", "days", "d"),
    WEEK(Duration.ofDays(7), "week", "weeks", "w"),
    MONTH(Duration.ofDays(30), "month", "months", "mo"),
    YEAR(Duration.ofDays(365), "year", "years", "y");

    private final @NotNull Duration duration;
    private final long millis;
    private final @NotNull String singularEnglish;
    private final @NotNull String pluralEnglish;
    private final @NotNull String shortEnglish;

    RelativeUnit(@NotNull Duration duration, @NotNull String singularEnglish, @NotNull String pluralEnglish,
            @NotNull String shortEnglish) {
        this.duration = duration;
        this.millis = duration.toMillis();
        this.singularEnglish = singularEnglish;
        this.pluralEnglish = pluralEnglish;
        this.shortEnglish = shortEnglish;
    }

    public @NotNull Duration duration() {
        return duration;
    }

    public long millis() {
        return millis;
    }

    public @NotNull String singularEnglish() {
        return singularEnglish;
    }

    public @NotNull String pluralEnglish() {
        return pluralEnglish;
    }

    public @NotNull String shortEnglish() {
        return shortEnglish;
    }

    /// Long English unit label with singular/plural handling, e.g. `"1 second"` or `"5 seconds"`.
    public @NotNull String formatLongEnglish(long amount) {
        return amount + " " + (amount == 1 ? singularEnglish : pluralEnglish);
    }

    /// Short English unit label, e.g. `"1s"` or `"5m"`.
    public @NotNull String formatShortEnglish(long amount) {
        return amount + shortEnglish;
    }
}
