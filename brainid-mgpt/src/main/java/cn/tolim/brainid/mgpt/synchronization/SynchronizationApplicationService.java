package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.entity.Connectors;
import cn.tolim.brainid.communal.data.app.service.ConnectorsService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchronizersService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class SynchronizationApplicationService {

    private final Map<String, ReentrantLock> executionLocks = new ConcurrentHashMap<>();

    private final ConnectorsService connectorsService;
    private final SynchroAssociationService synchroAssociationService;
    private final SynchronizersService synchronizersService;
    private final ApplicationContext applicationContext;
    private final PasswordReciprocal passwordReciprocal;
    private final AuthorizationVersionService versionService;
    private final AdminDtoMapper dtoMapper;

    public SynchronizationApplicationService(
            ConnectorsService connectorsService,
            SynchroAssociationService synchroAssociationService,
            SynchronizersService synchronizersService,
            ApplicationContext applicationContext,
            PasswordReciprocal passwordReciprocal,
            AuthorizationVersionService versionService,
            AdminDtoMapper dtoMapper) {
        this.connectorsService = connectorsService;
        this.synchroAssociationService = synchroAssociationService;
        this.synchronizersService = synchronizersService;
        this.applicationContext = applicationContext;
        this.passwordReciprocal = passwordReciprocal;
        this.versionService = versionService;
        this.dtoMapper = dtoMapper;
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
        versionService.bumpTenant(currentUser.getInstId());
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
        versionService.bumpTenant(currentUser.getInstId());
    }

    @Transactional
    public void deleteConnectors(List<String> ids, UserInfo currentUser) {
        requireSaved(connectorsService.deleteBatch(ids, currentUser.getInstId()));
        versionService.bumpTenant(currentUser.getInstId());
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
        versionService.bumpTenant(currentUser.getInstId());
    }

    @Transactional
    public void createMapping(SynchronizationViews.SyncMapping request,
                              UserInfo currentUser) {
        requireSynchronizer(String.valueOf(request.syncId()), currentUser);
        SynchroAssociation entity = dtoMapper.entity(request, SynchroAssociation.class);
        entity.setCreateTime(new Date());
        entity.setInstId(currentUser.getInstId());
        requireSaved(synchroAssociationService.insert(entity));
        versionService.bumpTenant(currentUser.getInstId());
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
        versionService.bumpTenant(currentUser.getInstId());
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
        versionService.bumpTenant(currentUser.getInstId());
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
        versionService.bumpTenant(currentUser.getInstId());
    }

    @Transactional
    public void deleteSynchronizers(List<String> ids, UserInfo currentUser) {
        requireSaved(synchronizersService.deleteBatch(ids, currentUser.getInstId()));
        versionService.bumpTenant(currentUser.getInstId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void execute(String ids, UserInfo currentUser) {
        List<String> synchronizerIds = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
        if (synchronizerIds.isEmpty()) {
            throw new ValidationException("SYNCHRONIZER_ID_REQUIRED",
                    "At least one synchronizer id is required");
        }
        List<Synchronizers> synchronizers = synchronizerIds.stream()
                .map(id -> requireSynchronizer(id, currentUser))
                .toList();
        for (Synchronizers synchronizer : synchronizers) {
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
                service.sync();
            } catch (Exception exception) {
                throw new ConflictException("SYNCHRONIZER_FAILED",
                        "Synchronizer execution failed", exception);
            } finally {
                service.setSynchronizer(null);
                lock.unlock();
            }
        }
        versionService.bumpTenant(currentUser.getInstId());
    }

    private Synchronizers requireSynchronizer(String id, UserInfo currentUser) {
        Synchronizers source = synchronizersService.get(id, currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("SYNCHRONIZER_NOT_FOUND",
                    "Synchronizer was not found: " + id);
        }
        source.setCredentials(decode(source.getCredentials()));
        return source;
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
