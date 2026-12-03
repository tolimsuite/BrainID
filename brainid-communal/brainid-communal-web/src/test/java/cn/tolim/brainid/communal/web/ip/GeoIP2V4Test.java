package cn.tolim.brainid.communal.web.ip;

import cn.tolim.brainid.communal.web.ip.provider.GeoIP2V4;
import com.maxmind.geoip2.DatabaseReader;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class GeoIP2V4Test {

    @Test
    void resolvesCityForPublicIp() throws IOException {
        ClassPathResource database = new ClassPathResource("/geoip2/GeoLite2-City.mmdb");

        try (DatabaseReader reader = new DatabaseReader.Builder(database.getFile()).build()) {
            Region region = new GeoIP2V4(reader).region("117.155.70.59");

            assertThat(region).isNotNull();
            assertThat(region.getCountry()).isEqualTo("中国");
            assertThat(region.getProvince()).isEqualTo("湖北省");
            assertThat(region.getCity()).isEqualTo("武汉");
            assertThat(region.getAddr()).isEqualTo("中国 湖北省 武汉");
        }
    }
}
