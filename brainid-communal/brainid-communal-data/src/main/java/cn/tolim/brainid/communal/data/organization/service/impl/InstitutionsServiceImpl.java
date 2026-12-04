package cn.tolim.brainid.communal.data.organization.service.impl;

import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.mapper.InstitutionsMapper;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;


@Repository
public class InstitutionsServiceImpl extends JpaServiceImpl<InstitutionsMapper, Institutions, String> implements InstitutionsService {
    protected static final Cache<String, Institutions> institutionsStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(60, TimeUnit.MINUTES)
                    .build();
    static final Logger _logger = LoggerFactory.getLogger(InstitutionsServiceImpl.class);
    private static final String DEFAULT_INSTID = "1";

    @Override
    public Institutions findByDomain(String domain) {
        return getMapper().findByDomain(domain);
    }

    @Override
    public Institutions get(String instIdOrDomain) {
        _logger.trace(" instId {}", instIdOrDomain);
        Institutions inst = getByDomain(instIdOrDomain);
        if (inst == null) {
            inst = getByDomain(DEFAULT_INSTID);
            if (inst != null) {
                institutionsStore.put(instIdOrDomain, inst);
            }
        }
        return inst;
    }

    private Institutions getByDomain(String instIdOrDomain) {
        _logger.trace(" instId {}", instIdOrDomain);
        Institutions inst = institutionsStore.getIfPresent(instIdOrDomain);
        if (inst == null) {
            Institutions institution = findByDomain(instIdOrDomain);
            if (institution != null) {
                inst = institution;
                cacheAlias(inst.getDomain(), inst);
                cacheAlias(inst.getConsoleDomain(), inst);
                cacheAlias(inst.getId(), inst);
            }
        }

        return inst;
    }

    private static void cacheAlias(String alias, Institutions inst) {
        if (alias != null && !alias.isBlank()) {
            institutionsStore.put(alias, inst);
        }
    }

    @Override
    public void clearInstitutionsCache(String instIdOrDomain) {
        _logger.debug("clearInstitutionsCache instIdOrDomain: {}", instIdOrDomain);

        Institutions inst = institutionsStore.getIfPresent(instIdOrDomain);

        if (inst == null) {
            inst = findByDomain(instIdOrDomain);
        }

        if (inst != null) {
            // Invalidate every alias so a cached organization cannot survive an update.
            invalidateAlias(inst.getDomain());
            invalidateAlias(inst.getConsoleDomain());
            invalidateAlias(inst.getId());
            _logger.debug("Cleared cache for domain: {}, consoleDomain: {}, id: {}",
                    inst.getDomain(), inst.getConsoleDomain(), inst.getId());
        }

        institutionsStore.invalidate(instIdOrDomain);
    }

    private static void invalidateAlias(String alias) {
        if (alias != null && !alias.isBlank()) {
            institutionsStore.invalidate(alias);
        }
    }

}
