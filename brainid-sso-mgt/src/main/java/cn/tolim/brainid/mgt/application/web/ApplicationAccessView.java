package cn.tolim.brainid.mgt.application.web;

import java.util.List;

public record ApplicationAccessView(
        List<AccessTarget> organizations,
        List<AccessTarget> users,
        List<AccessTarget> groups) {
}