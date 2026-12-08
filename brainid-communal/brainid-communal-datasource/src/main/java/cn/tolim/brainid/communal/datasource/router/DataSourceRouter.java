package cn.tolim.brainid.communal.datasource.router;

import java.util.Optional;

public interface DataSourceRouter {

    Optional<String> currentRoute();
}