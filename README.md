# Комплексна лабораторна робота. Розгортання багатомодульного Spring Boot-застосунку на Render

Каталог книг з відгуками (core / persistence / web) з попередніх лабораторних, підготовлений до продакшн-запуску: PostgreSQL замість H2, налаштування через змінні середовища, Docker-образ, GitHub Actions і Spring Boot Actuator. Листи надсилаються через HTTP API Resend, бо Render блокує SMTP-порти.

## Версії

- JDK 17, Maven 3.9
- Spring Boot 3.3.4, Flyway 10, PostgreSQL 16 (локально і в CI), Render PostgreSQL

## Інфраструктура

- Окремий GitHub-репозиторій `mpf-complex-lab`: `main` — основна гілка, `predeploy` — робоча гілка для CI, `deploy` — релізна гілка для Render
- GitHub Actions (`.github/workflows/ci.yml`): на кожен push у `predeploy` піднімається тестовий PostgreSQL, виконується `mvn clean package` (тести всіх модулів), JAR веб-модуля зберігається як артефакт, після чого `predeploy` fast-forward зливається в `deploy`
- Render Web Service (Docker): стежить за гілкою `deploy`, збирає образ з `Dockerfile` і запускає контейнер
- Render PostgreSQL: керована БД, схему створює Flyway під час старту застосунку
- Секрети (пароль БД, ключ Resend) задаються лише змінними середовища Render, у репозиторії їх немає

## Змінні середовища

| Змінна | Призначення |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST:5432/DATABASE` (з Internal Database URL) |
| `SPRING_DATASOURCE_USERNAME` | користувач БД |
| `SPRING_DATASOURCE_PASSWORD` | пароль БД |
| `APP_BASE_URL` | публічна адреса, напр. `https://mpf-labs.onrender.com` |
| `APP_MAIL_ADMIN` | адреса для листів про нові книги |
| `RESEND_API_KEY` | API-ключ Resend |
| `MAIL_FROM` | відправник, за замовчуванням `Book App <onboarding@resend.dev>` |
| `PORT` | задає сам Render |

## Локальний запуск

З PostgreSQL у Docker:

```
docker compose up -d db
mvn clean install
mvn -pl web spring-boot:run
```

Без PostgreSQL (H2, як у попередніх лабораторних):

```
mvn -pl web spring-boot:run -Dspring-boot.run.profiles=h2
```

Повністю в контейнерах: `docker compose up --build`.

Тестові акаунти: `admin` / `admin` (ADMIN), `Student` / `password` (USER).

## Actuator

- `/actuator/health` — `{"status":"UP"}`, публічний (health-check Render)
- `/actuator/info` — назва і версія застосунку, публічний
- `/actuator/metrics` — метрики (`http.server.requests`, `hikaricp.connections.active`, `jvm.memory.used`, `process.uptime`), лише ADMIN
