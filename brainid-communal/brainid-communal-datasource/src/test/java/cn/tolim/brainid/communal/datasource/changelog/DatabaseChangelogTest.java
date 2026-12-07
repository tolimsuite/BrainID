package cn.tolim.brainid.communal.datasource.changelog;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseChangelogTest {

    private static final String CHANGELOG = "db/changelog/db.changelog-master.yaml";
    private static final String CHANGELOG_DIRECTORY = "db/changelog/";
    private static final Pattern BASELINE_CHANGESET = Pattern.compile(
            "- changeSet:\\s*\\n\\s*id:\\s*\"?1\"?\\s*\\n\\s*author:\\s*brainid\\b");
    private static final Pattern SQL_FILE_PATH = Pattern.compile("(?m)^\\s*path:\\s*(\\S+)\\s*$");

    @Test
    void declaresBaselineChangesetWithResolvableSqlFiles() throws IOException {
        String changelog = readClasspathText(CHANGELOG);

        assertThat(BASELINE_CHANGESET.matcher(changelog).find()).isTrue();
        List<String> sqlFiles = sqlFilePaths(changelog);
        assertThat(sqlFiles).hasSize(35);
        assertThat(sqlFiles).isSorted();
        for (String sqlFile : sqlFiles) {
            assertThat(readClasspathText(CHANGELOG_DIRECTORY + sqlFile))
                    .as("baseline SQL resource %s", sqlFile)
                    .isNotBlank();
        }
    }

    @Test
    void declaresFileOptionsForEverySqlFile() throws IOException {
        String changelog = readClasspathText(CHANGELOG);
        int sqlFileCount = sqlFilePaths(changelog).size();

        assertThat(countOccurrences(changelog, "relativeToChangelogFile: true"))
                .isEqualTo(sqlFileCount);
        assertThat(countOccurrences(changelog, "splitStatements: ")).isEqualTo(sqlFileCount);
        assertThat(countOccurrences(changelog, "endDelimiter: ;")).isEqualTo(sqlFileCount);
    }

    private static List<String> sqlFilePaths(String changelog) {
        Matcher matcher = SQL_FILE_PATH.matcher(changelog);
        List<String> paths = new ArrayList<>();
        while (matcher.find()) {
            paths.add(matcher.group(1));
        }
        return paths;
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int index = text.indexOf(token);
        while (index >= 0) {
            count++;
            index = text.indexOf(token, index + token.length());
        }
        return count;
    }

    private static String readClasspathText(String resource) throws IOException {
        ClassLoader classLoader = DatabaseChangelogTest.class.getClassLoader();
        try (InputStream stream = classLoader.getResourceAsStream(resource)) {
            assertThat(stream).as("classpath resource %s", resource).isNotNull();
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}