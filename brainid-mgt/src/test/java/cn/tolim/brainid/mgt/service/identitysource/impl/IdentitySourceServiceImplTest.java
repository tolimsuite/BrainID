package cn.tolim.brainid.mgt.service.identitysource.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.identitysource.core.exception.IdentitySourceNotExistException;
import cn.tolim.brainid.mgt.converter.identitysource.IdentitySourceConverter;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceConfigSaveParam;
import cn.tolim.brainid.mgt.pojo.update.identity.IdentitySourceUpdateParam;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IdentitySourceServiceImplTest {

  private final IdentitySourceRepository identitySourceRepository =
      mock(IdentitySourceRepository.class);
  private final IdentitySourceServiceImpl service =
      new IdentitySourceServiceImpl(
          mock(IdentitySourceConverter.class), identitySourceRepository);

  @Test
  void savingConfigForUnknownSourceThrowsNotExistInsteadOfNullPointer() {
    when(identitySourceRepository.findById("missing")).thenReturn(Optional.empty());
    IdentitySourceConfigSaveParam param = new IdentitySourceConfigSaveParam();
    param.setId("missing");

    assertThatThrownBy(() -> service.saveIdentitySourceConfig(param))
        .isInstanceOf(IdentitySourceNotExistException.class);
  }

  @Test
  void updatingUnknownSourceThrowsNotExistInsteadOfNullPointer() {
    when(identitySourceRepository.findById("missing")).thenReturn(Optional.empty());
    IdentitySourceUpdateParam param = new IdentitySourceUpdateParam();
    param.setId("missing");
    param.setName("name");

    assertThatThrownBy(() -> service.updateIdentitySource(param))
        .isInstanceOf(IdentitySourceNotExistException.class);
  }
}
