package com.giffing.wicket.spring.boot.example.web;

import com.giffing.wicket.spring.boot.example.web.pages.websocket.ChatPage;
import com.giffing.wicket.spring.boot.example.web.pages.websocket.events.JoinChatEvent;
import com.giffing.wicket.spring.boot.example.web.pages.websocket.events.LeftChatEvent;
import com.giffing.wicket.spring.boot.starter.app.verifier.WicketDependencyVersionChecker;
import com.giffing.wicket.spring.boot.starter.web.config.WicketWebInitializerConfig;
import com.giffing.wicket.spring.boot.starter.web.servlet.websocket.WebSocketWicketWebInitializer;
import org.apache.wicket.Application;
import org.apache.wicket.event.IEvent;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.protocol.ws.api.WebSocketBehavior;
import org.apache.wicket.protocol.ws.api.WebSocketRequestHandler;
import org.apache.wicket.protocol.ws.api.event.WebSocketPushPayload;
import org.apache.wicket.protocol.ws.api.message.IWebSocketPushMessage;
import org.apache.wicket.protocol.ws.javax.JavaxWebSocketFilter;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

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

    @Test
    public void rendersBootstrapToastForChatNotifications() {
        getTester().startPage(ChatPage.class);
        getTester().assertRenderedPage(ChatPage.class);
        getTester().assertComponent("notificationToast", WebMarkupContainer.class);
        assertTrue(getTester().getLastResponseAsString().contains("chat-toast-progress"));
        assertTrue(getTester().getLastResponseAsString().contains("bootstrap/5.3.9/dist/js/bootstrap"));
    }

    @Test
    public void disposesToastBeforeJoinAndLeaveUpdates() {
        getTester().startPage(ChatPage.class);
        ChatPage page = (ChatPage) getTester().getLastRenderedPage();

        assertToastReplacement(page, new JoinChatEvent("Alice"), "Alice joined the chat");
        assertToastReplacement(page, new LeftChatEvent("Alice"), "Alice left the chat");
    }

    private void assertToastReplacement(ChatPage page, IWebSocketPushMessage message, String expectedText) {
        WebSocketRequestHandler handler = mock(WebSocketRequestHandler.class);
        IEvent<?> event = mock(IEvent.class);
        doReturn(new WebSocketPushPayload(message, handler)).when(event).getPayload();

        page.getBehaviors(WebSocketBehavior.class).get(0).onEvent(page, event);

        InOrder order = inOrder(handler);
        order.verify(handler).prependJavaScript(argThat(script -> script.toString().contains(
                "bootstrap.Toast.getInstance(document.getElementById('chatNotificationToast'))?.dispose()")));
        order.verify(handler).add(page.get("notificationToast"));
        order.verify(handler).appendJavaScript(argThat(script -> script.toString().contains(
                "bootstrap.Toast.getOrCreateInstance(toastElement, {delay: 5000})")));
        assertTrue(expectedText.equals(page.get("notificationToast:notificationMessage").getDefaultModelObject()));
    }
}
