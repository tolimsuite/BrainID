package cn.tolim.brainid.communal.data.permissions.service;

import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface ResourcesService extends IJpaService<Resources, String> {

    public List<Resources> queryResourcesTree(Resources resource);
}
