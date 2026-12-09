package cn.tolim.brainid.audit.event;

import lombok.Data;

@Data
public abstract class Resource {

  private String code;

  private String name;
}
