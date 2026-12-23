package com.giffing.wicket.spring.boot.example.web;

import com.giffing.wicket.spring.boot.starter.app.verifier.WicketDependencyVersionChecker;
import com.giffing.wicket.spring.boot.starter.web.config.WicketWebInitializerConfig;
import com.giffing.wicket.spring.boot.starter.web.servlet.websocket.WebSocketWicketWebInitializer;
import org.apache.wicket.Application;
import org.apache.wicket.protocol.ws.javax.JavaxWebSocketFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Wicket11IntTest extends WicketBaseIntTest {

    @Autowired
    private WicketDependencyVersionChecker versionChecker;

    @Autowired
    private WicketWebInitializerConfig initializer;

    @Test
    public void initializesWicket11WithWebSocketsAndDependencyVerification() {
        assertTrue(Application.class.getPackage().getImplementationVersion().startsWith("11."));
        versionChecker.detectWicketDependencyVersionMismatch();
        assertInstanceOf(WebSocketWicketWebInitializer.class, initializer);
        assertInstanceOf(JavaxWebSocketFilter.class, initializer.createWicketFilter(getWicketApplication()));
    }
}
