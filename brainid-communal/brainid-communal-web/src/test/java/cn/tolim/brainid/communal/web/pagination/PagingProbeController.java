package cn.tolim.brainid.communal.web.pagination;

import cn.tolim.brainid.communal.core.page.PageQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/probe/paging")
public class PagingProbeController {

    @GetMapping
    PagingView paging(PageQuery query) {
        return new PagingView(query.page(), query.size(), query.offset());
    }

    record PagingView(int page, int size, long offset) {
    }
}