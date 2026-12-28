package dev.blitical.aphrodite.reactive.time;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Declarative, immutable configuration for reactive relative time formatting and adaptive scheduling.
///
/// Implements [RelativeTimeResolver] directly, so you can pass a `RelativeTimeFormat` straight into
/// [dev.blitical.aphrodite.reactive.Scope#relativeTime(Instant, RelativeTimeResolver)].
///
/// ```java
/// // Built-in preset
/// Signal<String> ago = scope.relativeTime(createdAt, RelativeTimeFormat.shortEnglish());
///
/// // Customized countdown that stops at "Expired"
/// RelativeTimeFormat countdown = RelativeTimeFormat.longEnglish()
///         .clampToNow(true)
///         .justNowLabel("Expired");
/// Signal<String> expires = scope.relativeTime(expiresAt, countdown);
///
/// // Structured output for rich Adventure Components
/// RelativeTimeResolver<Component> colored = RelativeTimeFormat.longEnglish()
///         .format(rt -> Component.text(
///                 RelativeTimeFormat.longEnglish().format(rt),
///                 rt.isFuture() && rt.unit() == RelativeUnit.SECOND && rt.amount() <= 10
///                         ? NamedTextColor.RED
///                         : NamedTextColor.GRAY));
/// ```
public final class RelativeTimeFormat implements RelativeTimeResolver<String> {

    private static final RelativeUnit @NotNull [] ALL_UNITS = RelativeUnit.values();

    private static final @NotNull RelativeTimeFormat LONG_ENGLISH = new RelativeTimeFormat(
            ALL_UNITS,
            Duration.ZERO,
            Rounding.FLOOR,
            Rounding.CEIL,
            false,
            null,
            null,
            "just now",
            label -> label + " ago",
            label -> "in " + label,
            RelativeUnit::formatLongEnglish);

    private static final @NotNull RelativeTimeFormat SHORT_ENGLISH = new RelativeTimeFormat(
            ALL_UNITS,
            Duration.ZERO,
            Rounding.FLOOR,
            Rounding.CEIL,
            false,
            null,
            null,
            "now",
            label -> label + " ago",
            label -> "in " + label,
            RelativeUnit::formatShortEnglish);

    private static final @NotNull RelativeTimeFormat COMPACT = new RelativeTimeFormat(
            ALL_UNITS,
            Duration.ZERO,
            Rounding.FLOOR,
            Rounding.CEIL,
            false,
            null,
            null,
            "now",
            UnaryOperator.identity(),
            UnaryOperator.identity(),
            RelativeUnit::formatShortEnglish);

    private final RelativeUnit @NotNull [] units;
    private final @NotNull Duration justNowThreshold;
    private final @NotNull Rounding pastRounding;
    private final @NotNull Rounding futureRounding;
    private final boolean clampToNow;
    private final @Nullable Duration cutoffAge;
    private final @Nullable Function<? super Instant, String> cutoffFallback;
    private final @NotNull String justNowLabel;
    private final @NotNull UnaryOperator<String> pastTemplate;
    private final @NotNull UnaryOperator<String> futureTemplate;
    private final @NotNull BiFunction<RelativeUnit, Long, String> unitLabel;

    private RelativeTimeFormat(
            RelativeUnit @NotNull [] units,
            @NotNull Duration justNowThreshold,
            @NotNull Rounding pastRounding,
            @NotNull Rounding futureRounding,
            boolean clampToNow,
            @Nullable Duration cutoffAge,
            @Nullable Function<? super Instant, String> cutoffFallback,
            @NotNull String justNowLabel,
            @NotNull UnaryOperator<String> pastTemplate,
            @NotNull UnaryOperator<String> futureTemplate,
            @NotNull BiFunction<RelativeUnit, Long, String> unitLabel) {
        this.units = units;
        this.justNowThreshold = justNowThreshold;
        this.pastRounding = pastRounding;
        this.futureRounding = futureRounding;
        this.clampToNow = clampToNow;
        this.cutoffAge = cutoffAge;
        this.cutoffFallback = cutoffFallback;
        this.justNowLabel = justNowLabel;
        this.pastTemplate = pastTemplate;
        this.futureTemplate = futureTemplate;
        this.unitLabel = unitLabel;
    }

    /// Long English format: `"just now"`, `"1 second ago"`, `"5 seconds ago"`, `"in 5 seconds"`, `"2 minutes ago"`.
    public static @NotNull RelativeTimeFormat longEnglish() {
        return LONG_ENGLISH;
    }

    /// Short English format: `"now"`, `"1s ago"`, `"5s ago"`, `"in 5s"`, `"2m ago"`.
    public static @NotNull RelativeTimeFormat shortEnglish() {
        return SHORT_ENGLISH;
    }

    /// Compact unit-only format: `"now"`, `"1s"`, `"5s"`, `"2m"`.
    public static @NotNull RelativeTimeFormat compact() {
        return COMPACT;
    }

    /// Restricts which [RelativeUnit]s are used. At least one unit must be provided.
    ///
    /// For example, omitting [RelativeUnit#SECOND] prevents per-second updates and ticks by minutes instead.
    public @NotNull RelativeTimeFormat units(@NotNull RelativeUnit first, @NotNull RelativeUnit @NotNull ... rest) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(rest, "rest");
        EnumSet<RelativeUnit> set = EnumSet.of(first);
        for (RelativeUnit unit : rest) {
            set.add(Objects.requireNonNull(unit, "unit"));
        }
        return units(set);
    }

    /// Restricts which [RelativeUnit]s are used. Must be non-empty.
    public @NotNull RelativeTimeFormat units(@NotNull Set<RelativeUnit> enabled) {
        Objects.requireNonNull(enabled, "enabled");
        if (enabled.isEmpty()) {
            throw new IllegalArgumentException("At least one RelativeUnit must be enabled");
        }
        EnumSet<RelativeUnit> sorted = EnumSet.copyOf(enabled);
        return new RelativeTimeFormat(
                sorted.toArray(RelativeUnit[]::new),
                justNowThreshold, pastRounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// Any difference strictly smaller than `threshold` resolves as [RelativeTime.Direction#NOW].
    ///
    /// Defaults to [Duration#ZERO], where past differences below the smallest unit still resolve as `NOW` under
    /// [Rounding#FLOOR], while future countdowns show `"in 1 second"` right down to zero.
    public @NotNull RelativeTimeFormat justNowThreshold(@NotNull Duration threshold) {
        Objects.requireNonNull(threshold, "threshold");
        if (threshold.isNegative()) {
            throw new IllegalArgumentException("justNowThreshold can't be negative, got " + threshold);
        }
        return new RelativeTimeFormat(
                units, threshold, pastRounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// Rounding mode for targets in the past. Defaults to [Rounding#FLOOR].
    public @NotNull RelativeTimeFormat pastRounding(@NotNull Rounding rounding) {
        Objects.requireNonNull(rounding, "rounding");
        return new RelativeTimeFormat(
                units, justNowThreshold, rounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// Rounding mode for targets in the future. Defaults to [Rounding#CEIL].
    public @NotNull RelativeTimeFormat futureRounding(@NotNull Rounding rounding) {
        Objects.requireNonNull(rounding, "rounding");
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, rounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// When `true`, targets at or in the past resolve as [RelativeTime.Direction#NOW] and **stop scheduling timers**.
    ///
    /// Ideal for countdowns that should freeze on `"Expired"` or `"Ready"` once they reach zero.
    public @NotNull RelativeTimeFormat clampToNow(boolean clamp) {
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clamp,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// Beyond `maxAge` from now, switches to `fallback` (for example a formatted date) when resolving strings via
    /// [#resolve(Instant, Instant)].
    ///
    /// - Past targets beyond `maxAge` return a terminal [Scheduled] result so no further timers are scheduled (unless
    ///   [#clampToNow(boolean)] is enabled, in which case clamping to `NOW` takes precedence for past targets).
    /// - Does not apply to [#structured()] or [#format(Function)]; use [#map(Function)] on this format if you want
    ///   cutoff behavior with another output type.
    public @NotNull RelativeTimeFormat cutoff(@NotNull Duration maxAge,
            @NotNull Function<? super Instant, String> fallback) {
        Objects.requireNonNull(maxAge, "maxAge");
        Objects.requireNonNull(fallback, "fallback");
        if (maxAge.isNegative() || maxAge.isZero()) {
            throw new IllegalArgumentException("cutoff maxAge must be positive, got " + maxAge);
        }
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clampToNow,
                maxAge, fallback, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// Removes any configured [#cutoff(Duration, Function)].
    public @NotNull RelativeTimeFormat withoutCutoff() {
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clampToNow,
                null, null, justNowLabel, pastTemplate, futureTemplate, unitLabel);
    }

    /// Label used when the direction is [RelativeTime.Direction#NOW].
    public @NotNull RelativeTimeFormat justNowLabel(@NotNull String label) {
        Objects.requireNonNull(label, "label");
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, label, pastTemplate, futureTemplate, unitLabel);
    }

    /// Wraps a formatted unit label for past timestamps, e.g. `label -> label + " ago"`.
    public @NotNull RelativeTimeFormat pastTemplate(@NotNull UnaryOperator<String> template) {
        Objects.requireNonNull(template, "template");
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, template, futureTemplate, unitLabel);
    }

    /// Wraps a formatted unit label for future timestamps, e.g. `label -> "in " + label`.
    public @NotNull RelativeTimeFormat futureTemplate(@NotNull UnaryOperator<String> template) {
        Objects.requireNonNull(template, "template");
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, template, unitLabel);
    }

    /// Formats a `(unit, amount)` pair, e.g. `(SECOND, 1) -> "1 second"` or a localized equivalent.
    public @NotNull RelativeTimeFormat unitLabel(@NotNull BiFunction<RelativeUnit, Long, String> formatter) {
        Objects.requireNonNull(formatter, "formatter");
        return new RelativeTimeFormat(
                units, justNowThreshold, pastRounding, futureRounding, clampToNow,
                cutoffAge, cutoffFallback, justNowLabel, pastTemplate, futureTemplate, formatter);
    }

    /// Formats a structured [RelativeTime] snapshot using this format's labels and templates.
    public @NotNull String format(@NotNull RelativeTime relativeTime) {
        Objects.requireNonNull(relativeTime, "relativeTime");
        return switch (relativeTime.direction()) {
            case NOW -> justNowLabel;
            case PAST -> Objects.requireNonNull(
                    pastTemplate.apply(Objects.requireNonNull(
                            unitLabel.apply(relativeTime.unit(), relativeTime.amount()), "unitLabel")),
                    "pastTemplate");
            case FUTURE -> Objects.requireNonNull(
                    futureTemplate.apply(Objects.requireNonNull(
                            unitLabel.apply(relativeTime.unit(), relativeTime.amount()), "unitLabel")),
                    "futureTemplate");
        };
    }

    /// A [RelativeTimeResolver] that produces structured [RelativeTime] snapshots using this format's units,
    /// thresholds, rounding, and clamping rules. Does not apply [#cutoff(Duration, Function)].
    public @NotNull RelativeTimeResolver<RelativeTime> structured() {
        return this::resolveStructured;
    }

    /// A [RelativeTimeResolver] that renders structured [RelativeTime] snapshots with `renderer` (for example into
    /// Adventure `Component`s), keeping this format's bucketing and adaptive scheduling. Does not apply
    /// [#cutoff(Duration, Function)].
    public <R> @NotNull RelativeTimeResolver<R> format(@NotNull Function<? super RelativeTime, ? extends R> renderer) {
        Objects.requireNonNull(renderer, "renderer");
        return (now, target) -> resolveStructured(now, target).map(renderer);
    }

    @Override
    public @NotNull Scheduled<String> resolve(@NotNull Instant now, @NotNull Instant target) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(target, "target");

        if (clampToNow && !target.isAfter(now)) {
            return Scheduled.terminal(justNowLabel);
        }

        if (cutoffAge != null && cutoffFallback != null) {
            Duration signed = Duration.between(now, target);
            Duration abs = signed.abs();
            if (abs.compareTo(cutoffAge) >= 0) {
                String fallbackValue = Objects.requireNonNull(cutoffFallback.apply(target), "cutoffFallback");
                if (signed.isNegative() || signed.isZero()) {
                    return Scheduled.terminal(fallbackValue);
                }
                Duration untilRelative = abs.minus(cutoffAge);
                Duration delay = untilRelative.isZero() ? Duration.ofMillis(1) : untilRelative;
                return Scheduled.of(fallbackValue, delay);
            }
        }

        Scheduled<RelativeTime> structured = resolveStructured(now, target);
        String rendered = format(structured.value());
        Duration next = structured.nextUpdateIn();
        if (next == null) {
            return Scheduled.terminal(rendered);
        }
        if (cutoffAge != null && cutoffFallback != null && !clampToNow) {
            // Cap wake-up to the cutoff instant (target + cutoffAge), even when `now` is just before `target`
            // and a NOW sleep would otherwise span past the cutoff.
            Duration untilCutoff = Duration.between(now, target).plus(cutoffAge);
            if (!untilCutoff.isNegative() && untilCutoff.compareTo(next) < 0) {
                next = untilCutoff.isZero() ? Duration.ofMillis(1) : untilCutoff;
            }
        }
        return Scheduled.of(rendered, next);
    }

    private @NotNull Scheduled<RelativeTime> resolveStructured(@NotNull Instant now, @NotNull Instant target) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(target, "target");

        long diffMillis = toMillisSaturated(Duration.between(now, target));
        long justNowMillis = toMillisSaturated(justNowThreshold);
        RelativeUnit smallest = units[0];

        if (diffMillis <= 0) {
            long elapsed = diffMillis == Long.MIN_VALUE ? Long.MAX_VALUE : -diffMillis;
            if (clampToNow) {
                return Scheduled.terminal(new RelativeTime(0, smallest, RelativeTime.Direction.NOW));
            }
            return resolvePast(elapsed, justNowMillis);
        }

        if (diffMillis < justNowMillis) {
            if (clampToNow) {
                return Scheduled.of(
                        new RelativeTime(0, smallest, RelativeTime.Direction.NOW),
                        Duration.ofMillis(Math.max(1L, diffMillis)));
            }
            long pastTrigger = pastStartMillis(justNowMillis);
            long waitMillis = safeAdd(diffMillis, pastTrigger);
            return Scheduled.of(
                    new RelativeTime(0, smallest, RelativeTime.Direction.NOW),
                    Duration.ofMillis(Math.max(1L, waitMillis)));
        }

        return resolveFuture(diffMillis, justNowMillis);
    }

    private @NotNull Scheduled<RelativeTime> resolvePast(long elapsedMillis, long justNowMillis) {
        RelativeUnit smallest = units[0];
        long pastStart = pastStartMillis(justNowMillis);
        if (elapsedMillis == 0 || elapsedMillis < pastStart) {
            long waitMillis = Math.max(1L, pastStart - elapsedMillis);
            return Scheduled.of(
                    new RelativeTime(0, smallest, RelativeTime.Direction.NOW),
                    Duration.ofMillis(waitMillis));
        }

        if (pastRounding == Rounding.FLOOR) {
            int unitIndex = largestUnitAtMost(elapsedMillis);
            RelativeUnit unit = units[unitIndex];
            long unitMillis = unit.millis();
            long amount = elapsedMillis / unitMillis;
            long nextUnitStep = safeMultiply(amount + 1, unitMillis);
            long nextBoundary = unitIndex + 1 < units.length
                    ? Math.min(nextUnitStep, units[unitIndex + 1].millis())
                    : nextUnitStep;
            long waitMillis = Math.max(1L, nextBoundary - elapsedMillis);
            return Scheduled.of(
                    new RelativeTime(amount, unit, RelativeTime.Direction.PAST),
                    Duration.ofMillis(waitMillis));
        }

        // Past with CEIL
        int unitIndex = largestUnitAtMost(elapsedMillis);
        RelativeUnit unit = units[unitIndex];
        long unitMillis = unit.millis();
        long amount = ceilDiv(elapsedMillis, unitMillis);
        if (unitIndex + 1 < units.length && safeMultiply(amount, unitMillis) >= units[unitIndex + 1].millis()) {
            unitIndex++;
            unit = units[unitIndex];
            unitMillis = unit.millis();
            amount = 1;
        }
        long thresholdMillis = safeMultiply(amount, unitMillis);
        long nextBoundary = safeAdd(thresholdMillis, 1L);
        long waitMillis = Math.max(1L, nextBoundary - elapsedMillis);
        return Scheduled.of(
                new RelativeTime(amount, unit, RelativeTime.Direction.PAST),
                Duration.ofMillis(waitMillis));
    }

    private @NotNull Scheduled<RelativeTime> resolveFuture(long remainingMillis, long justNowMillis) {
        RelativeUnit smallest = units[0];

        if (futureRounding == Rounding.CEIL) {
            int unitIndex = largestUnitAtMost(remainingMillis);
            RelativeUnit unit = units[unitIndex];
            long unitMillis = unit.millis();
            long amount = ceilDiv(remainingMillis, unitMillis);
            if (unitIndex + 1 < units.length && safeMultiply(amount, unitMillis) >= units[unitIndex + 1].millis()) {
                unitIndex++;
                unit = units[unitIndex];
                unitMillis = unit.millis();
                amount = 1;
            }

            long dropThreshold;
            if (amount > 1) {
                dropThreshold = safeMultiply(amount - 1, unitMillis);
            } else if (unitIndex > 0) {
                long smallerMillis = units[unitIndex - 1].millis();
                dropThreshold = ((unitMillis - 1) / smallerMillis) * smallerMillis;
            } else {
                dropThreshold = 0L;
            }

            if (justNowMillis > dropThreshold) {
                // Value flips to NOW as soon as remaining < justNowMillis.
                long waitMillis = remainingMillis > justNowMillis
                        ? remainingMillis - justNowMillis + 1L
                        : 1L;
                return Scheduled.of(
                        new RelativeTime(amount, unit, RelativeTime.Direction.FUTURE),
                        Duration.ofMillis(Math.max(1L, waitMillis)));
            }

            long waitMillis = Math.max(1L, remainingMillis - dropThreshold);
            return Scheduled.of(
                    new RelativeTime(amount, unit, RelativeTime.Direction.FUTURE),
                    Duration.ofMillis(waitMillis));
        }

        // Future with FLOOR
        if (remainingMillis < smallest.millis()) {
            if (clampToNow) {
                return Scheduled.of(
                        new RelativeTime(0, smallest, RelativeTime.Direction.NOW),
                        Duration.ofMillis(Math.max(1L, remainingMillis)));
            }
            long pastStart = pastStartMillis(justNowMillis);
            long waitMillis = safeAdd(remainingMillis, pastStart);
            return Scheduled.of(
                    new RelativeTime(0, smallest, RelativeTime.Direction.NOW),
                    Duration.ofMillis(Math.max(1L, waitMillis)));
        }

        int unitIndex = largestUnitAtMost(remainingMillis);
        RelativeUnit unit = units[unitIndex];
        long unitMillis = unit.millis();
        long amount = remainingMillis / unitMillis;
        long lowerBoundary = Math.max(justNowMillis, safeMultiply(amount, unitMillis));
        // Under FLOOR, the value drops to (amount - 1) as soon as remaining < lowerBoundary.
        long waitMillis = remainingMillis > lowerBoundary ? remainingMillis - lowerBoundary + 1L : 1L;
        return Scheduled.of(
                new RelativeTime(amount, unit, RelativeTime.Direction.FUTURE),
                Duration.ofMillis(Math.max(1L, waitMillis)));
    }

    private long pastStartMillis(long justNowMillis) {
        if (pastRounding == Rounding.FLOOR) {
            return Math.max(justNowMillis, units[0].millis());
        }
        return justNowMillis;
    }

    private int largestUnitAtMost(long millis) {
        for (int index = units.length - 1; index > 0; index--) {
            if (millis >= units[index].millis()) {
                return index;
            }
        }
        return 0;
    }

    private static long toMillisSaturated(@NotNull Duration duration) {
        long seconds = duration.getSeconds();
        if (seconds >= Long.MAX_VALUE / 1_000L) {
            return Long.MAX_VALUE;
        }
        if (seconds <= Long.MIN_VALUE / 1_000L) {
            return Long.MIN_VALUE;
        }
        return duration.toMillis();
    }

    private static long ceilDiv(long value, long divisor) {
        long quotient = value / divisor;
        return value % divisor == 0 ? quotient : quotient + 1;
    }

    private static long safeAdd(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }

    private static long safeMultiply(long a, long b) {
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }

    /// How fractional units are rounded when bucketing a duration into a [RelativeUnit].
    public enum Rounding {
        /// Rounds down toward zero (e.g. `59.9s` → `59s`).
        FLOOR,
        /// Rounds up away from zero (e.g. `4.1s` → `5s`).
        CEIL
    }

    @Override
    public String toString() {
        return "RelativeTimeFormat[units=" + Arrays.toString(units)
                + ", justNowThreshold=" + justNowThreshold
                + ", pastRounding=" + pastRounding
                + ", futureRounding=" + futureRounding
                + ", clampToNow=" + clampToNow + "]";
    }
}
