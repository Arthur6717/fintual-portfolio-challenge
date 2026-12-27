FROM ubuntu:24.04

ENV JAVA_HOME=/opt/jdk
ENV PATH="${JAVA_HOME}/bin:${PATH}"

# Tools needed to download the JDK and Maven (unzip: the Maven wrapper downloads a .zip)
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl ca-certificates unzip \
 && rm -rf /var/lib/apt/lists/*

# JDK 25 (Eclipse Temurin) matching the container's architecture (amd64 → x64, arm64 → aarch64)
RUN ARCH=$([ "$(dpkg --print-architecture)" = "arm64" ] && echo aarch64 || echo x64) \
 && mkdir -p "$JAVA_HOME" \
 && curl -fsSL "https://api.adoptium.net/v3/binary/latest/25/ga/linux/${ARCH}/jdk/hotspot/normal/eclipse" \
    | tar -xz -C "$JAVA_HOME" --strip-components=1

# Unprivileged user: everything from here on runs without root
RUN useradd --create-home --shell /usr/sbin/nologin spring
USER spring
WORKDIR /home/spring/app

# Maven: the wrapper downloads the version pinned in .mvn/wrapper (3.10.2).
# Dependencies are cached in their own layer until pom.xml changes.
COPY --chown=spring:spring mvnw pom.xml ./
COPY --chown=spring:spring .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

# Build the application
COPY --chown=spring:spring src src
RUN ./mvnw -B -q package -DskipTests && cp target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
