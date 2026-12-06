<p align="right">Слобожанов Василий, БПИ255</p>

# КПО 2026

Учебный репозиторий курса "Конструирование программного обеспечения".

## Домашнее задание 1. ВышКат

[Решение, запуск и архитектура](modules/homework-1/README.md).

Из корня репозитория, с установленной JDK 25:

```bash
./gradlew :modules:homework-1:run --args="--demo" --console=plain
./gradlew check --console=plain
```

Решение находится в `modules/homework-1`. Практики 1 и 2 сохранены в своих модулях.

## Домашнее задание 2. ПОС

[Решение, запуск и архитектура](modules/homework-2/README.md).

```bash
./gradlew :modules:homework-2:installDist --console=plain
modules/homework-2/build/install/homework-2/bin/homework-2
```

## Домашнее задание 3. ВышBuild

[Запуск, API и архитектура](modules/homework-3/README.md).

```bash
docker compose -f modules/homework-3/docker-compose.yml up --build --wait
```
