plugins { `java-library` }

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }

dependencies {
    implementation("com.fasterxml.jackson.core:jackson-annotations:2.21")
}
