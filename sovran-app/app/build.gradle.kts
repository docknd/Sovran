plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose"); id("com.google.devtools.ksp") }
android {
 namespace="com.docknd.sovran"; compileSdk=36
 defaultConfig { applicationId="com.docknd.sovran"; minSdk=26; targetSdk=36; versionCode=5; versionName="0.3.1"
   ndk { abiFilters += "arm64-v8a" } }
 buildTypes { release { isMinifyEnabled=false } }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" }
 buildFeatures { compose=true }
 lint { abortOnError=false; checkReleaseBuilds=false }
 packaging { jniLibs { useLegacyPackaging=false } }
}
dependencies {
 val bom=platform("androidx.compose:compose-bom:2024.12.01")
 implementation(bom); implementation("androidx.compose.ui:ui"); implementation("androidx.compose.material3:material3")
 implementation("androidx.activity:activity-compose:1.9.3"); implementation("androidx.core:core-ktx:1.15.0")
 implementation("androidx.room:room-runtime:2.8.4"); implementation("androidx.room:room-ktx:2.8.4")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
 implementation("com.llamatik:library:1.10.1")
 implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
 ksp("androidx.room:room-compiler:2.8.4")
 testImplementation("junit:junit:4.13.2")
}
