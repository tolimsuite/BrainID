package cn.tolim.brainid.communal.authentication.social.oauth.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Deprecated
public final class Log {

    private static final Logger LOGGER = LoggerFactory.getLogger(Log.class);

    private Log() {
    }

    public static void debug(String msg) {
        debug(msg, null);
    }

    public static void warn(String msg) {
        warn(msg, null);
    }

    public static void error(String msg) {
        error(msg, null);
    }

    public static void debug(String msg, Throwable throwable) {
        if (isEnabled(Level.DEBUG)) {
            LOGGER.debug(msg, throwable);
        }
    }

    public static void warn(String msg, Throwable throwable) {
        if (isEnabled(Level.WARN)) {
            LOGGER.warn(msg, throwable);
        }
    }

    public static void error(String msg, Throwable throwable) {
        if (isEnabled(Level.ERROR)) {
            LOGGER.error(msg, throwable);
        }
    }

    private static boolean isEnabled(Level level) {
        return Config.enable && level.getLevelNum() >= Config.level.getLevelNum();
    }

    public enum Level {
        DEBUG(10),
        WARN(30),
        ERROR(40);

        private final int levelNum;

        Level(int levelNum) {
            this.levelNum = levelNum;
        }

        public int getLevelNum() {
            return levelNum;
        }
    }

    public static final class Config {

        public static Level level = Level.DEBUG;
        public static boolean enable = true;

        private Config() {
        }
    }
}
