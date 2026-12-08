package cn.tolim.brainid.communal.logger.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.OutputStreamAppender;
import ch.qos.logback.core.encoder.Encoder;
import ch.qos.logback.core.joran.spi.JoranException;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.rolling.TimeBasedRollingPolicy;
import ch.qos.logback.core.status.Status;
import cn.tolim.brainid.communal.logger.keys.MdcKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

class LogbackDefaultsTest {

    @TempDir
    Path tempDirectory;

    @Test
    void isWellFormedAndDefinesAppenders() throws Exception {
        try (InputStream input = resource()) {
            Document document = builder().parse(input);

            assertThat(document.getDocumentElement().getTagName()).isEqualTo("included");
            NodeList appenders = document.getElementsByTagName("appender");
            assertThat(appenders.getLength()).isEqualTo(2);
            assertThat(appenders.item(0).getAttributes().getNamedItem("name").getNodeValue())
                    .isEqualTo(LogbackDefaults.CONSOLE_APPENDER);
            assertThat(appenders.item(1).getAttributes().getNamedItem("name").getNodeValue())
                    .isEqualTo(LogbackDefaults.FILE_APPENDER);
        }
    }

    @Test
    void patternCarriesCorrelationFieldsAndLogDirectory() throws Exception {
        try (InputStream input = resource()) {
            String xml = new String(input.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml)
                    .contains("%X{traceId")
                    .contains("%X{clientIp")
                    .contains("%X{subjectId")
                    .contains("%X{tenantId")
                    .contains(LogbackDefaults.LOG_DIR_PROPERTY);
        }
    }

    @Test
    void logbackLoadsSharedTemplateThroughInclude() throws Exception {
        Path logDirectory = tempDirectory.resolve("logs");
        String previousLogDirectory = System.setProperty(LogbackDefaults.LOG_DIR_PROPERTY, logDirectory.toString());
        LoggerContext loggerContext = new LoggerContext();
        try {
            configure(loggerContext);

            Map<String, Appender<ILoggingEvent>> appenders = rootAppenders(loggerContext);
            assertThat(appenders).containsOnlyKeys(LogbackDefaults.CONSOLE_APPENDER, LogbackDefaults.FILE_APPENDER);
            assertThat(loggerContext.getLogger(Logger.ROOT_LOGGER_NAME).getLevel()).isEqualTo(Level.INFO);
            assertThat(errorStatuses(loggerContext)).isEmpty();

            Appender<ILoggingEvent> consoleAppender = appenders.get(LogbackDefaults.CONSOLE_APPENDER);
            assertThat(consoleAppender).isInstanceOf(ConsoleAppender.class);
            String pattern = patternOf(consoleAppender);
            assertThat(pattern)
                    .contains("%X{" + MdcKeys.TRACE_ID + ":-}")
                    .contains("%X{" + MdcKeys.CLIENT_IP + ":-}")
                    .contains("%X{" + MdcKeys.SUBJECT_ID + ":-}")
                    .contains("%X{" + MdcKeys.TENANT_ID + ":-}");

            RollingFileAppender<ILoggingEvent> fileAppender = fileAppenderOf(loggerContext);
            assertThat(fileAppender.getFile()).isEqualTo(logDirectory.resolve("brainid.log").toString());
            assertThat(patternOf(fileAppender)).isEqualTo(pattern);
            assertThat(fileAppender.getRollingPolicy()).isInstanceOf(SizeAndTimeBasedRollingPolicy.class);
            TimeBasedRollingPolicy<?> rollingPolicy = (TimeBasedRollingPolicy<?>) fileAppender.getRollingPolicy();
            assertThat(rollingPolicy.getFileNamePattern())
                    .isEqualTo(logDirectory.resolve("brainid-%d{yyyy-MM-dd}-%i.log.gz").toString());
            assertThat(rollingPolicy.getMaxHistory()).isEqualTo(15);
        } finally {
            loggerContext.stop();
            restoreLogDirectory(previousLogDirectory);
        }
    }

    @Test
    void logDirectoryFallsBackToBuildLogs() throws Exception {
        String previousLogDirectory = System.getProperty(LogbackDefaults.LOG_DIR_PROPERTY);
        System.clearProperty(LogbackDefaults.LOG_DIR_PROPERTY);
        LoggerContext loggerContext = new LoggerContext();
        try {
            configure(loggerContext);

            assertThat(fileAppenderOf(loggerContext).getFile())
                    .isEqualTo(Path.of("build", "logs", "brainid.log").toString());
        } finally {
            loggerContext.stop();
            restoreLogDirectory(previousLogDirectory);
        }
    }

    private void configure(LoggerContext loggerContext) throws JoranException, IOException {
        Path configFile = tempDirectory.resolve("logback-include.xml");
        String xml = """
                <configuration>
                    <include resource="%s"/>
                    <root level="INFO">
                        <appender-ref ref="%s"/>
                        <appender-ref ref="%s"/>
                    </root>
                </configuration>
                """.formatted(LogbackDefaults.RESOURCE_PATH, LogbackDefaults.CONSOLE_APPENDER, LogbackDefaults.FILE_APPENDER);
        Files.writeString(configFile, xml);
        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(loggerContext);
        configurator.doConfigure(configFile.toFile());
    }

    private static Map<String, Appender<ILoggingEvent>> rootAppenders(LoggerContext loggerContext) {
        Map<String, Appender<ILoggingEvent>> appenders = new HashMap<>();
        loggerContext.getLogger(Logger.ROOT_LOGGER_NAME)
                .iteratorForAppenders()
                .forEachRemaining(appender -> appenders.put(appender.getName(), appender));
        return appenders;
    }

    private static RollingFileAppender<ILoggingEvent> fileAppenderOf(LoggerContext loggerContext) {
        Appender<ILoggingEvent> appender = rootAppenders(loggerContext).get(LogbackDefaults.FILE_APPENDER);
        assertThat(appender).isInstanceOf(RollingFileAppender.class);
        return (RollingFileAppender<ILoggingEvent>) appender;
    }

    private static String patternOf(Appender<ILoggingEvent> appender) {
        Encoder<ILoggingEvent> encoder = ((OutputStreamAppender<ILoggingEvent>) appender).getEncoder();
        assertThat(encoder).isInstanceOf(PatternLayoutEncoder.class);
        return ((PatternLayoutEncoder) encoder).getPattern();
    }

    private static List<Status> errorStatuses(LoggerContext loggerContext) {
        return loggerContext.getStatusManager().getCopyOfStatusList().stream()
                .filter(status -> status.getLevel() == Status.ERROR)
                .toList();
    }

    private static void restoreLogDirectory(String previousLogDirectory) {
        if (previousLogDirectory == null) {
            System.clearProperty(LogbackDefaults.LOG_DIR_PROPERTY);
        } else {
            System.setProperty(LogbackDefaults.LOG_DIR_PROPERTY, previousLogDirectory);
        }
    }

    private static DocumentBuilder builder() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder();
    }

    private static InputStream resource() {
        InputStream input = LogbackDefaultsTest.class.getClassLoader()
                .getResourceAsStream(LogbackDefaults.RESOURCE_PATH);
        assertThat(input).isNotNull();
        return input;
    }
}