package cn.tolim.brainid.communal.data.authz.entity;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;

import java.util.Set;


public record AppResourcesVo(Apps app, Set<Resources> functions) {

}
