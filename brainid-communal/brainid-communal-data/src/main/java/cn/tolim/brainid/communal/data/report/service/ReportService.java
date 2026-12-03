package cn.tolim.brainid.communal.data.report.service;

import cn.tolim.brainid.communal.data.report.entity.InstDto;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;
import java.util.Map;

public interface ReportService extends IJpaService<JpaEntity, String> {

    public Integer analysisDayCount(InstDto inst);

    public Integer analysisMonthCount(InstDto inst);

    public Integer analysisNewUsers(InstDto inst);

    public Integer analysisOnlineUsers(InstDto inst);

    public Integer analysisActiveUsers(InstDto inst);

    public Integer totalUsers(InstDto inst);

    public Integer totalDepts(InstDto inst);

    public Integer totalApps(InstDto inst);

    public Integer totalGroups(InstDto inst);

    public List<Map<String, Object>> analysisDayHour(InstDto inst);

    public List<Map<String, Object>> analysisMonth(InstDto inst);


    public List<Map<String, Object>> analysisBrowser(InstDto inst);

    public List<Map<String, Object>> analysisApp(InstDto inst);

    public List<Map<String, Object>> analysisProvince(InstDto inst);

    public List<Map<String, Object>> analysisCountry(InstDto inst);
}
