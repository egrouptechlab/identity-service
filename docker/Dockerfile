# syntax=docker/dockerfile:1
# Red Hat's Universal Base Image 9 with the OpenJDK 25 runtime (1.24 tag): the app is built for Java 25
FROM registry.access.redhat.com/ubi9/openjdk-25-runtime:1.24

# Set the system language
ENV LANGUAGE='en_US:en'

# Accept build argument for Spring profile
ARG SPRING_PROFILE=dev
ENV SPRING_PROFILES_ACTIVE=${SPRING_PROFILE}

# The default boot jar starts the identity service.
ARG JAR_FILE=build/libs/stride-identity-service-0.0.1-SNAPSHOT.jar
COPY --chown=185 ${JAR_FILE} /deployments/app.jar

# The New Relic Java agent (pinned, checksum-verified) and its config; the license key and app name come from the environment
ADD --chown=185 --checksum=sha256:1f8f42d25e6565a1a7088543deeeefacdd2b028761ac94743dd1715cf7ddf5f4 \
    https://download.newrelic.com/newrelic/java-agent/newrelic-agent/9.4.0/newrelic-agent-9.4.0.jar /deployments/newrelic/newrelic.jar
COPY --chown=185 newrelic/newrelic.yml /deployments/newrelic/

# The API and, under /api/v1/actuator, health and Prometheus listen on PORT from the stack file
# (8080 when unset); the stack publishes that port, so this is documentation only
EXPOSE 8080

# Switch to user with UID 185 (default user for OpenJDK images for security)
USER 185

# Define the path to the JAR file as an environment variable
ENV JAVA_APP_JAR="/deployments/app.jar"

# Start the application with the New Relic agent attached, plus any additional Java options
ENTRYPOINT ["sh", "-c", "java -javaagent:/deployments/newrelic/newrelic.jar $JAVA_OPTS -Dspring.profiles.active=$SPRING_PROFILES_ACTIVE -jar $JAVA_APP_JAR"]
