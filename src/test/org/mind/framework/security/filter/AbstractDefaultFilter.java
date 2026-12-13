package org.mind.framework.security.filter;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.mind.framework.util.ViewResolver;
import org.mind.framework.web.filter.AbstractHandlerFilter;
import org.mind.framework.web.renderer.Render;
import org.mind.framework.web.renderer.TextRender;
import org.springframework.http.HttpStatus;

import java.io.IOException;

/**
 *
 * @author Marcus
 * @version 1.0
 * @date 2026/11/25
 */
public abstract class AbstractDefaultFilter extends AbstractHandlerFilter {

    protected void renderToFinish(HttpServletRequest request,
                                  HttpServletResponse response,
                                  int responseCode) throws IOException, ServletException {
        response.setStatus(responseCode);
        HttpStatus status = HttpStatus.valueOf(responseCode);
        Render render = new TextRender(ViewResolver.response(status).toJson());
        render.render(request, response);
    }
}
