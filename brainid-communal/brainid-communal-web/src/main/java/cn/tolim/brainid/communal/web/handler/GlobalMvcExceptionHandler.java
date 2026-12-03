package cn.tolim.brainid.communal.web.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
public class GlobalMvcExceptionHandler {
    private static final Logger logger = LoggerFactory.getLogger(GlobalMvcExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    public ModelAndView exceptionHandler(Exception e) {
        logger.error("System Exception", e);
        ModelAndView modelAndView = new ModelAndView("exception/500");
        modelAndView.addObject("message", e.getMessage());
        return modelAndView;
    }
}
