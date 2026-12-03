package cn.tolim.brainid.communal.web.endpoint;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class ExceptionEndpoint {
    private static final Logger _logger = LoggerFactory.getLogger(ExceptionEndpoint.class);

    @GetMapping({"/exception/error/400"})
    public ModelAndView error400(
            HttpServletRequest request, HttpServletResponse response) {
        _logger.debug("Exception BAD_REQUEST");
        return new ModelAndView("exception/400");
    }

    @GetMapping({"/exception/error/404"})
    public ModelAndView error404(
            HttpServletRequest request, HttpServletResponse response) {
        _logger.debug("Exception PAGE NOT_FOUND ");
        return new ModelAndView("exception/404");
    }

    @GetMapping({"/exception/error/500"})
    public ModelAndView error500(HttpServletRequest request, HttpServletResponse response) {
        _logger.debug("Exception INTERNAL_SERVER_ERROR ");
        return new ModelAndView("exception/500");
    }

    @GetMapping({"/exception/accessdeny"})
    public ModelAndView accessdeny(HttpServletRequest request, HttpServletResponse response) {
        _logger.debug("exception/accessdeny ");
        return new ModelAndView("exception/accessdeny");
    }
}
