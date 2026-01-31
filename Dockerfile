# Сборка
FROM gradle:7.6-jdk17 AS build
WORKDIR /workspace
COPY ./foreign-agents-observer/ .
RUN gradle build -x test

# Запуск с поддержкой Selenium
FROM eclipse-temurin:17-jre-alpine

# Устанавливаем необходимые пакеты для Chrome/Selenium
RUN apk add --no-cache \
    chromium \
    chromium-chromedriver \
    nss \
    freetype \
    freetype-dev \
    harfbuzz \
    ca-certificates \
    ttf-freefont \
    wget \
    curl \
    bash

# Создаем симлинки для совместимости
RUN ln -s /usr/bin/chromium-browser /usr/bin/google-chrome \
    && echo "CHROMIUM_FLAGS=\"--no-sandbox --disable-dev-shm-usage --disable-gpu --headless --remote-debugging-port=9222\"" >> /etc/environment

# Устанавливаем переменные окружения
ENV CHROME_BIN=/usr/bin/chromium-browser
ENV CHROMEDRIVER_PATH=/usr/bin/chromedriver
ENV LANG=C.UTF-8

# Создаем пользователя для запуска приложения (опционально, но рекомендуется)
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Устанавливаем рабочую директорию
WORKDIR /app

# Копируем собранный JAR
COPY --from=build --chown=spring:spring /workspace/build/libs/*.jar app.jar

# Открываем порт
EXPOSE 8080

# Запускаем приложение
ENTRYPOINT ["java", "-jar", "app.jar"]