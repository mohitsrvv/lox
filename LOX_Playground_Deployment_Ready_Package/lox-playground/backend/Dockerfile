FROM eclipse-temurin:17-jdk
WORKDIR /app
COPY src ./src
RUN mkdir -p out && javac -d out src/main/java/app/Main.java
EXPOSE 8080
CMD ["java", "-cp", "out", "app.Main"]
