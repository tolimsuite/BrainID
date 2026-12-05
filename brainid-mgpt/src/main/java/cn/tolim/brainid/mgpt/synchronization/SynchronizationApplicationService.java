package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.entity.Connectors;
import cn.tolim.brainid.communal.data.app.service.ConnectorsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpoint;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpointRepository;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpointResource;
import cn.tolim.brainid.communal.data.syncclient.SyncRunReportRepository;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchronizersService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class SynchronizationApplicationService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(SynchronizationApplicationService.class);

    private final Map<String, ReentrantLock> executionLocks = new ConcurrentHashMap<>();

    private final ConnectorsService connectorsService;
    private final SynchroAssociationService synchroAssociationService;
    private final SynchronizersService synchronizersService;
    private final ApplicationContext applicationContext;
    private final PasswordReciprocal passwordReciprocal;
    private final AdminDtoMapper dtoMapper;
    private final SyncCheckpointRepository checkpointRepository;
    private final SyncRunReportRepository reportRepository;
    private final Clock clock;

    public SynchronizationApplicationService(
            ConnectorsService connectorsService,
            SynchroAssociationService synchroAssociationService,
            SynchronizersService synchronizersService,
            ApplicationContext applicationContext,
            PasswordReciprocal passwordReciprocal,
            AdminDtoMapper dtoMapper,
            SyncCheckpointRepository checkpointRepository,
            SyncRunReportRepository reportRepository,
            Clock clock) {
        this.connectorsService = connectorsService;
        this.synchroAssociationService = synchroAssociationService;
        this.synchronizersService = synchronizersService;
        this.applicationContext = applicationContext;
        this.passwordReciprocal = passwordReciprocal;
        this.dtoMapper = dtoMapper;
        this.checkpointRepository = checkpointRepository;
        this.reportRepository = reportRepository;
        this.clock = clock;
    }

    public PageResult<SynchronizationViews.Connector> connectors(
            ConnectorQuery query, UserInfo currentUser) {
        Connectors filter = connectorFilter(query, currentUser.getInstId());
        return PageResult.from(connectorsService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        SynchronizationViews.Connector.class));
    }

    public SynchronizationViews.Connector connector(String id,
                                                    UserInfo currentUser) {
        Connectors source = connectorsService.get(id, currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("CONNECTOR_NOT_FOUND",
                    "Connector was not found");
        }
        source.setCredentials(decode(source.getCredentials()));
        return dtoMapper.view(source, SynchronizationViews.Connector.class);
    }

    @Transactional
    public void createConnector(SynchronizationViews.Connector request,
                                UserInfo currentUser) {
        Connectors entity = dtoMapper.entity(request, Connectors.class);
        entity.setInstId(currentUser.getInstId());
        entity.setCredentials(encode(entity.getCredentials()));
        requireSaved(connectorsService.insert(entity));

    }

    @Transactional
    public void updateConnector(SynchronizationViews.Connector request,
                                UserInfo currentUser) {
        if (connectorsService.get(request.id(), currentUser.getInstId()) == null) {
            throw new NotFoundException("CONNECTOR_NOT_FOUND",
                    "Connector was not found");
        }
        Connectors entity = dtoMapper.entity(request, Connectors.class);
        entity.setInstId(currentUser.getInstId());
        entity.setCredentials(encode(entity.getCredentials()));
        requireSaved(connectorsService.update(entity, currentUser.getInstId()));

    }

    @Transactional
    public void deleteConnectors(List<String> ids, UserInfo currentUser) {
        requireSaved(connectorsService.deleteBatch(ids, currentUser.getInstId()));

    }

    public List<SynchronizationViews.SyncMapping> mappings(Long syncId,
                                                           UserInfo currentUser) {
        return synchroAssociationService.findBySyncId(syncId, currentUser.getInstId())
                .stream()
                .map(source -> dtoMapper.view(source,
                        SynchronizationViews.SyncMapping.class))
                .toList();
    }

    public SynchronizationViews.SyncMapping mapping(Long id, UserInfo currentUser) {
        SynchroAssociation source = synchroAssociationService.get(
                String.valueOf(id), currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("SYNC_MAPPING_NOT_FOUND",
                    "Synchronization mapping was not found");
        }
        return dtoMapper.view(source, SynchronizationViews.SyncMapping.class);
    }

    @Transactional
    public void deleteMapping(Long id, UserInfo currentUser) {
        requireSaved(synchroAssociationService.delete(
                String.valueOf(id), currentUser.getInstId()));

    }

    @Transactional
    public void createMapping(SynchronizationViews.SyncMapping request,
                              UserInfo currentUser) {
        requireSynchronizer(String.valueOf(request.syncId()), currentUser);
        SynchroAssociation entity = dtoMapper.entity(request, SynchroAssociation.class);
        entity.setCreateTime(new Date());
        entity.setInstId(currentUser.getInstId());
        requireSaved(synchroAssociationService.insert(entity));

    }

    @Transactional
    public void updateMapping(SynchronizationViews.SyncMapping request,
                              UserInfo currentUser) {
        if (synchroAssociationService.get(
                String.valueOf(request.id()), currentUser.getInstId()) == null) {
            throw new NotFoundException("SYNC_MAPPING_NOT_FOUND",
                    "Synchronization mapping was not found");
        }
        requireSynchronizer(String.valueOf(request.syncId()), currentUser);
        SynchroAssociation entity = dtoMapper.entity(request, SynchroAssociation.class);
        entity.setUpdateTime(new Date());
        entity.setInstId(currentUser.getInstId());
        requireSaved(synchroAssociationService.update(
                entity, currentUser.getInstId()));

    }

    public PageResult<SynchronizationViews.Synchronizer> synchronizers(
            SynchronizerQuery query, UserInfo currentUser) {
        Synchronizers filter = synchronizerFilter(query, currentUser.getInstId());
        return PageResult.from(synchronizersService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        SynchronizationViews.Synchronizer.class));
    }

    private Connectors connectorFilter(ConnectorQuery query, String instId) {
        Connectors filter = new Connectors();
        filter.setId(query.id());
        filter.setConnName(query.connName());
        filter.setScheduler(query.scheduler());
        filter.setProviderUrl(query.providerUrl());
        filter.setPrincipal(query.principal());
        filter.setStatus(query.status());
        filter.setInstId(instId);
        applyPage(filter, query.pageNumber(), query.pageSize(),
                query.startRow(), query.rows(), query.sortKey(), query.sortOrder());
        return filter;
    }

    private Synchronizers synchronizerFilter(SynchronizerQuery query, String instId) {
        Synchronizers filter = new Synchronizers();
        filter.setId(query.id());
        filter.setName(query.name());
        filter.setSourceType(query.sourceType());
        filter.setStatus(query.status());
        filter.setService(query.service());
        filter.setInstId(instId);
        applyPage(filter, query.pageNumber(), query.pageSize(),
                query.startRow(), query.rows(), query.sortKey(), query.sortOrder());
        return filter;
    }

    private void applyPage(cn.tolim.brainid.communal.data.jpa.entity.JpaPage page,
                           Integer pageNumber,
                           Integer pageSize,
                           Integer startRow,
                           Integer rows,
                           String sortKey,
                           String sortOrder) {
        if (pageSize != null && pageSize > 0) {
            page.setPageSize(pageSize);
        }
        if (pageNumber != null && pageNumber > 0) {
            page.setPageNumber(pageNumber);
        }
        if (startRow != null && startRow > 0) {
            page.setStartRow(startRow);
        }
        if (rows != null && rows > 0) {
            page.setRows(rows);
        }
        page.setSortKey(sortKey);
        page.setSortOrder(sortOrder);
    }

    public SynchronizationViews.Synchronizer synchronizer(String id,
                                                          UserInfo currentUser) {
        Synchronizers source = synchronizersService.get(id, currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("SYNCHRONIZER_NOT_FOUND",
                    "Synchronizer was not found");
        }
        source.setCredentials(decode(source.getCredentials()));
        return dtoMapper.view(source, SynchronizationViews.Synchronizer.class);
    }

    @Transactional
    public void createSynchronizer(SynchronizationViews.Synchronizer request,
                                   UserInfo currentUser) {
        Synchronizers entity = dtoMapper.entity(request, Synchronizers.class);
        entity.setInstId(currentUser.getInstId());
        entity.setCredentials(encode(entity.getCredentials()));
        requireSaved(synchronizersService.insert(entity));

    }

    @Transactional
    public void updateSynchronizer(SynchronizationViews.Synchronizer request,
                                   UserInfo currentUser) {
        if (synchronizersService.get(request.id(), currentUser.getInstId()) == null) {
            throw new NotFoundException("SYNCHRONIZER_NOT_FOUND",
                    "Synchronizer was not found");
        }
        Synchronizers entity = dtoMapper.entity(request, Synchronizers.class);
        entity.setInstId(currentUser.getInstId());
        entity.setCredentials(encode(entity.getCredentials()));
        requireSaved(synchronizersService.update(entity, currentUser.getInstId()));

    }

    @Transactional
    public void deleteSynchronizers(List<String> ids, UserInfo currentUser) {
        requireSaved(synchronizersService.deleteBatch(ids, currentUser.getInstId()));

    }

    @Transactional(rollbackFor = Exception.class)
    public SynchronizationViews.SyncRunResponse execute(String ids, String mode,
                                                        UserInfo currentUser) {
        SyncMode syncMode = parseMode(mode);
        List<SynchronizationViews.SynchronizerRun> runs = new ArrayList<>();
        for (String id : parseSynchronizerIds(ids)) {
            runs.add(runSynchronizer(requireSynchronizer(id, currentUser), syncMode));
        }
        return new SynchronizationViews.SyncRunResponse(runs);
    }

    public void runRealtimeIncremental() {
        for (Synchronizers synchronizer : synchronizersService.find("status = '1'")) {
            try {
                runSynchronizer(loadSynchronizer(synchronizer.getId(),
                        synchronizer.getInstId()), SyncMode.INCREMENTAL);
            } catch (Exception exception) {
                LOGGER.warn("Realtime incremental synchronization failed for synchronizer {}",
                        synchronizer.getId(), exception);
            }
        }
    }

    public SynchronizationViews.SyncCheckpointList checkpoints(String synchronizerId,
                                                               UserInfo currentUser) {
        requireSynchronizer(synchronizerId, currentUser);
        List<SynchronizationViews.SyncCheckpointView> checkpoints =
                checkpointRepository.list(currentUser.getInstId(), synchronizerId)
                        .stream()
                        .map(SynchronizationApplicationService::checkpointView)
                        .toList();
        return new SynchronizationViews.SyncCheckpointList(synchronizerId, checkpoints);
    }

    public void deleteCheckpoint(String synchronizerId, String resource,
                                 UserInfo currentUser) {
        requireSynchronizer(synchronizerId, currentUser);
        SyncCheckpointResource checkpointResource = parseCheckpointResource(resource);
        if (!checkpointRepository.delete(currentUser.getInstId(),
                synchronizerId, checkpointResource)) {
            throw new NotFoundException("SYNC_CHECKPOINT_NOT_FOUND",
                    "Synchronization checkpoint was not found: " + resource);
        }
    }

    private SynchronizationViews.SynchronizerRun runSynchronizer(
            Synchronizers synchronizer, SyncMode mode) {
        String serviceName = synchronizer.getService();
        ISynchronizerService service = resolveService(serviceName);
        ReentrantLock lock = executionLocks.computeIfAbsent(
                serviceName, ignored -> new ReentrantLock());
        if (!lock.tryLock()) {
            throw new ConflictException("SYNCHRONIZER_RUNNING",
                    "Synchronizer execution is already running: " + serviceName);
        }
        try {
            service.setSynchronizer(synchronizer);
            service.setSyncMode(mode);
            service.setIncrementalCheckpoint(mode == SyncMode.INCREMENTAL
                    ? checkpointValue(synchronizer, SyncCheckpointResource.USERS) : null);
            Instant startedAt = clock.instant();
            long usersBefore = mode == SyncMode.MIGRATION
                    ? reportRepository.countUsers(synchronizer.getInstId()) : 0L;
            long groupsBefore = mode == SyncMode.MIGRATION
                    ? reportRepository.countGroups(synchronizer.getInstId()) : 0L;
            service.sync();
            Instant finishedAt = clock.instant();
            String checkpoint = saveCheckpoints(service, synchronizer, mode, startedAt, finishedAt);
            SynchronizationViews.MigrationReport report = mode == SyncMode.MIGRATION
                    ? migrationReport(synchronizer, startedAt, finishedAt,
                    usersBefore, groupsBefore)
                    : null;
            return new SynchronizationViews.SynchronizerRun(
                    synchronizer.getId(), mode.name(), checkpoint, report);
        } catch (Exception exception) {
            throw new ConflictException("SYNCHRONIZER_FAILED",
                    "Synchronizer execution failed", exception);
        } finally {
            // the shared bean also serves the cron job, which keeps the full synchronization
            service.setSyncMode(SyncMode.FULL);
            service.setIncrementalCheckpoint(null);
            service.setSynchronizer(null);
            lock.unlock();
        }
    }

    private String saveCheckpoints(ISynchronizerService service, Synchronizers synchronizer,
                                   SyncMode mode, Instant startedAt, Instant finishedAt) {
        if (mode == SyncMode.MIGRATION) {
            // A migration reads the whole directory, so it must not move the incremental positions.
            return null;
        }
        String instId = synchronizer.getInstId();
        String syncId = synchronizer.getId();
        String usersCheckpoint = mode == SyncMode.INCREMENTAL
                ? service.checkpointAfterRun() : null;
        // A provider without a delta position falls back to a full run, which only saw rows that
        // existed when the run started, so the start instant is the next safe resume point.
        String usersValue = StringUtils.isNotBlank(usersCheckpoint)
                ? usersCheckpoint : startedAt.toString();
        checkpointRepository.save(instId, syncId, SyncCheckpointResource.USERS,
                usersValue, finishedAt);
        checkpointRepository.save(instId, syncId, SyncCheckpointResource.ORGS,
                startedAt.toString(), finishedAt);
        return usersValue;
    }

    private SynchronizationViews.MigrationReport migrationReport(
            Synchronizers synchronizer, Instant startedAt, Instant finishedAt,
            long usersBefore, long groupsBefore) {
        String instId = synchronizer.getInstId();
        long usersAfter = reportRepository.countUsers(instId);
        long groupsAfter = reportRepository.countGroups(instId);
        long processed = reportRepository.countProcessedObjects(
                instId, synchronizer.getId(), startedAt);
        int created = (int) Math.max(0L,
                usersAfter - usersBefore + groupsAfter - groupsBefore);
        // migration only upserts, so every processed object that was not created was updated
        int updated = (int) Math.max(0L, processed - created);
        int skipped = 0;
        int failed = 0;
        reportRepository.recordMigrationSummary(instId, synchronizer.getId(),
                synchronizer.getName(), created, updated, skipped, failed, finishedAt);
        return new SynchronizationViews.MigrationReport(created, updated, skipped, failed);
    }

    private String checkpointValue(Synchronizers synchronizer,
                                   SyncCheckpointResource resource) {
        SyncCheckpoint checkpoint = checkpointRepository.find(
                synchronizer.getInstId(), synchronizer.getId(), resource);
        return checkpoint == null ? null : checkpoint.lastValue();
    }

    private static SynchronizationViews.SyncCheckpointView checkpointView(
            SyncCheckpoint checkpoint) {
        return new SynchronizationViews.SyncCheckpointView(
                checkpoint.id(),
                checkpoint.resource().name(),
                checkpoint.lastValue(),
                checkpoint.updateDate());
    }

    private List<String> parseSynchronizerIds(String ids) {
        List<String> synchronizerIds = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
        if (synchronizerIds.isEmpty()) {
            throw new ValidationException("SYNCHRONIZER_ID_REQUIRED",
                    "At least one synchronizer id is required");
        }
        return synchronizerIds;
    }

    private static SyncMode parseMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return SyncMode.FULL;
        }
        try {
            return SyncMode.valueOf(mode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SYNC_MODE_INVALID",
                    "Unsupported synchronization mode: " + mode, exception);
        }
    }

    private static SyncCheckpointResource parseCheckpointResource(String resource) {
        try {
            return SyncCheckpointResource.valueOf(resource.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SYNC_CHECKPOINT_RESOURCE_INVALID",
                    "Unsupported synchronization checkpoint resource: " + resource,
                    exception);
        }
    }

    private Synchronizers loadSynchronizer(String id, String instId) {
        Synchronizers source = synchronizersService.get(id, instId);
        if (source == null) {
            throw new NotFoundException("SYNCHRONIZER_NOT_FOUND",
                    "Synchronizer was not found: " + id);
        }
        source.setCredentials(decode(source.getCredentials()));
        return source;
    }

    private Synchronizers requireSynchronizer(String id, UserInfo currentUser) {
        return loadSynchronizer(id, currentUser.getInstId());
    }

    private ISynchronizerService resolveService(String serviceName) {
        if (StringUtils.isBlank(serviceName)
                || !applicationContext.containsBean(serviceName)) {
            throw new NotFoundException("SYNCHRONIZER_SERVICE_NOT_FOUND",
                    "Synchronizer service was not found: " + serviceName);
        }
        return applicationContext.getBean(serviceName, ISynchronizerService.class);
    }

    private String decode(String value) {
        return StringUtils.isBlank(value) ? value : passwordReciprocal.decoder(value);
    }

    private String encode(String value) {
        return StringUtils.isBlank(value) ? value : passwordReciprocal.encode(value);
    }

    private void requireSaved(boolean saved) {
        if (!saved) {
            throw new ConflictException("SYNC_CONFIG_SAVE_FAILED",
                    "Synchronization configuration could not be saved");
        }
    }

}