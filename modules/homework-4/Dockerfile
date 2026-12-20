FROM amazoncorretto:25-alpine AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle/ gradle/
WORKDIR /src/modules/homework-4
COPY modules/homework-4/build.gradle.kts ./
COPY modules/homework-4/common/build.gradle.kts common/
COPY modules/homework-4/common/src/ common/src/
COPY modules/homework-4/orders/src/ orders/src/
COPY modules/homework-4/payments/src/ payments/src/
WORKDIR /src
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    mkdir -p modules/practise-1 modules/practise-2 modules/homework-1 modules/homework-2 \
    && ./gradlew --no-daemon :modules:homework-4:orders:bootJar :modules:homework-4:payments:bootJar

FROM amazoncorretto:25-alpine
ARG SERVICE
WORKDIR /app
COPY --from=build /src/modules/homework-4/${SERVICE}/build/libs/service.jar /app/service.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/service.jar"]
