# Imagem da API em duas etapas (multi-stage build):
# 1) compila com o JDK e o Maven Wrapper; 2) roda só com o JRE, numa imagem menor e sem código-fonte.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# Dependências primeiro: enquanto o pom.xml não muda, o Docker reaproveita esta camada do cache
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package && cp target/leme-backend-*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
# Não roda como root: se alguém explorar uma falha na app, não ganha root no container
RUN useradd --system --uid 1001 leme
USER leme
COPY --from=build /app/app.jar app.jar
# A JVM usa até 75% da memória do container (o padrão é só 25%)
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
