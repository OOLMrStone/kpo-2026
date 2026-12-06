configure(subprojects.filter { it.name != "contract" }) {
    apply(plugin = "java")
    apply(plugin = "org.springframework.boot")

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion = JavaLanguageVersion.of(25)
    }

    dependencies {
        add("implementation", project(":modules:homework-3:contract"))
        add("implementation", platform("org.springframework.boot:spring-boot-dependencies:4.1.1"))
        add("implementation", "org.springframework.boot:spring-boot-starter-webmvc")
        add("testImplementation", "org.junit.jupiter:junit-jupiter")
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
    tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
        archiveFileName.set("service.jar")
    }
}
