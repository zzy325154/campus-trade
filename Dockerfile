# ---------- 构建阶段 ----------
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build

# 先单独拷 pom，依赖没变时这一层能命中缓存，不用重新下载
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests \
    && find target -maxdepth 1 -name "*.jar" ! -name "*.original" -exec cp {} app.jar \;


# ---------- 运行阶段 ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# 不用 root 跑应用
RUN addgroup -S app && adduser -S app -G app
COPY --from=builder /build/app.jar /app/app.jar
RUN chown -R app:app /app
USER app

EXPOSE 8081

ENV JAVA_OPTS="-Xms256m -Xmx512m"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
