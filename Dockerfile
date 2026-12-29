# ---------- Étape 1 : compilation ----------
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

COPY .mvn .mvn
COPY mvnw pom.xml ./
# mvnw peut avoir des fins de ligne Windows (CRLF) : on les corrige
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN ./mvnw -B -q dependency:go-offline

COPY src src
# Les tests d'intégration utilisent Testcontainers (Docker) : on les saute ici
RUN ./mvnw -B -DskipTests package && cp target/smartcampus-*.jar /app/app.jar

# ---------- Étape 2 : exécution ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/app.jar app.jar
ARG APP_VERSION=1.0
ENV APP_VERSION=${APP_VERSION}
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]