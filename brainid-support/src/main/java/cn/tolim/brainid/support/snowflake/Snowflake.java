package cn.tolim.brainid.support.snowflake;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.i18n.Messages;
import java.net.NetworkInterface;
import java.time.Instant;
import java.util.Enumeration;

public class Snowflake {

  private static final int UNUSED_BITS = 1;
  private static final int EPOCH_BITS = 41;
  private static final int NODE_ID_BITS = 10;
  private static final int SEQUENCE_BITS = 12;

  private static final long MAX_NODE_ID = (1L << NODE_ID_BITS) - 1;
  private static final long MAX_SEQUENCE = (1L << SEQUENCE_BITS) - 1;

  private static final long DEFAULT_CUSTOM_EPOCH = 1420070400000L;

  private final long nodeId;
  private final long customEpoch;

  private volatile long lastTimestamp = -1L;
  private volatile long sequence = 0L;

  public Snowflake(long nodeId, long customEpoch) {
    if (nodeId < 0 || nodeId > MAX_NODE_ID) {
      throw new IllegalArgumentException(
          Messages.get("error.support.snowflake.node_id_out_of_range", 0, MAX_NODE_ID));
    }
    this.nodeId = nodeId;
    this.customEpoch = customEpoch;
  }

  public Snowflake(long nodeId) {
    this(nodeId, DEFAULT_CUSTOM_EPOCH);
  }

  public Snowflake() {
    this.nodeId = createNodeId();
    this.customEpoch = DEFAULT_CUSTOM_EPOCH;
  }

  public synchronized long nextId() {
    long currentTimestamp = timestamp();

    if (currentTimestamp < lastTimestamp) {
      throw new IllegalStateException(Messages.get("error.support.snowflake.invalid_system_clock"));
    }

    if (currentTimestamp == lastTimestamp) {
      sequence = (sequence + 1) & MAX_SEQUENCE;
      if (sequence == 0) {

        currentTimestamp = waitNextMillis(currentTimestamp);
      }
    } else {

      sequence = 0;
    }

    lastTimestamp = currentTimestamp;

    return currentTimestamp << (NODE_ID_BITS + SEQUENCE_BITS)
        | (nodeId << SEQUENCE_BITS)
        | sequence;
  }

  private long timestamp() {
    return Instant.now().toEpochMilli() - customEpoch;
  }

  private long waitNextMillis(long currentTimestamp) {
    while (currentTimestamp == lastTimestamp) {
      currentTimestamp = timestamp();
    }
    return currentTimestamp;
  }

  private long createNodeId() {
    long nodeId;
    try {
      StringBuilder sb = new StringBuilder();
      Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
      while (networkInterfaces.hasMoreElements()) {
        NetworkInterface networkInterface = networkInterfaces.nextElement();
        byte[] mac = networkInterface.getHardwareAddress();
        if (mac != null) {
          for (byte macPort : mac) {
            sb.append(String.format("%02X", macPort));
          }
        }
      }
      nodeId = sb.toString().hashCode();
    } catch (Exception ex) {
      nodeId = CryptoFacade.randomInt();
    }
    nodeId = nodeId & MAX_NODE_ID;
    return nodeId;
  }

  public long[] parse(long id) {
    long maskNodeId = ((1L << NODE_ID_BITS) - 1) << SEQUENCE_BITS;
    long maskSequence = (1L << SEQUENCE_BITS) - 1;

    long timestamp = (id >> (NODE_ID_BITS + SEQUENCE_BITS)) + customEpoch;
    long nodeId = (id & maskNodeId) >> SEQUENCE_BITS;
    long sequence = id & maskSequence;

    return new long[] {timestamp, nodeId, sequence};
  }

  @Override
  public String toString() {
    return "Snowflake Settings [EPOCH_BITS="
        + EPOCH_BITS
        + ", NODE_ID_BITS="
        + NODE_ID_BITS
        + ", SEQUENCE_BITS="
        + SEQUENCE_BITS
        + ", CUSTOM_EPOCH="
        + customEpoch
        + ", NodeId="
        + nodeId
        + "]";
  }
}
