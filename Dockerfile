FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320 AS engine
WORKDIR /build
COPY scripts/install-engine.sh scripts/
RUN sh scripts/install-engine.sh

FROM engine AS build
COPY pom.xml .
COPY src src
RUN mvn -B -ntp clean verify

FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70 AS runtime

FROM alpine:3.25@sha256:deacde40308b959536d03736c06b3d40e090189155a25fe244ec5c606cf9dc2e
RUN apk --no-cache upgrade && apk --no-cache add libstdc++ zlib
COPY --from=runtime /opt/java/openjdk /opt/java/openjdk
ENV JAVA_HOME=/opt/java/openjdk
ENV PATH="$JAVA_HOME/bin:$PATH"
LABEL org.opencontainers.image.title="VelnaCache Server" \
      org.opencontainers.image.version="0.1.0" \
      org.opencontainers.image.licenses="MIT" \
      org.opencontainers.image.description="In-memory HTTP cache powered by VelnaCache" \
      org.opencontainers.image.source="https://github.com/arthurdanielp/velnacache-server"
WORKDIR /app
COPY --from=build /build/target/lib/ lib/
COPY --from=build /build/target/server.jar .
COPY LICENSE .
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=15s --retries=3 \
  CMD wget -q -T 3 -O /dev/null "http://127.0.0.1:${PORT:-8080}/health" || exit 1
ENTRYPOINT ["java","-cp","server.jar:lib/*","io.github.arthurdanielp.server.Server"]
