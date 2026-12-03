package cn.tolim.brainid.communal.core.util.text;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;

public class StrUtilsTest {
    @Test
    public void string2List() {
        System.out.println(StrUtils.string2List("a,b,c,d,e,f,g,h,i,j,k,l,m,n,o,p,q,r,s,t,u,v,w,,,", ","));
    }

    @Test
    public void list2String() {
        ArrayList<String> list = new ArrayList<>();
        list.add("1");
        list.add("2");
        list.add("3");
        list.add("");
        System.out.println(StrUtils.list2String(list, ","));
    }
}
