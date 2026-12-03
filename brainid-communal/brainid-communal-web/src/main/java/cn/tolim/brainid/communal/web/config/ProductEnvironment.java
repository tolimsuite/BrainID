package cn.tolim.brainid.communal.web.config;

import cn.tolim.brainid.communal.core.util.io.PathUtils;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import org.apache.commons.lang3.ArchUtils;
import org.apache.commons.lang3.SystemUtils;
import org.apache.commons.lang3.arch.Processor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class ProductEnvironment {
    private static final Logger logger = LoggerFactory.getLogger(ProductEnvironment.class);

    ProductEnvironment() {
    }

    public static void listEnvVars() {
        logger.info(WebConstants.DELIMITER);
        logger.info("List Environment Variables ");
        Map<String, String> map = System.getenv();
        SortedSet<String> keyValueSet = new TreeSet<>();
        for (Iterator<String> itr = map.keySet().iterator(); itr.hasNext(); ) {
            String key = itr.next();
            keyValueSet.add(key);
        }
        if (logger.isTraceEnabled()) {
            for (Iterator<String> it = keyValueSet.iterator(); it.hasNext(); ) {
                String key = it.next();
                logger.trace("{}   =   {}", key, map.get(key));
            }
        }
        logger.info("APP_HOME" + "   =   {}", PathUtils.getInstance().getAppPath());

        Processor processor = ArchUtils.getProcessor();
        if (Objects.isNull(processor)) {
            processor = new Processor(Processor.Arch.UNKNOWN, Processor.Type.UNKNOWN);
        }
        logger.info("OS      : {}({} {}), version {}",
                SystemUtils.OS_NAME,
                SystemUtils.OS_ARCH,
                processor.getType(),
                SystemUtils.OS_VERSION

        );
        logger.info("COMPUTER: {}, USERNAME : {}",
                map.get("COMPUTERNAME"),
                map.get("USERNAME")
        );
        logger.info("JAVA    :");
        logger.info("{} java version {}, class {}",
                SystemUtils.JAVA_VENDOR,
                SystemUtils.JAVA_VERSION,
                SystemUtils.JAVA_CLASS_VERSION
        );
        logger.info("{} (build {}, {})",
                SystemUtils.JAVA_VM_NAME,
                SystemUtils.JAVA_VM_VERSION,
                SystemUtils.JAVA_VM_INFO
        );

        logger.info(WebConstants.DELIMITER);
        System.setProperty("nacos.logging.default.config.enabled", "false");
        System.setProperty(freemarker.log.Logger.SYSTEM_PROPERTY_NAME_LOGGER_LIBRARY, freemarker.log.Logger.LIBRARY_NAME_SLF4J);
    }
}
