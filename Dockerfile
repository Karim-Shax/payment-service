FROM maven:4.0.0-rc-5-amazoncorretto-17-debian@sha256:cdf851df3f867b6da55fc621c59838c203dff3b6ecc901bc284483f84c8f1f50 AS build
RUN mkdir /project
COPY . /project
WORKDIR /project
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine@sha256:f57e47e7a78ae1ff5019681d95a4964153b0d1078bdff2a2f288e4a5ee329c14
RUN apk add dumb-init  \
    && mkdir /app  \
    && addgroup --system javauser  \
    && adduser -S -s /bin/false -G javauser javauser \
    && chown -R javauser:javauser /app
COPY --from=build /project/target/payment-service-0.0.1.jar /app/payment-service-0.0.1.jar
WORKDIR /app
USER javauser
CMD "java" "-jar" "payment-service-0.0.1.jar"