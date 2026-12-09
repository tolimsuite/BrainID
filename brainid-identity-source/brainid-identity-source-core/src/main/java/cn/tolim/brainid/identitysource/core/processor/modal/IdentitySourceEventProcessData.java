package cn.tolim.brainid.identitysource.core.processor.modal;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.identitysource.core.enums.IdentitySourceEventReceiveType;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class IdentitySourceEventProcessData<T> implements Serializable {

  private String id;

  private List<T> data;

  private IdentitySourceProvider provider;

  private LocalDateTime eventTime;

  private IdentitySourceEventReceiveType eventType;
}
