subprojects {
    apply(plugin = "java-library")

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion = JavaLanguageVersion.of(25)
    }

    dependencies {
        add("implementation", platform("org.springframework.boot:spring-boot-dependencies:4.1.1"))
    }
    tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
}

configure(subprojects.filter { it.name != "common" }) {
    apply(plugin = "org.springframework.boot")

    dependencies {
        add("implementation", project(":modules:homework-4:common"))
        add("implementation", "org.springframework.boot:spring-boot-starter-webmvc")
        add("implementation", "org.springframework.boot:spring-boot-starter-jdbc")
        add("implementation", "org.springframework.boot:spring-boot-starter-amqp")
        add("implementation", "org.springframework.boot:spring-boot-starter-flyway")
        add("implementation", "org.springframework.boot:spring-boot-starter-actuator")
        add("runtimeOnly", "org.flywaydb:flyway-database-postgresql")
        add("runtimeOnly", "org.postgresql:postgresql")
    }
    tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
        archiveFileName.set("service.jar")
    }
}
