package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.AppsAdapters;
import cn.tolim.brainid.communal.data.apps.mapper.AppsAdaptersMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsAdaptersService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class AppsAdaptersServiceImpl extends JpaServiceImpl<AppsAdaptersMapper, AppsAdapters, String> implements AppsAdaptersService {

}
