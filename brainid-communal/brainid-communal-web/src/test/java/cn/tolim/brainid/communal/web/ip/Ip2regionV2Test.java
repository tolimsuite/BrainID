package cn.tolim.brainid.communal.web.ip;

import cn.tolim.brainid.communal.web.ip.provider.Ip2regionV2;
import org.junit.jupiter.api.Test;
import org.lionsoul.ip2region.xdb.LongByteArray;
import org.lionsoul.ip2region.xdb.Searcher;
import org.lionsoul.ip2region.xdb.Version;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class Ip2regionV2Test {

    @Test
    void resolvesRegionForPublicIp() throws Exception {
        ClassPathResource database = new ClassPathResource("/ip2region/ip2region.xdb");
        LongByteArray buffer = new LongByteArray();
        buffer.append(StreamUtils.copyToByteArray(database.getInputStream()));
        Searcher searcher = Searcher.newWithBuffer(Version.IPv4, buffer);

        try {
            Region region = new Ip2regionV2(searcher).region("101.227.131.220");

            assertThat(region).isNotNull();
            assertThat(region.getCountry()).isEqualTo("中国");
            assertThat(region.getProvince()).isEqualTo("上海");
            assertThat(region.getCity()).isEqualTo("上海市");
            assertThat(region.getAddr()).isEqualTo("中国上海上海市");
        } finally {
            searcher.close();
        }
    }
}
