# ==============================================================
# Multi-stage Dockerfile for CodeYourRestaurant
# Produces two runtime images: "web" and "engine"
# ==============================================================

# Private game rules (*RuleImpl.java). Empty here: the open default rules are used.
# Production overrides it: docker buildx build --build-context rules-private=<dir with src/> (see oglimmer.sh)
FROM scratch AS rules-private

# --------------------------------------------------------------
# Stage 1: Maven build (shared by web + engine)
# --------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build
COPY pom.xml .
COPY engine-api/pom.xml engine-api/
COPY engine/pom.xml engine/
COPY engine-container/pom.xml engine-container/
COPY web/pom.xml web/
COPY rules/pom.xml rules/
COPY persistence/pom.xml persistence/

# Download dependencies first (cached layer)
RUN mvn dependency:go-offline -B -pl '!web' || true

COPY . .
COPY --from=rules-private / rules/
RUN mvn -B -DskipTests package

# --------------------------------------------------------------
# Stage 2: API docs for the player JavaScript API (web/jsdoc), served at /apidocs
# --------------------------------------------------------------
FROM node:22-alpine AS apidocs
WORKDIR /jsdoc
RUN npm install --no-save jsdoc@4 ink-docstrap@1 taffydb
COPY web/jsdoc/ .
RUN npx jsdoc -d /apidocs -c conf.json -t node_modules/ink-docstrap/template README.md .

# --------------------------------------------------------------
# Stage 3: Web (Spring Boot jar, Java 21)
# --------------------------------------------------------------
FROM eclipse-temurin:21-jre AS web

COPY --from=build /build/web/target/web.jar /opt/cyc-web/web.jar
COPY --from=apidocs /apidocs/ /opt/cyc-web/public/apidocs/
USER 1000
WORKDIR /opt/cyc-web

EXPOSE 8080

# --add-opens: the CouchDB client (Ektorp, Jackson 1) reads StringBuilder fields by reflection, which Java 17+ blocks
CMD ["java", "--add-opens", "java.base/java.lang=ALL-UNNAMED", "-jar", "/opt/cyc-web/web.jar"]

# --------------------------------------------------------------
# Stage 4: Engine (engine jars; player JavaScript runs on GraalJS)
# --------------------------------------------------------------
# GraalVM, not a plain JDK: only GraalVM's JIT compiles the player JavaScript; a plain JDK interprets it (~5x slower games).
# Keep its major version in step with graalvm.version in pom.xml.
FROM ghcr.io/graalvm/jdk-community:25.0.2 AS engine

RUN mkdir -p /opt/cyc-engine-container/cyc001 /opt/cyc-engine-container/logs

COPY --from=build /build/engine-container/target/engine-container-jar-with-dependencies.jar /opt/cyc-engine-container/
COPY --from=build /build/engine/target/engine-jar-with-dependencies.jar /opt/cyc-engine-container/cyc001/
# Player code runs in here: no root. Settings come in via JAVA_TOOL_OPTIONS (-Dcyc.properties, heap).
RUN chown -R 1000 /opt/cyc-engine-container
USER 1000
WORKDIR /opt/cyc-engine-container

EXPOSE 9998

# --add-opens: the CouchDB client (Ektorp, Jackson 1) reads StringBuilder fields by reflection, which Java 17+ blocks
# userResourceCache: GraalJS needs a writable folder to switch on its JIT, and user 1000 has no home folder here
CMD ["java", "--add-opens", "java.base/java.lang=ALL-UNNAMED", "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow", \
     "-Dpolyglot.engine.userResourceCache=/opt/cyc-engine-container/.cache", \
     "-Dcyc.home=/opt/cyc-engine-container", "-jar", "/opt/cyc-engine-container/engine-container-jar-with-dependencies.jar"]
