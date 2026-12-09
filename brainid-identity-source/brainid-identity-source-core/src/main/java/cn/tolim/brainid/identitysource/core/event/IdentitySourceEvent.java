package cn.tolim.brainid.identitysource.core.event;

import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IdentitySourceEvent implements Serializable {

  @Serial private static final long serialVersionUID = 1099740917667842614L;

  private String id;

  private IdentitySourceEventType identitySourceEventType;
}
