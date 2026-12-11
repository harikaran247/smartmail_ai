package com.smartmail.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class DotenvEnvironmentPostProcessorTest {
    @TempDir
    Path tempDir;

    @Test
    void loadsEnvFileFromParentDirectoryAndHandlesQuotesAndComments() throws IOException {
        Path rootEnv = tempDir.resolve(".env");
        Files.writeString(rootEnv, """
                # Comment line
                GOOGLE_CLIENT_ID=test-client-id
                GOOGLE_CLIENT_SECRET="test-secret=with=equals"
                GOOGLE_REDIRECT_URI='http://localhost:8080/api/auth/google/callback'
                FRONTEND_URL=http://localhost:5173
                TOKEN_ENCRYPTION_KEY=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
                EMPTY_VAR=
                """);
        Path backendDir = Files.createDirectory(tempDir.resolve("backend"));

        StandardEnvironment env = new StandardEnvironment();
        DotenvEnvironmentPostProcessor processor = new DotenvEnvironmentPostProcessor();
        processor.loadFromCandidates(env, List.of(backendDir.resolve(".env"), backendDir.resolve("..").resolve(".env")));

        assertEquals("test-client-id", env.getProperty("GOOGLE_CLIENT_ID"));
        assertEquals("test-secret=with=equals", env.getProperty("GOOGLE_CLIENT_SECRET"));
        assertEquals("http://localhost:8080/api/auth/google/callback", env.getProperty("GOOGLE_REDIRECT_URI"));
        assertEquals("http://localhost:5173", env.getProperty("FRONTEND_URL"));
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", env.getProperty("TOKEN_ENCRYPTION_KEY"));
        assertEquals("", env.getProperty("EMPTY_VAR"));
    }

    @Test
    void systemEnvironmentOverridesDotenvValues() throws IOException {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, "FRONTEND_URL=http://localhost:5173\n");

        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().replace(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                new MapPropertySource(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                        Map.of("FRONTEND_URL", "http://localhost:5174")));

        new DotenvEnvironmentPostProcessor().loadFromCandidates(env, List.of(envFile));

        assertEquals("http://localhost:5174", env.getProperty("FRONTEND_URL"));
    }

    @Test
    void ignoresMissingEnvFileGracefully() {
        StandardEnvironment env = new StandardEnvironment();
        assertDoesNotThrow(() -> new DotenvEnvironmentPostProcessor()
                .loadFromCandidates(env, List.of(tempDir.resolve("missing.env"))));
        assertFalse(env.getPropertySources().contains(DotenvEnvironmentPostProcessor.PROPERTY_SOURCE_NAME));
    }
}
