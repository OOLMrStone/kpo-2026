dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.1"))
    api("org.springframework.amqp:spring-rabbit")
    implementation("org.springframework:spring-jdbc")
    implementation("org.springframework:spring-web")
    implementation("tools.jackson.core:jackson-databind")
}
