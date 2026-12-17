# compile source
FROM amazoncorretto:21-alpine AS build

RUN mkdir -p /workspace/app
WORKDIR /workspace/app

COPY pom.xml pom.xml
COPY mvnw mvnw
COPY .mvn/ .mvn/

# build dependencies in separate layer (for caching purposes)
RUN ./mvnw dependency:go-offline -B

# copy source (this layer is rebuild everytime there are changes to code)
COPY src/ src/
COPY CHANGELOG.md CHANGELOG.md

# git history is used at build time to generate the version number shown in the UI
COPY .git/ .git/

# actually compile
RUN ./mvnw clean package -DskipTests

FROM amazoncorretto:21

# TZ rather than a symlink to /etc/localtime, so it also works read-only
ENV TZ="Europe/Copenhagen"

# Run as a normal user, not root
RUN yum install -y shadow-utils \
    && groupadd --gid 1000 app \
    && useradd --uid 1000 --gid 1000 --no-create-home --home-dir /app --shell /sbin/nologin app \
    && yum clean all

RUN mkdir -p /app
WORKDIR /app

# Explicit chmod, so the build host's file modes do not decide what uid 1000 can read
ARG TARGET=/workspace/app/target
COPY --chmod=0644 --from=build ${TARGET}/os2compliance.jar .

COPY --chmod=0755 /deploy .
EXPOSE 8343

USER 1000:1000
ENTRYPOINT ["/bin/bash", "run.sh"]
