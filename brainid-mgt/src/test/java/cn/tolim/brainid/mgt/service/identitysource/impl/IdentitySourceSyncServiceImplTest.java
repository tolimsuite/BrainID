package cn.tolim.brainid.mgt.service.identitysource.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.identitysource.core.exception.IdentitySourceNotExistException;
import cn.tolim.brainid.mgt.converter.identitysource.IdentitySourceSyncConverter;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceService;
import org.junit.jupiter.api.Test;

class IdentitySourceSyncServiceImplTest {

  private final IdentitySourceService identitySourceService = mock(IdentitySourceService.class);
  private final IdentitySourceSyncServiceImpl service =
      new IdentitySourceSyncServiceImpl(
          identitySourceService,
          mock(IdentitySourceSyncHistoryRepository.class),
          mock(IdentitySourceSyncRecordRepository.class),
          mock(IdentitySourceSyncConverter.class));

  @Test
  void executingSyncForUnknownSourceThrowsNotExistInsteadOfNullPointer() {
    when(identitySourceService.getIdentitySource("missing")).thenReturn(null);

    assertThatThrownBy(() -> service.executeIdentitySourceSync("missing"))
        .isInstanceOf(IdentitySourceNotExistException.class);
  }
}
