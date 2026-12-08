package cn.tolim.brainid.mgt.monitor.service;

import java.lang.management.ClassLoadingMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Properties;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import cn.tolim.brainid.mgt.monitor.service.HostMetricsSampler.HostSample;
import cn.tolim.brainid.mgt.monitor.web.HostCpuMetrics;
import cn.tolim.brainid.mgt.monitor.web.HostDiskMetrics;
import cn.tolim.brainid.mgt.monitor.web.HostHardwareInfo;
import cn.tolim.brainid.mgt.monitor.web.HostJvmMetrics;
import cn.tolim.brainid.mgt.monitor.web.HostMemoryMetrics;
import cn.tolim.brainid.mgt.monitor.web.HostOverviewResponse;
import cn.tolim.brainid.mgt.monitor.web.HostTrendPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import oshi.SystemInfo;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;

public final class HostMonitorService {

    private static final Logger log = LoggerFactory.getLogger(HostMonitorService.class);

    private final HostMetricsSampler sampler;
    private final DataSource dataSource;
    private final StringRedisTemplate redisTemplate;
    private final SystemInfo systemInfo = new SystemInfo();

    public HostMonitorService(
            HostMetricsSampler sampler, DataSource dataSource, StringRedisTemplate redisTemplate) {
        this.sampler = sampler;
        this.dataSource = dataSource;
        this.redisTemplate = redisTemplate;
    }

    public HostOverviewResponse host() {
        OperatingSystem operatingSystem = systemInfo.getOperatingSystem();
        var hardware = systemInfo.getHardware();
        var memory = hardware.getMemory();
        var processor = hardware.getProcessor();
        HostSample sample = sampler.latest();

        OSFileStore root = rootStore(operatingSystem);
        long diskTotal = root == null ? 0 : root.getTotalSpace();
        long diskUsable = root == null ? 0 : root.getUsableSpace();
        long diskUsed = Math.max(diskTotal - diskUsable, 0);

        long memoryTotal = memory.getTotal();
        long memoryAvailable = memory.getAvailable();
        double memoryPercent = memoryTotal <= 0
                ? 0
                : (memoryTotal - memoryAvailable) * 100.0 / memoryTotal;
        double diskPercent = diskTotal <= 0 ? 0 : diskUsed * 100.0 / diskTotal;

        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memoryBean.getHeapMemoryUsage();
        long heapMax = heap.getMax() > 0 ? heap.getMax() : heap.getCommitted();
        long metaspace = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(pool -> pool.getType() == MemoryType.NON_HEAP && "Metaspace".equals(pool.getName()))
                .mapToLong(pool -> pool.getUsage().getUsed())
                .findFirst()
                .orElse(0);
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        ClassLoadingMXBean classBean = ManagementFactory.getClassLoadingMXBean();
        long gcCount = 0;
        long gcTime = 0;
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector.getCollectionCount() > 0) {
                gcCount += collector.getCollectionCount();
            }
            if (collector.getCollectionTime() > 0) {
                gcTime += collector.getCollectionTime();
            }
        }

        HikariDataSource hikari = hikariDataSource();
        HikariPoolMXBean pool = hikari.getHikariPoolMXBean();
        Long redisMemory = null;
        Double redisHitRate = null;
        Properties redisInfo = redisInfo();
        if (redisInfo != null) {
            redisMemory = parseLong(redisInfo.getProperty("used_memory"));
            Long hits = parseLong(redisInfo.getProperty("keyspace_hits"));
            Long misses = parseLong(redisInfo.getProperty("keyspace_misses"));
            if (hits != null && misses != null && hits + misses > 0) {
                redisHitRate = hits * 100.0 / (hits + misses);
            }
        }

        HostJvmMetrics jvm = new HostJvmMetrics(
                heap.getUsed(),
                heapMax,
                heap.getCommitted(),
                memoryBean.getNonHeapMemoryUsage().getUsed(),
                metaspace,
                classBean.getLoadedClassCount(),
                threadBean.getThreadCount(),
                threadBean.getDaemonThreadCount(),
                gcCount,
                gcTime,
                System.getProperty("java.version"),
                runtime.getVmName(),
                Instant.ofEpochMilli(runtime.getStartTime()));

        HostHardwareInfo host = new HostHardwareInfo(
                operatingSystem.getNetworkParams().getHostName(),
                operatingSystem.getFamily(),
                operatingSystem.getVersionInfo().toString(),
                System.getProperty("os.arch"),
                processor.getProcessorIdentifier().getName(),
                processor.getPhysicalProcessorCount(),
                processor.getLogicalProcessorCount(),
                memoryTotal,
                memoryTotal - memoryAvailable,
                memory.getVirtualMemory().getSwapTotal(),
                memory.getVirtualMemory().getSwapUsed(),
                diskTotal,
                diskUsed,
                pool.getActiveConnections(),
                pool.getIdleConnections(),
                hikari.getMaximumPoolSize(),
                redisMemory,
                redisHitRate);

        List<HostTrendPoint> trend = sampler.trend().stream()
                .map(point -> new HostTrendPoint(
                        point.time(),
                        point.cpuPercent(),
                        point.memoryPercent(),
                        Math.round(point.networkInBytesPerSecond()),
                        Math.round(point.networkOutBytesPerSecond())))
                .toList();

        return new HostOverviewResponse(
                runtime.getUptime() / 1000,
                ProcessHandle.allProcesses().count(),
                memoryAvailable,
                diskUsable,
                Math.round(sample.diskReadBytesPerSecond()),
                Math.round(sample.diskWriteBytesPerSecond()),
                Math.round(sample.networkInBytesPerSecond()),
                Math.round(sample.networkOutBytesPerSecond()),
                new HostCpuMetrics(
                        sample.cpuPercent(),
                        sample.cpuUserPercent(),
                        sample.cpuSystemPercent(),
                        sample.cpuWaitPercent(),
                        sample.processCpuPercent()),
                new HostMemoryMetrics(memoryTotal, memoryAvailable, memoryPercent),
                new HostDiskMetrics(diskTotal, diskUsable, diskPercent),
                jvm,
                host,
                trend);
    }

    private HikariDataSource hikariDataSource() {
        try {
            return dataSource.unwrap(HikariDataSource.class);
        } catch (SQLException e) {
            throw new IllegalStateException("cannot read the database pool metrics", e);
        }
    }

    private Properties redisInfo() {
        try {
            return redisTemplate.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info());
        } catch (RuntimeException e) {
            log.warn("cannot read redis info for the host board", e);
            return null;
        }
    }

    private static OSFileStore rootStore(OperatingSystem operatingSystem) {
        List<OSFileStore> stores = operatingSystem.getFileSystem().getFileStores();
        return stores.stream()
                .filter(store -> "/".equals(store.getMount()))
                .findFirst()
                .orElse(stores.isEmpty() ? null : stores.get(0));
    }

    private static Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}