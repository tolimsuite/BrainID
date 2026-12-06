package cn.tolim.brainid.mgpt.migration;

import java.util.List;

public interface JdbcSourceReader {

    List<MigrationRow> read(JdbcSourceSpec spec, String password);
}