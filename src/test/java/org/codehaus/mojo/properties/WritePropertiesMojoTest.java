package org.codehaus.mojo.properties;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;

import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.project.MavenProject;
import org.codehaus.mojo.properties.managers.JdkPropertiesManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WritePropertiesMojoTest {

    @TempDir
    File temporaryFolder;

    private MavenProject projectStub;
    private WriteProjectProperties writeProjectProperties;
    private File outputFile;

    @BeforeEach
    void setUp() throws IOException {
        projectStub = new MavenProject();
        writeProjectProperties = new WriteProjectProperties(Collections.singletonList(new JdkPropertiesManager()));
        writeProjectProperties.setProject(projectStub);
        outputFile = File.createTempFile("write", ".properties", temporaryFolder);
        writeProjectProperties.setOutputFile(outputFile);
    }

    @Test
    void projectPropertiesAreWritten() throws Exception {
        String propertyKey = UUID.randomUUID().toString();
        projectStub.getProperties().put(propertyKey, "foo");

        writeProjectProperties.execute();

        try (BufferedReader fr = Files.newBufferedReader(outputFile.toPath(), StandardCharsets.ISO_8859_1)) {
            Properties writtenProperties = new Properties();
            writtenProperties.load(fr);

            assertEquals("foo", writtenProperties.getProperty(propertyKey));
        }
    }

    @Test
    void onlyIncludedPropertiesAreWritten() throws Exception {
        String includedKey = UUID.randomUUID().toString();
        projectStub.getProperties().put(includedKey, "foo");
        String excludedKey = UUID.randomUUID().toString();
        projectStub.getProperties().put(excludedKey, "foo");

        writeProjectProperties.setIncludedPropertyKeys(Collections.singleton(includedKey));
        writeProjectProperties.execute();

        try (BufferedReader fr = Files.newBufferedReader(outputFile.toPath(), StandardCharsets.ISO_8859_1)) {
            Properties writtenProperties = new Properties();
            writtenProperties.load(fr);

            assertEquals("foo", writtenProperties.getProperty(includedKey));
            assertFalse(writtenProperties.containsKey(excludedKey));
        }
    }

    @Test
    void onlyNonExcludedPropertiesAreWritten() throws Exception {
        String includedKey = UUID.randomUUID().toString();
        projectStub.getProperties().put(includedKey, "foo");
        String excludedKey = UUID.randomUUID().toString();
        projectStub.getProperties().put(excludedKey, "foo");

        writeProjectProperties.setExcludedPropertyKeys(Collections.singleton(excludedKey));
        writeProjectProperties.execute();

        try (BufferedReader fr = Files.newBufferedReader(outputFile.toPath(), StandardCharsets.ISO_8859_1)) {
            Properties writtenProperties = new Properties();
            writtenProperties.load(fr);

            assertEquals("foo", writtenProperties.getProperty(includedKey));
            assertFalse(writtenProperties.containsKey(excludedKey));
        }
    }

    @Test
    void userPropertiesAreNotWrittenByDefault() throws Exception {
        String userKey = UUID.randomUUID().toString();
        writeProjectProperties.setSession(sessionWithUserProperty(userKey, "bar"));

        writeProjectProperties.execute();

        assertFalse(readWritten().containsKey(userKey));
    }

    @Test
    void userPropertiesAreWrittenWhenRequested() throws Exception {
        String userKey = UUID.randomUUID().toString();
        String projectKey = UUID.randomUUID().toString();
        projectStub.getProperties().put(projectKey, "foo");
        projectStub.getProperties().put(userKey, "from-pom");
        writeProjectProperties.setSession(sessionWithUserProperty(userKey, "bar"));
        writeProjectProperties.setIncludeUserProperties(true);

        writeProjectProperties.execute();

        Properties written = readWritten();
        assertEquals("bar", written.getProperty(userKey));
        assertEquals("foo", written.getProperty(projectKey));
    }

    @Test
    void userPropertiesHonourIncludedAndExcludedKeys() throws Exception {
        String keptKey = UUID.randomUUID().toString();
        String droppedKey = UUID.randomUUID().toString();
        MavenSession session = sessionWithUserProperty(keptKey, "bar");
        session.getUserProperties().setProperty(droppedKey, "baz");
        writeProjectProperties.setSession(session);
        writeProjectProperties.setIncludeUserProperties(true);
        writeProjectProperties.setExcludedPropertyKeys(Collections.singleton(droppedKey));

        writeProjectProperties.execute();

        Properties written = readWritten();
        assertEquals("bar", written.getProperty(keptKey));
        assertFalse(written.containsKey(droppedKey));

        writeProjectProperties.setExcludedPropertyKeys(null);
        writeProjectProperties.setIncludedPropertyKeys(Collections.singleton(droppedKey));

        writeProjectProperties.execute();

        written = readWritten();
        assertEquals("baz", written.getProperty(droppedKey));
        assertFalse(written.containsKey(keptKey));
    }

    @Test
    void jvmSystemPropertiesAreNotWrittenAsUserProperties() throws Exception {
        writeProjectProperties.setSession(sessionWithUserProperty("some.user.key", "bar"));
        writeProjectProperties.setIncludeUserProperties(true);

        writeProjectProperties.execute();

        assertFalse(readWritten().containsKey("java.version"));
    }

    private MavenSession sessionWithUserProperty(String key, String value) {
        DefaultMavenExecutionRequest request = new DefaultMavenExecutionRequest();
        request.getUserProperties().setProperty(key, value);
        return new MavenSession(null, null, request, new DefaultMavenExecutionResult());
    }

    private Properties readWritten() throws IOException {
        try (BufferedReader fr = Files.newBufferedReader(outputFile.toPath(), StandardCharsets.ISO_8859_1)) {
            Properties written = new Properties();
            written.load(fr);
            return written;
        }
    }

    @Test
    void outputStartsWithTheHeaderHasNoTimestampAndIsSorted() throws Exception {
        projectStub.getProperties().put("b", "2");
        projectStub.getProperties().put("a", "1");

        writeProjectProperties.execute();

        // java.util.Properties#store would add a "#<date>" comment line, which makes builds irreproducible
        assertEquals(
                Arrays.asList("#Properties", "a=1", "b=2"),
                Files.readAllLines(outputFile.toPath(), StandardCharsets.ISO_8859_1));
    }

    @Test
    void encodingIsHonouredWhenWriting() throws Exception {
        projectStub.getProperties().put("greeting", "Gr\u00fc\u00dfe \u20ac");
        writeProjectProperties.setEncoding("UTF-8");

        writeProjectProperties.execute();

        String content = new String(Files.readAllBytes(outputFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(content.contains("greeting=Gr\u00fc\u00dfe \u20ac"), content);
    }

    @Test
    void writesIso88591WithoutEncoding() throws Exception {
        projectStub.getProperties().put("greeting", "Gr\u00fc\u00dfe \u20ac");

        writeProjectProperties.execute();

        String content = new String(Files.readAllBytes(outputFile.toPath()), StandardCharsets.ISO_8859_1);
        assertTrue(content.contains("greeting=Gr\u00fc\u00dfe ?"), content);
    }

    @Test
    void unknownEncodingFailsBeforeTouchingTheOutputFile() throws Exception {
        Files.write(outputFile.toPath(), "keep=me".getBytes(StandardCharsets.ISO_8859_1));
        writeProjectProperties.setEncoding("no-such-charset");

        assertThrows(MojoExecutionException.class, writeProjectProperties::execute);

        assertEquals("keep=me", new String(Files.readAllBytes(outputFile.toPath()), StandardCharsets.ISO_8859_1));
    }
}
