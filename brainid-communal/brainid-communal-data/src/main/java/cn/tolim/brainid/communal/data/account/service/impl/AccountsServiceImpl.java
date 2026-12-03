package cn.tolim.brainid.communal.data.account.service.impl;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.mapper.AccountsMapper;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsCastService;
import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import net.sourceforge.pinyin4j.format.exception.BadHanyuPinyinOutputFormatCombination;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AccountsServiceImpl extends JpaServiceImpl<AccountsMapper, Accounts, String> implements AccountsService {

    @Autowired
    UserInfoService userInfoService;

    @Autowired
    OrganizationsCastService organizationsCastService;

    public static String getPinYinName(String name) throws BadHanyuPinyinOutputFormatCombination {
        HanyuPinyinOutputFormat pinyinFormat = new HanyuPinyinOutputFormat();
        pinyinFormat.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        pinyinFormat.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        pinyinFormat.setVCharType(HanyuPinyinVCharType.WITH_V);
        return PinyinHelper.toHanYuPinyinString(name, pinyinFormat, "", false);
    }

    public static String getPinYinShortName(String name) throws BadHanyuPinyinOutputFormatCombination {
        char[] strs = name.toCharArray();
        String pinyinName = "";
        for (int i = 0; i < strs.length; i++) {
            if (i == 0) {
                pinyinName += getPinYinName(strs[i] + "");
            } else {
                pinyinName += getPinYinName(strs[i] + "").charAt(0);
            }
        }
        return pinyinName;
    }

    @Override
    public boolean insert(Accounts account) {
        if (super.insert(account)) {
            return true;
        }
        return false;
    }

    @Override
    public boolean update(Accounts account) {
        if (super.update(account)) {
            return true;
        }
        return false;
    }

    @Override
    public boolean updateStatus(Accounts accounts) {
        return this.getMapper().updateStatus(accounts) > 0;
    }

    @Override
    public boolean remove(String id) {
        if (super.delete(id)) {
            return true;
        }
        return false;
    }

    @Override
    public List<Accounts> queryByAppIdAndAccount(String appId, String relatedUsername) {
        return getMapper().queryByAppIdAndAccount(appId, relatedUsername);
    }

}
