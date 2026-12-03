package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AccountApplicationService {

    private static final String MASK = "********";

    private final AccountsService accountsService;
    private final HistorySystemLogsService systemLogs;
    private final AdminDtoMapper dtoMapper;
    private final PasswordReciprocal passwordReciprocal;

    public AccountApplicationService(AccountsService accountsService,
                                     HistorySystemLogsService systemLogs,
                                     AdminDtoMapper dtoMapper,
                                     PasswordReciprocal passwordReciprocal) {
        this.accountsService = accountsService;
        this.systemLogs = systemLogs;
        this.dtoMapper = dtoMapper;
        this.passwordReciprocal = passwordReciprocal;
    }

    @Transactional(readOnly = true)
    public PageResult<AccountView> fetch(AccountQuery query, UserInfo currentUser) {
        Accounts entity = toEntity(query);
        entity.setInstId(currentUser.getInstId());
        JpaPageResults<Accounts> results = accountsService.fetchPageResults(entity);
        return PageResult.from(results, this::view);
    }

    @Transactional(readOnly = true)
    public boolean exists(AccountQuery query, UserInfo currentUser) {
        Accounts entity = toEntity(query);
        entity.setInstId(currentUser.getInstId());
        List<Accounts> accounts = accountsService.query(entity);
        return accounts != null && !accounts.isEmpty();
    }

    @Transactional(readOnly = true)
    public AccountView get(String id, UserInfo currentUser) {
        Accounts account = accountsService.get(id, currentUser.getInstId());
        if (account == null) {
            throw new NotFoundException("ACCOUNT_NOT_FOUND", "Account was not found: " + id);
        }
        return view(account);
    }

    @Transactional
    public void create(AccountView request, UserInfo currentUser) {
        Accounts account = entity(request);
        account.setId(WebContext.genId());
        account.setInstId(currentUser.getInstId());
        if (request.status() == null) {
            account.setStatus(1);
        }
        if (isSecretSupplied(account.getRelatedPassword())) {
            account.setRelatedPassword(
                    passwordReciprocal.encode(account.getRelatedPassword()));
        } else {
            account.setRelatedPassword(null);
        }
        if (!accountsService.insert(account)) {
            throw new ValidationException("ACCOUNT_CREATE_FAILED",
                    "Account could not be created");
        }
        systemLogs.insert(ConstsEntryType.ACCOUNT, account, ConstsAct.CREATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void update(AccountView request, UserInfo currentUser) {
        Accounts existing = accountsService.get(request.id(), currentUser.getInstId());
        if (existing == null) {
            throw new NotFoundException("ACCOUNT_NOT_FOUND",
                    "Account was not found: " + request.id());
        }
        Accounts account = entity(request);
        account.setInstId(currentUser.getInstId());
        if (request.status() == null) {
            account.setStatus(existing.getStatus());
        }
        if (isSecretSupplied(account.getRelatedPassword())) {
            account.setRelatedPassword(
                    passwordReciprocal.encode(account.getRelatedPassword()));
        } else {
            account.setRelatedPassword(existing.getRelatedPassword());
        }
        if (!accountsService.update(account)) {
            throw new ValidationException("ACCOUNT_UPDATE_FAILED",
                    "Account could not be updated");
        }
        systemLogs.insert(ConstsEntryType.ACCOUNT, account, ConstsAct.UPDATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void updateStatus(AccountQuery request, UserInfo currentUser) {
        if (request.status() == null) {
            throw new ValidationException("ACCOUNT_STATUS_REQUIRED",
                    "Account status is required");
        }
        Accounts loaded = accountsService.get(request.id(), currentUser.getInstId());
        if (loaded == null) {
            throw new NotFoundException("ACCOUNT_NOT_FOUND",
                    "Account was not found: " + request.id());
        }
        Accounts account = toEntity(request);
        account.setInstId(currentUser.getInstId());
        account.setAppId(loaded.getAppId());
        account.setAppName(loaded.getAppName());
        account.setUserId(loaded.getUserId());
        account.setUsername(loaded.getUsername());
        account.setDisplayName(loaded.getDisplayName());
        account.setRelatedUsername(loaded.getRelatedUsername());
        if (!accountsService.updateStatus(account)) {
            throw new ValidationException("ACCOUNT_STATUS_UPDATE_FAILED",
                    "Account status could not be updated");
        }
        systemLogs.insert(ConstsEntryType.ACCOUNT, account,
                ConstsAct.statusActon.get(account.getStatus()),
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        if (!accountsService.deleteBatch(ids, currentUser.getInstId())) {
            throw new ValidationException("ACCOUNT_DELETE_FAILED",
                    "Accounts could not be deleted");
        }
        systemLogs.insert(ConstsEntryType.ACCOUNT, ids, ConstsAct.DELETE,
                ConstsActResult.SUCCESS, currentUser);
    }

    private Accounts toEntity(AccountQuery query) {
        Accounts entity = new Accounts();
        entity.setId(query.id());
        entity.setUserId(query.userId());
        entity.setAppId(query.appId());
        entity.setUsername(query.username());
        entity.setDisplayName(query.displayName());
        entity.setRelatedUsername(query.relatedUsername());
        if (query.status() != null) {
            entity.setStatus(query.status());
        }
        applyPage(entity, query.pageNumber(), query.pageSize(), query.sortKey(),
                query.sortOrder(), query.rows(), query.startRow());
        return entity;
    }

    private Accounts entity(AccountView view) {
        return dtoMapper.entity(view, Accounts.class);
    }

    private AccountView view(Accounts account) {
        AccountView mapped = dtoMapper.view(account, AccountView.class);
        return new AccountView(
                mapped.id(), mapped.userId(), mapped.username(), mapped.displayName(),
                mapped.appId(), mapped.appName(), mapped.relatedUsername(),
                maskSecret(account.getRelatedPassword()), mapped.createType(),
                mapped.strategyId(), mapped.strategyName(), mapped.status(),
                mapped.instId(), mapped.instName(), mapped.orgCast());
    }

    private String maskSecret(String value) {
        return StringUtils.isBlank(value) ? value : MASK;
    }

    private boolean isSecretSupplied(String value) {
        return StringUtils.isNotBlank(value) && !MASK.equals(value);
    }

    private void applyPage(Accounts entity, Integer pageNumber, Integer pageSize,
                           String sortKey, String sortOrder, Integer rows, Integer startRow) {
        if (pageNumber != null) {
            entity.setPageNumber(pageNumber);
        }
        if (pageSize != null) {
            entity.setPageSize(pageSize);
        } else if (rows != null) {
            entity.setRows(rows);
        }
        if (startRow != null) {
            entity.setStartRow(startRow);
        }
        entity.setSortKey(sortKey);
        entity.setSortOrder(sortOrder);
    }
}
