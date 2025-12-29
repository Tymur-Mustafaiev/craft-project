# Используем официальный образ OpenJDK 21 (на базе Debian)
#FROM openjdk:21-jdk-slim AS builder
FROM eclipse-temurin:21-jre-jammy AS builder
# Устанавливаем системные шрифты и fontconfig для корректной генерации PDF
RUN apt-get update && \
    apt-get install -y --no-install-recommends \
        fontconfig \
        fonts-dejavu-core && \
    fc-cache -fv && \
    rm -rf /var/lib/apt/lists/*

# Устанавливаем рабочую директорию
WORKDIR /app

# Копируем JAR-файл в контейнер
COPY build/libs/formatting-service-0.0.1.jar app.jar

# Указываем команду запуска
ENTRYPOINT ["java", "-jar", "app.jar"]
