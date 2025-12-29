#!/bin/bash
set -e

# ==== Конфигурация ====
DOCKER_USER="tymurmustafaiev"
VERSION="latest"

# ==== Сервисы, которые нужно собрать и запушить (микросервисы Spring Boot) ====
SERVICES=(
    "subscription-service"
    "api-gateway"
    "auth-service"
    "chatgpt-service"
    "content-generation-orchestrator"
    "document-orchestrator"
    "eureka-server"
    "formatting-service"
    "gemini-service"
    "storage-service"
    "notification-service"
)

echo "Building and pushing services for DockerHub user: $DOCKER_USER"
echo "Services to process: ${SERVICES[@]}"
echo "--------------------------------"

for SERVICE in "${SERVICES[@]}"; do
  echo "================================"
  echo "Building service: $SERVICE"
  echo "================================"

  # Проверка существования папки сервиса
  if [ ! -d "$SERVICE" ]; then
    echo "ERROR: Directory '$SERVICE' not found. Skipping."
    continue
  fi

  # 1. Сборка JAR (выполняется из корня проекта)
  # ./gradlew :[имя_подпроекта]:build -x test
  ./gradlew :"$SERVICE":build -x test

  # 2. Сборка Docker-образа
  # Используем контекст ('.') и указываем Dockerfile, который находится в папке сервиса
  docker build -t "$DOCKER_USER/$SERVICE:$VERSION" "$SERVICE"

  # 3. Пушим в DockerHub
  echo "Pushing $DOCKER_USER/$SERVICE:$VERSION..."
  docker push "$DOCKER_USER/$SERVICE:$VERSION"

done

echo "================================"
echo "✅ All required services built and pushed!"
echo "================================"