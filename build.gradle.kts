import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
}

// Upstream MediaServiceCore currently declares API 37 in SharedModules/constants.gradle.
// Android SDK Manager on the hosted runner does not publish platform 37 yet, so keep
// the build on the available API 36 platform while preserving the pinned service sources.
subprojects {
    configurations.configureEach {
        // Upstream's latest core-ktx 1.19.0 metadata requires API 37, not yet
        // installable from the hosted SDK repository. 1.17.0 is API-36 compatible.
        resolutionStrategy.force(
            "androidx.core:core:1.17.0",
            "androidx.core:core-ktx:1.17.0"
        )
    }
    afterEvaluate {
        extensions.findByType(LibraryExtension::class.java)?.apply {
            compileSdk = 36
        }
        extensions.findByType(ApplicationExtension::class.java)?.apply {
            compileSdk = 36
        }
    }
}
