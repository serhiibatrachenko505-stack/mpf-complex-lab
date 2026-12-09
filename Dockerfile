# ====== build stage: збірка JAR веб-модуля ======
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

# спочатку лише pom.xml — шар із залежностями кешується, поки pom-и не змінюються
COPY pom.xml .
COPY core/pom.xml core/pom.xml
COPY persistence/pom.xml persistence/pom.xml
COPY web/pom.xml web/pom.xml
# "|| true": go-offline не може завантажити власні модулі core/persistence (їх ще немає в репозиторії),
# але сторонні залежності встигає скачати в кеш
RUN mvn -B -q dependency:go-offline || true

# вихідний код усіх трьох модулів
COPY core core
COPY persistence persistence
COPY web web
# тести вже пройшли в GitHub Actions, тут лише пакування web + core + persistence
RUN mvn -pl web -am -B package -DskipTests

# ====== runtime stage: лише JRE і готовий JAR ======
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/web/target/web-*.jar app.jar
EXPOSE 8080
# обмеження пам'яті JVM під безкоштовний інстанс Render (512 MB)
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
