package cn.tolim.brainid.mgt.monitor.service;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.sun.management.OperatingSystemMXBean;
import org.springframework.scheduling.annotation.Scheduled;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;

public final class HostMetricsSampler {

    private static final int CAPACITY = 120;
    private static final long SAMPLE_INTERVAL_MILLIS = 30_000L;

    private final CentralProcessor processor;
    private final GlobalMemory memory;
    private final HardwareAbstractionLayer hardware;
    private final Deque<HostSample> samples = new ArrayDeque<>();

    private long[] previousTicks;
    private long previousNetworkIn;
    private long previousNetworkOut;
    private long previousDiskRead;
    private long previousDiskWrite;
    private long previousSampleAt;
    private volatile HostSample latest;

    public HostMetricsSampler() {
        SystemInfo systemInfo = new SystemInfo();
        this.hardware = systemInfo.getHardware();
        this.processor = hardware.getProcessor();
        this.memory = hardware.getMemory();
        this.previousTicks = processor.getSystemCpuLoadTicks();
        this.previousNetworkIn = networkIn();
        this.previousNetworkOut = networkOut();
        this.previousDiskRead = diskRead();
        this.previousDiskWrite = diskWrite();
        this.previousSampleAt = System.currentTimeMillis();
        this.latest = new HostSample(Instant.now(), 0, 0, 0, 0, 0, memoryPercent(), 0, 0, 0, 0);
    }

    @Scheduled(fixedRate = SAMPLE_INTERVAL_MILLIS, initialDelay = SAMPLE_INTERVAL_MILLIS)
    public void sample() {
        long now = System.currentTimeMillis();
        long elapsed = Math.max(now - previousSampleAt, 1);

        long[] ticks = processor.getSystemCpuLoadTicks();
        long[] deltas = new long[ticks.length];
        for (int index = 0; index < ticks.length; index += 1) {
            deltas[index] = Math.max(ticks[index] - previousTicks[index], 0);
        }
        previousTicks = ticks;
        long totalTicks = 0;
        for (long delta : deltas) {
            totalTicks += delta;
        }
        double user = percent(deltas, totalTicks, CentralProcessor.TickType.USER, CentralProcessor.TickType.NICE);
        double system = percent(
                deltas, totalTicks, CentralProcessor.TickType.SYSTEM,
                CentralProcessor.TickType.IRQ, CentralProcessor.TickType.SOFTIRQ);
        double wait = percent(deltas, totalTicks, CentralProcessor.TickType.IOWAIT);
        double processLoad = processCpuLoad();
        double process = processLoad < 0 ? 0 : processLoad * 100;
        double cpu = Math.min(user + system + wait, 100);

        long networkInTotal = networkIn();
        long networkOutTotal = networkOut();
        long diskReadTotal = diskRead();
        long diskWriteTotal = diskWrite();
        double networkInRate = rate(networkInTotal, previousNetworkIn, elapsed);
        double networkOutRate = rate(networkOutTotal, previousNetworkOut, elapsed);
        double diskReadRate = rate(diskReadTotal, previousDiskRead, elapsed);
        double diskWriteRate = rate(diskWriteTotal, previousDiskWrite, elapsed);
        previousNetworkIn = networkInTotal;
        previousNetworkOut = networkOutTotal;
        previousDiskRead = diskReadTotal;
        previousDiskWrite = diskWriteTotal;
        previousSampleAt = now;

        HostSample sample = new HostSample(
                Instant.now(), cpu, user, system, wait, process, memoryPercent(),
                networkInRate, networkOutRate, diskReadRate, diskWriteRate);
        synchronized (samples) {
            samples.addLast(sample);
            while (samples.size() > CAPACITY) {
                samples.removeFirst();
            }
        }
        latest = sample;
    }

    public HostSample latest() {
        return latest;
    }

    public List<HostSample> trend() {
        synchronized (samples) {
            return new ArrayList<>(samples);
        }
    }

    private double memoryPercent() {
        long total = memory.getTotal();
        return total <= 0 ? 0 : (total - memory.getAvailable()) * 100.0 / total;
    }

    private static double processCpuLoad() {
        var bean = ManagementFactory.getOperatingSystemMXBean();
        return bean instanceof OperatingSystemMXBean osBean ? osBean.getProcessCpuLoad() : 0;
    }

    private long networkIn() {
        long total = 0;
        for (var networkInterface : hardware.getNetworkIFs()) {
            networkInterface.updateAttributes();
            total += networkInterface.getBytesRecv();
        }
        return total;
    }

    private long networkOut() {
        long total = 0;
        for (var networkInterface : hardware.getNetworkIFs()) {
            networkInterface.updateAttributes();
            total += networkInterface.getBytesSent();
        }
        return total;
    }

    private long diskRead() {
        long total = 0;
        for (var store : hardware.getDiskStores()) {
            total += store.getReadBytes();
        }
        return total;
    }

    private long diskWrite() {
        long total = 0;
        for (var store : hardware.getDiskStores()) {
            total += store.getWriteBytes();
        }
        return total;
    }

    private static double percent(long[] deltas, long total, CentralProcessor.TickType... types) {
        if (total <= 0) {
            return 0;
        }
        long sum = 0;
        for (CentralProcessor.TickType type : types) {
            sum += deltas[type.getIndex()];
        }
        return sum * 100.0 / total;
    }

    private static double rate(long current, long previous, long elapsedMillis) {
        return Math.max(current - previous, 0) * 1000.0 / elapsedMillis;
    }

    public record HostSample(
            Instant time,
            double cpuPercent,
            double cpuUserPercent,
            double cpuSystemPercent,
            double cpuWaitPercent,
            double processCpuPercent,
            double memoryPercent,
            double networkInBytesPerSecond,
            double networkOutBytesPerSecond,
            double diskReadBytesPerSecond,
            double diskWriteBytesPerSecond) {
    }
}