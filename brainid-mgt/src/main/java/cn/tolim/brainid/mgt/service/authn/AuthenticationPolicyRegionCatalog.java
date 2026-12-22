package cn.tolim.brainid.mgt.service.authn;

import cn.tolim.brainid.mgt.pojo.result.authn.RegionOptionResult;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationPolicyRegionCatalog {

  private static final List<String> CODES =
      List.of(
          "110000", "120000", "130000", "140000", "150000", "210000", "220000", "230000",
          "310000", "320000", "330000", "340000", "350000", "360000", "370000", "410000",
          "420000", "430000", "440000", "450000", "460000", "500000", "510000", "520000",
          "530000", "540000", "610000", "620000", "630000", "640000", "650000", "710000",
          "810000", "820000");

  private static final Set<String> CODE_SET = Set.copyOf(CODES);

  public boolean contains(String code) {
    return CODE_SET.contains(code);
  }

  public List<RegionOptionResult> list() {
    return CODES.stream()
        .map(
            code -> {
              RegionOptionResult result = new RegionOptionResult();
              result.setCode(code);
              result.setName(Messages.get("display.authn.region." + code));
              return result;
            })
        .toList();
  }
}
