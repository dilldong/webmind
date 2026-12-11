package org.mind.framework.web.dispatcher;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.mind.framework.ContextSupport;
import org.mind.framework.exception.BaseException;
import org.mind.framework.exception.RequestBodyTooLargeException;
import org.mind.framework.exception.ThrowProvider;
import org.mind.framework.service.Service;
import org.mind.framework.util.RandomCodeUtil;
import org.mind.framework.web.async.AsyncDispatcherHandlerRequest;
import org.mind.framework.web.async.AsyncServletExecutorService;
import org.mind.framework.web.container.ContainerAware;
import org.mind.framework.web.dispatcher.handler.DispatcherHandlerRequest;
import org.mind.framework.web.dispatcher.handler.HandlerRequest;
import org.mind.framework.web.dispatcher.handler.HandlerResult;
import org.mind.framework.web.dispatcher.support.WebContainerGenerator;
import org.mind.framework.web.renderer.template.TemplateFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;

/**
 * DispatcherServlet must be mapped to root URL "/". It handles ALL requests
 * from clients, and dispatches to appropriate handler to handle each request.
 *
 * @author dp
 */
public class DispatcherServlet extends HttpServlet {

    private static final Logger log = LoggerFactory.getLogger(DispatcherServlet.class);

    // HandlerRequest object in the bean factory
    private static final String HANDLER_REQUEST_BEAN_NAME = "handlerRequest";

    /**
     * Request http processor
     */
    private HandlerRequest handler;

    /**
     * Guice/Spring web container
     */
    private ContainerAware webContainer;

    private final boolean asyncSupported;

    public DispatcherServlet(boolean asyncSupported) {
        this.asyncSupported = asyncSupported;
    }

    @Override
    public void init() throws ServletException {
        ServletContext context = this.getServletContext();
        log.info("Initializing mind-framework servlet[{}.{}] ....",
                context.getEffectiveMajorVersion(), context.getEffectiveMinorVersion());

        this.webContainer = WebContainerGenerator.initMindContainer(this.getServletConfig());
        this.webContainer.init(this.getServletConfig());

        this.handler = this.initHandlerRequest();
        this.handler.init(this.webContainer);

        TemplateFactory tf = WebContainerGenerator.initTemplateFactory(this.getServletConfig());
        tf.init(context);
        TemplateFactory.setTemplateFactory(tf);

        this.startServer();
    }

    /**
     * Receives standard HTTP requests from the public
     * <code>service</code> method and dispatches
     * them to the <code>process</code> methods defined in
     * this class. This method is an HTTP-specific version of the
     * {@link jakarta.servlet.Servlet#service} method. There's no
     * need to override this method.
     *
     * @param request  the {@link HttpServletRequest} object that
     *                 contains the request the client made of
     *                 the servlet
     * @param response the {@link HttpServletResponse} object that
     *                 contains the response the servlet returns
     *                 to the client
     * @throws IOException      if an input or output error occurs
     *                          while the servlet is handling the
     *                          HTTP request
     * @throws ServletException if the HTTP request
     *                          cannot be handled
     * @see jakarta.servlet.Servlet#service
     */
    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (HttpMethod.PATCH.name().equalsIgnoreCase(request.getMethod())) {
            this.process(request, response);
            return;
        }

        super.service(request, response);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        this.process(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        this.process(req, resp);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        this.process(req, resp);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        this.process(req, resp);
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) {
        resp.setHeader(HttpHeaders.ALLOW, "GET, POST, PUT, DELETE, HEAD, OPTIONS");
        resp.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    public void destroy() {
        log.info("Destroy mind-framework web container....");
        this.webContainer.destroy();
        this.handler.destroy();
        this.handler = null;
        this.webContainer = null;
    }

    /**
     * Process requests
     *
     * @throws IOException
     * @throws ServletException
     */
    private void process(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        try {
            MDC.put(
                    HandlerResult.REQUEST_IN_LOG,
                    StringUtils.defaultIfEmpty(
                            request.getHeader(HandlerResult.REQUEST_ID),
                            RandomCodeUtil.fastRandomString(6))
            );

            this.handler.processor(request, response);

        } catch (Throwable ex) {
            Throwable tx = ThrowProvider.unwrapCause(ex);
            if (tx instanceof RequestBodyTooLargeException && !response.isCommitted()) {
                response.sendError(HttpStatus.PAYLOAD_TOO_LARGE.value(), HttpStatus.PAYLOAD_TOO_LARGE.getReasonPhrase());
                return;
            }

            request.setAttribute(BaseException.SYS_EXCEPTION, tx);
            HandlerResult.setRequestAttribute(request);
            ThrowProvider.doThrow(tx);
        } finally {
            if (!asyncSupported)
                this.handler.clear(request);

            // 始终清理 IO 线程的 MDC，无论同步 or 异步
            // 异步路径：worker 线程有自己从快照恢复的 MDC，IO 线程职责已终止
            // 同步路径：请求处理完毕，正常清理
            MDC.remove(HandlerResult.REQUEST_IN_LOG);
        }
    }

    private HandlerRequest initHandlerRequest() {
        try {
            return ContextSupport.getBean(HANDLER_REQUEST_BEAN_NAME, HandlerRequest.class);
        } catch (NoSuchBeanDefinitionException ignored) {
        }

        // Async supported
        if (this.asyncSupported)
            return new AsyncDispatcherHandlerRequest(new AsyncServletExecutorService());

        return new DispatcherHandlerRequest();
    }

    /**
     * starting web thread service.
     */
    private void startServer() {
        try {
            Service serv = ContextSupport.getBean("mainService", Service.class);
            serv.start();
        } catch (NoSuchBeanDefinitionException ignored) {
        }
    }
}
