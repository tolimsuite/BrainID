package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvParserSourceReaderTest {

    private final CsvParserSourceReader reader = new CsvParserSourceReader();

    @Test
    void mapsHeaderNamesToRowValues() {
        CsvTable table = reader.read("login,mail\nsara,sara@example.com\n");

        assertThat(table.columns()).containsExactly("login", "mail");
        assertThat(table.rows()).containsExactly(new MigrationRow(2,
                Map.of("login", "sara", "mail", "sara@example.com")));
    }

    @Test
    void readsQuotedValuesWithCommasAndEscapedQuotes() {
        CsvTable table = reader.read(
                "login,displayname\r\n\"weiss, sara\",\"Sara \"\"Sam\"\" Weiss\"\r\n");

        assertThat(table.rows().getFirst().values())
                .containsEntry("login", "weiss, sara")
                .containsEntry("displayname", "Sara \"Sam\" Weiss");
    }

    @Test
    void keepsNewlinesInsideQuotedValues() {
        CsvTable table = reader.read("login,address\nsara,\"line1\nline2\"\n");

        assertThat(table.rows().getFirst().values()).containsEntry("address", "line1\nline2");
    }

    @Test
    void skipsTheByteOrderMark() {
        CsvTable table = reader.read("\uFEFFlogin\nsara\n");

        assertThat(table.columns()).containsExactly("login");
    }

    @Test
    void rejectsADuplicateHeader() {
        assertThatThrownBy(() -> reader.read("login,login\nsara,sara\n"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_CSV_HEADER_DUPLICATE"));
    }

    @Test
    void rejectsAnUnterminatedQuotedField() {
        assertThatThrownBy(() -> reader.read("login\n\"sara\n"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_CSV_INVALID"));
    }
}