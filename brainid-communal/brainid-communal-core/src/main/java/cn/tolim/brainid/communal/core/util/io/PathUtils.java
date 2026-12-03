package cn.tolim.brainid.communal.core.util.io;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Paths;

public class PathUtils {
    static final Logger _logger = LoggerFactory.getLogger(PathUtils.class);
    static PathUtils instance = null;
    String appPath;

    public PathUtils() {
        appPath = System.getProperty("user.dir");
        if (StringUtils.isBlank(appPath)) {
            appPath = Paths.get("").toAbsolutePath().toString();
        }
        System.setProperty("APP_PATH", appPath);
        _logger.trace("PathUtils  App   Path  : {} ", appPath);
    }

    public static synchronized PathUtils getInstance() {
        if (instance == null) {
            instance = new PathUtils();
            PathUtils._logger.trace("getInstance()" + " new PathUtils instance");
        }
        return instance;
    }

    public String getAppPath() {
        return appPath;
    }
}
