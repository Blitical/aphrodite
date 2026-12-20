# Aphrodite

| Module                     | Purpose                                                                  |
|----------------------------|--------------------------------------------------------------------------|
| `api`                      | Public API. Compile against this.                                        |
| `core`                     | Implementation. Shade this to run Aphrodite inside your own plugin.      |
| `kotlin`                   | Kotlin DSL over the API: screens, items, signals and ticks.              |
| `kotlin-coroutines`        | Coroutines on screen threads, suspend resources and awaits.              |
| `plugin`                   | The standalone Aphrodite plugin (API + core shaded in).                  |
| `testkit`                  | In-game testing plugin (`/testkit`) and the Paper test server.           |

Versions: project/platform in `gradle.properties`, dependencies and plugins in `gradle/libs.versions.toml`.

## Commands

```
./gradlew build                        # build everything; plugin jars land in */build/libs
./gradlew test                         # JUnit tests (src/test/java in each module)
./gradlew :testkit:runServer           # Paper test server with Aphrodite and the TestKit
./gradlew :testkit:runFolia            # the same on Folia, in testkit/run-folia
./gradlew publishToMavenLocal          # publish api, core and the Kotlin modules to ~/.m2
```

IntelliJ run configurations for building and both test servers are in `.run/`.

## Using Aphrodite from another plugin

**Installed** (Aphrodite plugin on the server):

```kotlin
compileOnly("dev.blitical:aphrodite-api:1.0.0")
```

```yaml
depend: [ Aphrodite ]
```

**Shaded** (no Aphrodite plugin needed):

```kotlin
implementation("dev.blitical:aphrodite-core:1.0.0")

tasks.shadowJar {
    relocate("dev.blitical.aphrodite", "your.plugin.libs.aphrodite")
}
```

```java
private AphroditeRuntime runtime;

public void onEnable() { runtime = AphroditeRuntime.start(this); }
public void onDisable() { runtime.close(); }
```

Either way, access it with `AphroditeProvider.get()` or Bukkit's `ServicesManager`.

## Testing

- **Unit tests:** JUnit, in each module's `src/test/java`. Keep GUI logic (layout, pagination, state, click routing)
  free of Bukkit types so it can be tested without a server.
- **In-game:** start the test server (or the Folia one), run `op <name>` in its console once, then use `/testkit` to list the scenarios
  or `/testkit <id>` to run one.

Add your own scenarios to `testkit/src/main/java/dev/blitical/aphrodite/testkit/local/` (gitignored, so they stay
yours): implement `Scenario`, annotate it with `@ScenarioInfo(id = "my-gui")`, and restart the server. Shared
scenarios belong in the `defaults` package next to it.
