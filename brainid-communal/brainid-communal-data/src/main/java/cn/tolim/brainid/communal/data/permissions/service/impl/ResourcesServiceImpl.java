package cn.tolim.brainid.communal.data.permissions.service.impl;

import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.mapper.ResourcesMapper;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ResourcesServiceImpl extends JpaServiceImpl<ResourcesMapper, Resources, String> implements ResourcesService {

    @Override
    public List<Resources> queryResourcesTree(Resources resource) {
        return getMapper().fetchPageResults(resource);
    }
}
