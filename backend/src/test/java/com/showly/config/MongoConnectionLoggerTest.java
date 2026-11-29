package com.showly.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;

@ExtendWith(OutputCaptureExtension.class)
class MongoConnectionLoggerTest {

    @Test
    void connectionFailureDoesNotStopStartupOrLogCredentials(CapturedOutput output) {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        Environment environment = mock(Environment.class);
        when(environment.getActiveProfiles()).thenReturn(new String[] {"atlas"});
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenThrow(new DataAccessResourceFailureException(
                        "mongodb+srv://private-user:private-password@atlas.example/showly"));
        MongoConnectionLogger connectionLogger = new MongoConnectionLogger(mongoTemplate, environment,
                "mongodb+srv://private-user:private-password@atlas.example/showly");

        connectionLogger.run(new DefaultApplicationArguments(new String[0]));

        assertThat(connectionLogger.wasAvailableAtStartup()).isFalse();
        assertThat(connectionLogger.isMongoReachable()).isFalse();
        assertThat(output.getOut())
                .contains("profile=atlas", "host=atlas.example", "IP not allow-listed",
                        "network or VPN blocking port 27017", "cluster paused", "wrong credentials")
                .doesNotContain("private-user", "private-password");
        assertThat(output.getOut().split("MongoDB connection failed", -1)).hasSize(2);
    }
}