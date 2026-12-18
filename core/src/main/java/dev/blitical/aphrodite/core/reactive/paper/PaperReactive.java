package dev.blitical.aphrodite.core.reactive.paper;

import dev.blitical.aphrodite.core.reactive.ReactiveScope;
import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Reactive;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The [Reactive] engine, backed by the Paper and Folia region schedulers.
public final class PaperReactive implements Reactive, AutoCloseable {

    private final @NotNull Plugin plugin;
    private final @NotNull GlobalDomain globalDomain;
    private final @NotNull Scope shared;
    private final @NotNull Map<UUID, EntityDomain> entityDomains = new ConcurrentHashMap<>();
    private final @NotNull Object creationLock = new Object();
    private volatile boolean closed;

    public PaperReactive(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.globalDomain = new GlobalDomain(plugin);
        this.shared = ReactiveScope.root(globalDomain);
    }

    @Override
    public @NotNull Domain globalDomain() {
        return globalDomain;
    }

    /// Registered as a root of the global domain, so shutting the domain down closes it.
    @Override
    public @NotNull Scope shared() {
        return shared;
    }

    @Override
    public @NotNull Domain domain(@NotNull Entity entity) {
        Objects.requireNonNull(entity, "entity");
        UUID id = entity.getUniqueId();
        EntityDomain cached = closed ? null : entityDomains.get(id);
        if (cached != null && isUsableFor(cached, entity)) {
            return cached;
        }

        EntityDomain created;
        synchronized (creationLock) {
            ensureOpen();
            EntityDomain existing = entityDomains.get(id);
            if (existing != null && isUsableFor(existing, entity)) {
                return existing;
            }
            created = new EntityDomain(plugin, entity, this::forget);
            entityDomains.put(id, created);
        }
        created.watch();
        return created;
    }

    /// A root created while [#close()] runs is **still disposed**.
    ///
    /// Either its domain already retired, which disposes it on registration, or retirement will.
    @Override
    public @NotNull Scope rootScope(@NotNull Domain domain) {
        synchronized (creationLock) {
            ensureOpen();
        }
        return ReactiveScope.root(ReactiveDomain.of(domain));
    }

    @Override
    public void flush(@NotNull Domain domain) {
        ReactiveDomain.of(domain).flush();
    }

    /// Shuts the engine down.
    ///
    /// - **Refuses** new domains and root scopes first.
    /// - Then retires every domain on its owning thread where possible (see [ReactiveDomain#shutdown()]).
    /// - While the host plugin disables, schedulers refuse its tasks, so domains owned by other threads are **disposed
    ///   directly on the calling thread** as a fallback.
    /// - **Known race:** that fallback can overlap a region thread still running one of those domains' tasks. This is
    ///   accepted at shutdown.
    @Override
    public void close() {
        List<EntityDomain> domains;
        synchronized (creationLock) {
            closed = true;
            domains = List.copyOf(entityDomains.values());
            entityDomains.clear();
        }
        globalDomain.shutdown();
        domains.forEach(ReactiveDomain::shutdown);
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Aphrodite is shutting down and no longer creates domains or scopes");
        }
    }

    private void forget(@NotNull EntityDomain domain) {
        entityDomains.remove(domain.entity().getUniqueId(), domain);
    }

    private static boolean isUsableFor(@NotNull EntityDomain domain, @NotNull Entity entity) {
        return domain.entity() == entity && !domain.isRetired();
    }
}
