package cn.tolim.brainid.communal.data.social.service.impl;

import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.mapper.SocialsProviderMapper;
import cn.tolim.brainid.communal.data.social.service.SocialsProviderService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

@Repository
public class SocialsProviderServiceImpl extends JpaServiceImpl<SocialsProviderMapper, SocialsProvider, String> implements SocialsProviderService {
    static final Logger _logger = LoggerFactory.getLogger(SocialsProviderServiceImpl.class);

}
