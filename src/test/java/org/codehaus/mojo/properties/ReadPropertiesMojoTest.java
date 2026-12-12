package org.codehaus.mojo.properties;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Properties;

import org.apache.maven.model.Model;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.project.MavenProject;
import org.codehaus.mojo.properties.managers.JdkPropertiesManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReadPropertiesMojoTest {
    private static final String NEW_LINE = System.lineSeparator();

    private MavenProject projectStub;
    private ReadPropertiesMojo readPropertiesMojo;

    @BeforeEach
    void setUp() {
        projectStub = new MavenProject();
        readPropertiesMojo = new ReadPropertiesMojo(Collections.singletonList(new JdkPropertiesManager()));
        readPropertiesMojo.setProject(projectStub);
    }

    @Test
    void readPropertiesWithoutKeyprefix() throws Exception {
        try (BufferedReader fr =
                Files.newBufferedReader(getPropertyFileForTesting().toPath(), StandardCharsets.ISO_8859_1)) {
            // load properties directly for comparison later
            Properties testProperties = new Properties();
            testProperties.load(fr);

            // do the work
            readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
            readPropertiesMojo.execute();

            // check results
            Properties projectProperties = projectStub.getProperties();
            assertNotNull(projectProperties);
            // it should not be empty
            assertNotEquals(0, projectProperties.size());

            // we are not adding prefix, so properties should be same as in file
            assertEquals(testProperties.size(), projectProperties.size());
            assertEquals(testProperties, projectProperties);
        }
    }

    @Test
    void readPropertiesWithKeyprefix() throws Exception {
        String keyPrefix = "testkey-prefix.";

        try (BufferedReader fs1 = Files.newBufferedReader(
                        getPropertyFileForTesting(keyPrefix).toPath(), StandardCharsets.ISO_8859_1);
                BufferedReader fs2 =
                        Files.newBufferedReader(getPropertyFileForTesting().toPath(), StandardCharsets.ISO_8859_1)) {
            Properties testPropertiesWithoutPrefix = new Properties();
            testPropertiesWithoutPrefix.load(fs2);

            // do the work
            readPropertiesMojo.setKeyPrefix(keyPrefix);
            readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
            readPropertiesMojo.execute();

            // load properties directly and add prefix for comparison later
            Properties testPropertiesPrefix = new Properties();
            testPropertiesPrefix.load(fs1);

            // check results
            Properties projectProperties = projectStub.getProperties();
            assertNotNull(projectProperties);
            // it should not be empty
            assertNotEquals(0, projectProperties.size());

            // we are adding prefix, so prefix properties should be same as in projectProperties
            assertEquals(testPropertiesPrefix.size(), projectProperties.size());
            assertEquals(testPropertiesPrefix, projectProperties);

            // properties with and without prefix shouldn't be same
            assertNotEquals(testPropertiesPrefix, testPropertiesWithoutPrefix);
            assertNotEquals(testPropertiesWithoutPrefix, projectProperties);
        }
    }

    @Test
    void defaultValueForUnresolvedPropertyWithEnabledFlag() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("p1", "${unknown:}");
        properties.setProperty("p2", "${unknown:defaultValue}");
        properties.setProperty("p3", "http://${uhost:localhost}:${uport:8080}");
        properties.setProperty("p4", "http://${host:localhost}:${port:8080}");
        properties.setProperty("p5", "${unknown:${fallback}}");
        properties.setProperty("p6", "${unknown:${double.unknown}}");
        properties.setProperty("p7", "${unknown:with space}");
        properties.setProperty("p8", "${unknown:with extra :}");
        properties.setProperty("p9", "${malformed:defVal");
        properties.setProperty("p10", "${malformed:with space");
        properties.setProperty("p11", "${malformed:with extra :");
        properties.setProperty("p12", "${unknown::}");
        properties.setProperty("p13", "${unknown:  }");

        properties.setProperty("host", "example.com");
        properties.setProperty("port", "9090");
        properties.setProperty("fallback", "fallback value");

        Model model = new Model();
        model.setProperties(properties);
        MavenProject project = new MavenProject(model);
        readPropertiesMojo.setProject(project);
        readPropertiesMojo.setUseDefaultValues(true);
        readPropertiesMojo.execute();

        Properties processed = readPropertiesMojo.getProject().getProperties();

        String value1 = processed.getProperty("p1");
        String value2 = processed.getProperty("p2");
        String value3 = processed.getProperty("p3");
        String value4 = processed.getProperty("p4");
        String value5 = processed.getProperty("p5");
        String value6 = processed.getProperty("p6");
        String value7 = processed.getProperty("p7");
        String value8 = processed.getProperty("p8");
        String value9 = processed.getProperty("p9");
        String value10 = processed.getProperty("p10");
        String value11 = processed.getProperty("p11");
        String value12 = processed.getProperty("p12");
        String value13 = processed.getProperty("p13");

        assertEquals("${unknown}", value1);
        assertEquals("defaultValue", value2);
        assertEquals("http://localhost:8080", value3);
        assertEquals("http://example.com:9090", value4);
        assertEquals("fallback value", value5);
        assertEquals("${double.unknown}", value6);
        assertEquals("with space", value7);
        assertEquals("with extra :", value8);
        assertEquals("${malformed:defVal", value9);
        assertEquals("${malformed:with space", value10);
        assertEquals("${malformed:with extra :", value11);
        assertEquals(":", value12);
        assertEquals("  ", value13);
    }

    @Test
    void readPropertiesOverridingExisting() throws Exception {

        File testPropertyFile = getPropertyFileForTesting();
        // load properties directly for comparison later
        Properties testProperties = new Properties();
        testProperties.load(Files.newBufferedReader(testPropertyFile.toPath(), StandardCharsets.ISO_8859_1));

        // Existing property value should be overridden
        projectStub.getProperties().put("test.property2", "old-value");

        // do the work
        readPropertiesMojo.setFiles(new File[] {testPropertyFile});
        readPropertiesMojo.execute();

        // check results
        Properties projectProperties = projectStub.getProperties();
        assertNotNull(projectProperties);
        // it should not be empty
        assertNotEquals(0, projectProperties.size());

        // we are not adding prefix, so properties should be same as in file
        assertEquals(testProperties.size(), projectProperties.size());
        assertEquals(testProperties, projectProperties);
    }

    @Test
    void readPropertiesPreserveExisting() throws Exception {

        File testPropertyFile = getPropertyFileForTesting();
        // load properties directly for comparison later
        Properties testProperties = new Properties();
        testProperties.load(Files.newBufferedReader(testPropertyFile.toPath(), StandardCharsets.ISO_8859_1));

        // Existing property should keep the value
        testProperties.put("test.property2", "old-value");
        projectStub.getProperties().put("test.property2", "old-value");

        // do the work
        readPropertiesMojo.setFiles(new File[] {testPropertyFile});
        readPropertiesMojo.setOverride(false);
        readPropertiesMojo.execute();

        // check results
        Properties projectProperties = projectStub.getProperties();
        assertNotNull(projectProperties);
        // it should not be empty
        assertNotEquals(0, projectProperties.size());

        // we are not adding prefix, so properties should be same as in file
        assertEquals(testProperties.size(), projectProperties.size());
        assertEquals(testProperties, projectProperties);
    }

    /**
     * with the flag disabled (default behavior) nothing gets replaced
     * ':' is treated as a regular character and part of the property name
     */
    @Test
    void defaultValueForUnresolvedPropertyWithDisabledFlag() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("p1", "${unknown:}");
        properties.setProperty("p2", "${unknown:defaultValue}");
        properties.setProperty("p3", "http://${uhost:localhost}:${uport:8080}");
        properties.setProperty("p4", "http://${host:localhost}:${port:8080}");
        properties.setProperty("p5", "${unknown:${fallback}}");
        properties.setProperty("p6", "${unknown:${double.unknown}}");
        properties.setProperty("p7", "${unknown:with space}");
        properties.setProperty("p8", "${unknown:with extra :}");
        properties.setProperty("p9", "${malformed:defVal");
        properties.setProperty("p10", "${malformed:with space");
        properties.setProperty("p11", "${malformed:with extra :");
        properties.setProperty("p12", "${unknown::}");
        properties.setProperty("p13", "${unknown:  }");

        properties.setProperty("host", "example.com");
        properties.setProperty("port", "9090");
        properties.setProperty("fallback", "fallback value");

        Model model = new Model();
        model.setProperties(properties);
        MavenProject project = new MavenProject(model);
        readPropertiesMojo.setProject(project);
        readPropertiesMojo.execute();

        Properties processed = readPropertiesMojo.getProject().getProperties();

        String value1 = processed.getProperty("p1");
        String value2 = processed.getProperty("p2");
        String value3 = processed.getProperty("p3");
        String value4 = processed.getProperty("p4");
        String value5 = processed.getProperty("p5");
        String value6 = processed.getProperty("p6");
        String value7 = processed.getProperty("p7");
        String value8 = processed.getProperty("p8");
        String value9 = processed.getProperty("p9");
        String value10 = processed.getProperty("p10");
        String value11 = processed.getProperty("p11");
        String value12 = processed.getProperty("p12");
        String value13 = processed.getProperty("p13");

        assertEquals("${unknown:}", value1);
        assertEquals("${unknown:defaultValue}", value2);
        assertEquals("http://${uhost:localhost}:${uport:8080}", value3);
        assertEquals("http://${host:localhost}:${port:8080}", value4);
        assertEquals("${unknown:${fallback}}", value5);
        assertEquals("${unknown:${double.unknown}}", value6);
        assertEquals("${unknown:with space}", value7);
        assertEquals("${unknown:with extra :}", value8);
        assertEquals("${malformed:defVal", value9);
        assertEquals("${malformed:with space", value10);
        assertEquals("${malformed:with extra :", value11);
        assertEquals("${unknown::}", value12);
        assertEquals("${unknown:  }", value13);
    }

    @Test
    void onlyIncludedPropertiesAreRead() throws Exception {
        readPropertiesMojo.setIncludedPropertyKeys(Collections.singleton("test.property2"));
        readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
        readPropertiesMojo.execute();

        Properties projectProperties = projectStub.getProperties();
        assertEquals(1, projectProperties.size());
        assertEquals("value2", projectProperties.getProperty("test.property2"));
    }

    @Test
    void excludedPropertiesAreNotRead() throws Exception {
        readPropertiesMojo.setExcludedPropertyKeys(Collections.singleton("test.property2"));
        readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
        readPropertiesMojo.execute();

        Properties projectProperties = projectStub.getProperties();
        assertEquals(2, projectProperties.size());
        assertNull(projectProperties.getProperty("test.property2"));
    }

    @Test
    void excludeWinsOverInclude() throws Exception {
        readPropertiesMojo.setIncludedPropertyKeys(new HashSet<>(Arrays.asList("test.property1", "test.property2")));
        readPropertiesMojo.setExcludedPropertyKeys(Collections.singleton("test.property2"));
        readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
        readPropertiesMojo.execute();

        Properties projectProperties = projectStub.getProperties();
        assertEquals(1, projectProperties.size());
        assertEquals("value1", projectProperties.getProperty("test.property1"));
    }

    @Test
    void keysAreMatchedBeforeThePrefixIsApplied() throws Exception {
        readPropertiesMojo.setKeyPrefix("pre.");
        readPropertiesMojo.setIncludedPropertyKeys(Collections.singleton("test.property3"));
        readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
        readPropertiesMojo.execute();

        Properties projectProperties = projectStub.getProperties();
        assertEquals(1, projectProperties.size());
        assertEquals("value3", projectProperties.getProperty("pre.test.property3"));
    }

    @Test
    void emptyIncludeSetReadsEverything() throws Exception {
        readPropertiesMojo.setIncludedPropertyKeys(Collections.emptySet());
        readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});
        readPropertiesMojo.execute();

        assertEquals(3, projectStub.getProperties().size());
    }

    private File getPropertyFileForTesting() throws IOException {
        return getPropertyFileForTesting(null);
    }

    private File getPropertyFileForTesting(String keyPrefix) throws IOException {
        File f = File.createTempFile("prop-test", ".properties");
        f.deleteOnExit();
        Writer writer = Files.newBufferedWriter(f.toPath(), StandardCharsets.ISO_8859_1);
        String prefix = keyPrefix;
        if (prefix == null) {
            prefix = "";
        }
        try {
            writer.write(prefix + "test.property1=value1" + NEW_LINE);
            writer.write(prefix + "test.property2=value2" + NEW_LINE);
            writer.write(prefix + "test.property3=value3" + NEW_LINE);
            writer.flush();
        } finally {
            writer.close();
        }
        return f;
    }

    @Test
    void readPropertiesWithEncoding() throws Exception {
        File file = Files.createTempFile("prop-test", ".properties").toFile();
        file.deleteOnExit();
        Files.write(file.toPath(), "greeting=Gr\u00fc\u00dfe \u20ac".getBytes(StandardCharsets.UTF_8));

        readPropertiesMojo.setEncoding("UTF-8");
        readPropertiesMojo.setFiles(new File[] {file});
        readPropertiesMojo.execute();

        assertEquals("Gr\u00fc\u00dfe \u20ac", projectStub.getProperties().getProperty("greeting"));
    }

    @Test
    void readPropertiesWithoutEncodingStaysIso88591() throws Exception {
        File file = Files.createTempFile("prop-test", ".properties").toFile();
        file.deleteOnExit();
        Files.write(file.toPath(), "greeting=Gr\u00fc\u00dfe".getBytes(StandardCharsets.ISO_8859_1));

        readPropertiesMojo.setFiles(new File[] {file});
        readPropertiesMojo.execute();

        assertEquals("Gr\u00fc\u00dfe", projectStub.getProperties().getProperty("greeting"));
    }

    @Test
    void readPropertiesWithUnknownEncodingFails() throws Exception {
        readPropertiesMojo.setEncoding("no-such-charset");
        readPropertiesMojo.setFiles(new File[] {getPropertyFileForTesting()});

        MojoExecutionException e = assertThrows(MojoExecutionException.class, readPropertiesMojo::execute);
        assertTrue(e.getMessage().contains("no-such-charset"), e.getMessage());
    }
}
