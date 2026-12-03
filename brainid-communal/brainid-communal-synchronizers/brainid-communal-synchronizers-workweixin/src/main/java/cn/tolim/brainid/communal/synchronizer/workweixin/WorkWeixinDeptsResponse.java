package cn.tolim.brainid.communal.synchronizer.workweixin;

import cn.tolim.brainid.communal.synchronizer.core.entity.ResponseData;

import java.util.ArrayList;

public class WorkWeixinDeptsResponse extends ResponseData {

    ArrayList<WorkWeixinDepts> department;

    public WorkWeixinDeptsResponse() {
        super();
    }

    public ArrayList<WorkWeixinDepts> getDepartment() {
        return department;
    }

    public void setDepartment(ArrayList<WorkWeixinDepts> department) {
        this.department = department;
    }

}
