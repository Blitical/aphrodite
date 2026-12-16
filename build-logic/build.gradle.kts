plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(pluginMarker(libs.plugins.shadow))
}

fun pluginMarker(plugin: Provider<PluginDependency>): Provider<String> =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }
