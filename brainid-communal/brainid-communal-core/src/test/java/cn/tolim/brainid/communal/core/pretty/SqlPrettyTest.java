package cn.tolim.brainid.communal.core.pretty;

import org.junit.jupiter.api.Test;

public class SqlPrettyTest {

    public SqlPrettyTest() {

    }

    @Test
    public void testSqlFormat() {
        String sqlString = "select * from userinfo where t='111' order by  t,s,t";
        System.out.println(PrettyFactory.getSqlPretty().format(sqlString));
    }

}
