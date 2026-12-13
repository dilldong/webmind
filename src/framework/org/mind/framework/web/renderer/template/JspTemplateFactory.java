package org.mind.framework.web.renderer.template;

import javax.servlet.ServletContext;

/**
 * TemplateFactory which uses JSP.
 *
 * @author dp
 */
public class JspTemplateFactory extends TemplateFactory {

    @Override
    public Template loadTemplate(String path) {
        log.debug("Load JSP template '{}'", path);
        return new JspTemplate(path);
    }

    @Override
    public void init(ServletContext context) {
        log.debug("JspTemplateFactory init success.");
    }

}
