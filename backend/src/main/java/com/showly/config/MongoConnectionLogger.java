package com.showly.config;

import com.mongodb.MongoException;
import java.net.URI;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class MongoConnectionLogger implements ApplicationRunner {

    private static final String DATABASE_NAME = "showly";
    private final MongoTemplate mongoTemplate;
    private final String profile;
    private final String host;
    private final AtomicBoolean failureLogged = new AtomicBoolean();
    private volatile boolean availableAtStartup;

    public MongoConnectionLogger(MongoTemplate mongoTemplate, Environment environment,
            @Value("${spring.data.mongodb.uri}") String mongoUri) {
        this.mongoTemplate = mongoTemplate;
        String[] activeProfiles = environment.getActiveProfiles();
        profile = activeProfiles.length == 0
                ? String.join(",", environment.getDefaultProfiles())
                : String.join(",", activeProfiles);
        MongoEndpoint endpoint = parseEndpoint(mongoUri);
        if (!DATABASE_NAME.equals(endpoint.database())) {
            throw new IllegalStateException(
                    "The active MongoDB profile must target the showly database");
        }
        host = endpoint.host();
    }

    @Override
    public void run(ApplicationArguments args) {
        availableAtStartup = checkConnection();
        if (availableAtStartup) {
            log.info("MongoDB is reachable (profile={}, host={})", profile, host);
        }
    }

    public boolean wasAvailableAtStartup() {
        return availableAtStartup;
    }

    public boolean isMongoReachable() {
        return checkConnection();
    }

    public void reportConnectionFailure() {
        logFailureOnce();
    }

    private boolean checkConnection() {
        try {
            mongoTemplate.executeCommand(new Document("ping", 1));
            failureLogged.set(false);
            return true;
        } catch (DataAccessResourceFailureException | MongoException exception) {
            logFailureOnce();
            return false;
        }
    }

    private void logFailureOnce() {
        if (failureLogged.compareAndSet(false, true)) {
            log.error("MongoDB connection failed (profile={}, host={}). Likely causes: IP not "
                    + "allow-listed; network or VPN blocking port 27017; cluster paused; wrong "
                    + "credentials.", profile, host);
        }
    }

    private MongoEndpoint parseEndpoint(String mongoUri) {
        try {
            URI uri = URI.create(mongoUri);
            String scheme = uri.getScheme();
            String path = uri.getPath();
            String authority = uri.getRawAuthority();
            if (!("mongodb".equals(scheme) || "mongodb+srv".equals(scheme))
                    || authority == null || path == null || !path.equals("/" + DATABASE_NAME)) {
                throw new IllegalArgumentException();
            }
            String hosts = authority.substring(authority.lastIndexOf('@') + 1);
            String safeHost = Arrays.stream(hosts.split(","))
                    .map(this::hostName)
                    .reduce((first, second) -> first + "," + second)
                    .orElseThrow(IllegalArgumentException::new);
            return new MongoEndpoint(safeHost, DATABASE_NAME);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "The active MongoDB profile must configure a valid URI targeting showly");
        }
    }

    private String hostName(String hostAndPort) {
        if (hostAndPort.startsWith("[")) {
            int closingBracket = hostAndPort.indexOf(']');
            return closingBracket < 0 ? hostAndPort : hostAndPort.substring(0, closingBracket + 1);
        }
        int colon = hostAndPort.lastIndexOf(':');
        return colon >= 0 && hostAndPort.indexOf(':') == colon
                ? hostAndPort.substring(0, colon)
                : hostAndPort;
    }

    private record MongoEndpoint(String host, String database) {
    }
}