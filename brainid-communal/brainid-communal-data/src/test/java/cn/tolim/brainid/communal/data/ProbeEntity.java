package cn.tolim.brainid.communal.data;

import java.util.Map;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName(value = "brainid_data_probes", autoResultMap = true)
public class ProbeEntity extends BaseEntity {

    private String name;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> payload;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload;
    }
}