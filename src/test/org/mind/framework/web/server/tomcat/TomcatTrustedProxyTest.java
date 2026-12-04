package org.mind.framework.web.server.tomcat;

import org.apache.catalina.Pipeline;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.core.StandardEngine;
import org.apache.catalina.valves.ValveBase;
import org.junit.jupiter.api.Test;
import org.mind.framework.util.HttpUtils;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TomcatTrustedProxyTest {
    @Test
    void usesTheForwardedAddressForAConfiguredProxy() throws Exception {
        assertEquals("198.51.100.12", resolveAddress("192.0.2.10", "192[.]0[.]2[.]10"));
    }

    @Test
    void leavesThePeerAddressForDirectConnectionsAndUnlistedProxies() throws Exception {
        assertEquals("192.0.2.10", resolveAddress("192.0.2.10", ""));
        assertEquals("10.0.0.12", resolveAddress("10.0.0.12", "192[.]0[.]2[.]10"));
    }

    private static String resolveAddress(String peerAddress, String trustedProxies) throws Exception {
        AtomicReference<String> client = new AtomicReference<>();
        Pipeline pipeline = new StandardEngine().getPipeline();
        pipeline.setBasic(new ValveBase(true) {
            @Override
            public void invoke(Request request, Response response) {
                client.set(HttpUtils.getRequestIP(request.getRequest()));
            }
        });
        TomcatServer.configureTrustedProxies(pipeline, trustedProxies);

        Request request = new Request(new Connector());
        request.setCoyoteRequest(new org.apache.coyote.Request());
        request.setRemoteAddr(peerAddress);
        request.setRemoteHost(peerAddress);
        request.getCoyoteRequest().getMimeHeaders().setValue("X-Forwarded-For").setString("198.51.100.12");

        pipeline.getFirst().invoke(request, new Response());
        return client.get();
    }
}
