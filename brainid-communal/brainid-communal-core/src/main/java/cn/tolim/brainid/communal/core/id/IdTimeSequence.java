package cn.tolim.brainid.communal.core.id;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Date;

public class IdTimeSequence {
    public static final String DEFAULT_NODE_NUMBER = "01";
    private static final Logger logger = LoggerFactory.getLogger(IdTimeSequence.class);
    public static String OLD_DATETIME = "";

    public static String NODE_NUMBER = "--";
    public static int STATIC_SEQUENCE = 0;


    public static synchronized String next() {
        String currentDateTime = getSystemDateTime();
        StringBuilder sequenceNumber = new StringBuilder();
        sequenceNumber.append(currentDateTime.substring(0, 8))
                .append(getNodeNumber())
                .append(currentDateTime.substring(8))
                .append(nextSequence());
        return sequenceNumber.toString();
    }

    public static final String initNode(String nodeNumber) {
        if ("--".equals(NODE_NUMBER)) {
            if (StringUtils.isNotBlank(nodeNumber)
                    && StringUtils.length(nodeNumber) == 2) {
                NODE_NUMBER = nodeNumber;
            } else if (NODE_NUMBER.length() != 2) {
                logger.error("系统节点号必须2位");
            } else {
                NODE_NUMBER = DEFAULT_NODE_NUMBER;
            }
            logger.info("NODE_NUMBER : {}", NODE_NUMBER);
        }
        return NODE_NUMBER;
    }

    public static final String getNodeNumber() {
        return NODE_NUMBER;
    }

    private static final synchronized String nextSequence() {
        STATIC_SEQUENCE = (STATIC_SEQUENCE + 1) % 10000;
        return String.format("%04d", STATIC_SEQUENCE);
    }

    private static synchronized String getSystemDateTime() {
        String currentDateTime = (new java.text.SimpleDateFormat("yyyyMMddHHmmss")).format(new Date());
        if (!currentDateTime.equals(OLD_DATETIME)) {
            STATIC_SEQUENCE = 0;
            OLD_DATETIME = currentDateTime;
        }
        return currentDateTime;
    }
}
