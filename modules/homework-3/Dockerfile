FROM amazoncorretto:25-alpine AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle/ gradle/
COPY modules/homework-3/ modules/homework-3/
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    mkdir -p modules/practise-1 modules/practise-2 modules/homework-1 modules/homework-2 \
    && ./gradlew --no-daemon :modules:homework-3:gateway:bootJar \
       :modules:homework-3:store:bootJar :modules:homework-3:analyze:bootJar

FROM amazoncorretto:25-alpine
ARG SERVICE
WORKDIR /app
RUN mkdir /data && chown 10001:10001 /data
COPY --from=build /src/modules/homework-3/${SERVICE}/build/libs/service.jar /app/service.jar
USER 10001:10001
ENV DATA_DIR=/data BIND_ADDRESS=0.0.0.0
ENTRYPOINT ["java", "-jar", "/app/service.jar"]
