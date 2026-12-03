package cn.tolim.brainid.communal.synchronizer.workweixin;

import cn.tolim.brainid.communal.synchronizer.core.entity.ResponseData;

import java.util.ArrayList;

public class WorkWeixinUsersResponse extends ResponseData {

    ArrayList<WorkWeixinUsers> userlist;

    public WorkWeixinUsersResponse() {
        super();
    }

    public ArrayList<WorkWeixinUsers> getUserlist() {
        return userlist;
    }

    public void setUserlist(ArrayList<WorkWeixinUsers> userlist) {
        this.userlist = userlist;
    }

}
