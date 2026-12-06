package cn.tolim.brainid.communal.data.idm.userops;

import java.util.List;
import java.util.function.Consumer;

public interface UserExportRepository {

    void stream(UserExportCriteria criteria, List<UserExportColumn> columns,
                Consumer<String[]> rowConsumer);
}