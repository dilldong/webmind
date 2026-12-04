package org.mind.framework.web.dispatcher;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mind.framework.annotation.AsyncAction;
import org.mind.framework.annotation.Mapping;
import org.mind.framework.web.Action;
import org.mind.framework.web.async.AsyncDispatcherHandlerRequest;
import org.mind.framework.web.async.AsyncServletExecutorService;
import org.mind.framework.web.dispatcher.handler.DispatcherHandlerRequest;
import org.mind.framework.web.dispatcher.handler.Execution;
import org.mind.framework.web.interceptor.ErrorInterceptor;
import org.mind.framework.web.server.WebServerConfig;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.ReflectionUtils;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DispatcherRequestBodyTest {
    // Framework shutdown hooks join the thread that starts each request service.
    @ParameterizedTest
    @CsvSource({"false,false", "true,false", "true,true"})
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void handlesBodyLimitAndCompletesTheRequest(boolean async, boolean committed) throws Exception {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(0, 1, 1, TimeUnit.SECONDS, new SynchronousQueue<>()) {
            @Override
            public void execute(Runnable task) {
                task.run();
            }
        };

        try {
            Execution execution = bodyReadingAction(async);
            DispatcherHandlerRequest handler = async ? asyncHandler(execution, executor) : syncHandler(execution);
            ErrorInterceptor applicationErrorHandler = (request, response, failure) -> {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                return true;
            };
            ReflectionTestUtils.setField(handler, "gloablException", applicationErrorHandler);

            DispatcherServlet dispatcher = new DispatcherServlet(async);
            ReflectionTestUtils.setField(dispatcher, "handler", handler);
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/body") {
                @Override
                public long getContentLengthLong() {
                    return (long) WebServerConfig.INSTANCE.getMaxRequestBodySize() + 1;
                }
            };
            request.setAsyncSupported(async);
            MockHttpServletResponse response = new MockHttpServletResponse();
            if (committed)
                response.flushBuffer();

            dispatcher.service(request, response);

            int expectedStatus = committed ? HttpServletResponse.SC_OK : HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE;
            assertEquals(expectedStatus, response.getStatus());
            assertFalse(request.isAsyncStarted());
        } finally {
            executor.shutdownNow();
        }
    }

    private static DispatcherHandlerRequest syncHandler(Execution execution) {
        return new DispatcherHandlerRequest() {
            @Override
            protected Execution resolveExecution(String path, HttpServletRequest request, HttpServletResponse response) {
                return execution;
            }
        };
    }

    private static DispatcherHandlerRequest asyncHandler(Execution execution, ThreadPoolExecutor executor) {
        return new AsyncDispatcherHandlerRequest(new AsyncServletExecutorService(executor)) {
            @Override
            protected Execution resolveExecution(String path, HttpServletRequest request, HttpServletResponse response) {
                return execution;
            }
        };
    }

    private static Execution bodyReadingAction(boolean async) throws NoSuchMethodException {
        Method method = BodyAction.class.getDeclaredMethod(async ? "readAsync" : "read");
        ReflectionUtils.makeAccessible(method);
        return new Execution(new BodyAction(), method, method.getAnnotation(Mapping.class));
    }

    private static class BodyAction {
        @Mapping(requestLog = false)
        public void read() throws IOException {
            Action.getActionContext().getPostString();
        }

        @Mapping(requestLog = false, async = @AsyncAction(true))
        public void readAsync() throws IOException {
            read();
        }
    }
}
