package dev.blitical.aphrodite.testkit.registry;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedCollection;
import java.util.SequencedMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

public final class ScenarioRegistry {

    private final @NotNull SequencedMap<String, RegisteredScenario> scenariosById;

    public ScenarioRegistry(@NotNull List<RegisteredScenario> scenarios) {
        SequencedMap<String, RegisteredScenario> orderedScenarios = scenarios.stream()
                .sorted(Comparator.comparing(RegisteredScenario::source).thenComparing(RegisteredScenario::id))
                .collect(Collectors.toMap(RegisteredScenario::id, Function.identity(), (first, duplicate) -> {
                    throw new IllegalArgumentException("Duplicate scenario id '" + first.id() + "': "
                            + first.scenario().getClass().getName() + " and "
                            + duplicate.scenario().getClass().getName());
                }, LinkedHashMap::new));
        this.scenariosById = Collections.unmodifiableSequencedMap(orderedScenarios);
    }

    public @NotNull SequencedCollection<RegisteredScenario> all() {
        return scenariosById.sequencedValues();
    }

    public @NotNull Optional<RegisteredScenario> find(@NotNull String id) {
        return Optional.ofNullable(scenariosById.get(id));
    }

    public int size() {
        return scenariosById.size();
    }
}
