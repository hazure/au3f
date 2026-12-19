buildscript {
    dependencies { classpath(libs.kotlin.plugin) }
}
plugins {
    alias(libs.plugins.application) apply false
    alias(libs.plugins.compose) apply false
}
