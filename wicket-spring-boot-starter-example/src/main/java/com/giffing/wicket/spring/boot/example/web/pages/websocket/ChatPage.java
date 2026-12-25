package com.giffing.wicket.spring.boot.example.web.pages.websocket;

import com.giffing.wicket.spring.boot.example.web.html.panel.FeedbackPanel;
import com.giffing.wicket.spring.boot.example.web.pages.BaseAuthenticatedPage;
import com.giffing.wicket.spring.boot.example.web.pages.websocket.events.CustomerMessageEvent;
import com.giffing.wicket.spring.boot.example.web.pages.websocket.events.JoinChatEvent;
import com.giffing.wicket.spring.boot.example.web.pages.websocket.events.LeftChatEvent;
import com.giffing.wicket.spring.boot.starter.web.servlet.websocket.WebSocketMessageBroadcaster;
import de.agilecoders.wicket.core.markup.html.references.BootstrapJavaScriptReference;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.JavaScriptHeaderItem;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.DropDownChoice;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.RequiredTextField;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.protocol.ws.api.WebSocketBehavior;
import org.apache.wicket.protocol.ws.api.WebSocketRequestHandler;
import org.apache.wicket.protocol.ws.api.message.ClosedMessage;
import org.apache.wicket.protocol.ws.api.message.ConnectedMessage;
import org.apache.wicket.protocol.ws.api.message.IWebSocketPushMessage;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.wicketstuff.annotation.mount.MountPath;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.UUID;

@MountPath("chat")
@AuthorizeInstantiation("USER")
public class ChatPage extends BaseAuthenticatedPage {

    @SpringBean
    private WebSocketMessageBroadcaster webSocketMessageBroadcaster;

    @SpringBean
    private ChatService chatService;

    private WebMarkupContainer chatMessageContainer;

    private ListView<ChatMessage> messages;

    private RequiredTextField<String> messageInput;

    private DropDownChoice<String> participantChoice;

    private WebMarkupContainer notificationToast;

    private Label notificationMessage;

    private Model<String> notificationClass;

    public ChatPage(PageParameters pageParameters) {
        super(pageParameters);
        add(new FeedbackPanel("feedback").setOutputMarkupId(true));
        addNotificationToast();
        addWebsocketBehaviour();
        addChatForm();
    }

    private void addNotificationToast() {
        notificationClass = Model.of("toast text-bg-success border-0");
        notificationToast = new WebMarkupContainer("notificationToast");
        notificationToast.setMarkupId("chatNotificationToast");
        notificationToast.setOutputMarkupId(true);
        notificationToast.add(AttributeModifier.replace("class", notificationClass));
        notificationMessage = new Label("notificationMessage", Model.of(""));
        notificationToast.add(notificationMessage);
        add(notificationToast);
    }

    private void addChatForm() {
        IModel<String> to = Model.of("");
        IModel<String> message = Model.of("");

        var form = new Form<Void>("form");

        participantChoice = new DropDownChoice<>("participants", to, () -> chatService.getParticipants().stream().toList());
        participantChoice.setOutputMarkupId(true);

        messageInput = new RequiredTextField<>("message", message);
        messageInput.setOutputMarkupId(true);
        AjaxButton submitButton = new AjaxButton("submit") {

            @Override
            protected void onSubmit(AjaxRequestTarget target) {
                String name = SecurityContextHolder.getContext().getAuthentication().getName();
                webSocketMessageBroadcaster.sendToAll(new CustomerMessageEvent(name, message.getObject()));
                messageInput.setModelObject(null);
                target.add(messageInput);
            }

        };
        form.setDefaultButton(submitButton);


        messages = new ListView<>("messages", new ArrayList<>()) {

            @Override
            protected void populateItem(ListItem<ChatMessage> item) {
                ChatMessage modelObject = item.getModelObject();
                item.add(new Label("from", modelObject.getFrom()));
                item.add(new Label("message", modelObject.getMessage()));

            }
        };
        messages.setOutputMarkupId(true);

        chatMessageContainer = new WebMarkupContainer("chatMessageContainer");
        chatMessageContainer.setOutputMarkupId(true);
        chatMessageContainer.add(messages);

        add(form);
        form.add(submitButton);
        form.add(participantChoice);
        form.add(messageInput);
        form.add(chatMessageContainer);
    }

    private void addWebsocketBehaviour() {
        var currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        var browserTabIdentifier = UUID.randomUUID().toString();
        var chatParticipant = new ChatParticipant(browserTabIdentifier, currentUsername);
        add(new WebSocketBehavior() {

            @Override
            protected void onPush(WebSocketRequestHandler handler, IWebSocketPushMessage message) {
                if (message instanceof CustomerMessageEvent event) {
                    messages.getModelObject().add(new ChatMessage(event.getSender(), event.getMessage()));
                    handler.add(chatMessageContainer);
                }
                if (message instanceof JoinChatEvent event) {
                    showNotification(handler, "success", "%s joined the chat".formatted(event.getUsername()));
                    handler.add(participantChoice);
                }
                if (message instanceof LeftChatEvent event) {
                    showNotification(handler, "warning", "%s left the chat".formatted(event.getUsername()));
                    handler.add(participantChoice);
                }
            }

            private void showNotification(WebSocketRequestHandler handler, String status, String text) {
                notificationClass.setObject("toast text-bg-" + status + " border-0");
                notificationMessage.setDefaultModelObject(text);
                handler.prependJavaScript("""
                        bootstrap.Toast.getInstance(document.getElementById('chatNotificationToast'))?.dispose();
                        """);
                handler.add(notificationToast);
                handler.appendJavaScript("""
                        const toastElement = document.getElementById('chatNotificationToast');
                        const toast = bootstrap.Toast.getOrCreateInstance(toastElement, {delay: 5000, animation: false});
                        const progress = toastElement.querySelector('.chat-toast-progress');
                        progress.style.transition = 'none';
                        progress.style.transform = 'scaleX(1)';
                        requestAnimationFrame(() => {
                            progress.style.transition = 'transform 5000ms linear';
                            progress.style.transform = 'scaleX(0)';
                        });
                        toast.show();
                        """);
            }

            @Override
            protected void onConnect(ConnectedMessage message) {
                chatService.join(chatParticipant);
            }

            @Override
            protected void onClose(ClosedMessage message) {
                chatService.leave(chatParticipant);
            }

        });
    }

    @Getter
    @RequiredArgsConstructor
    private static class ChatMessage implements Serializable {
        private final String from;
        private final String message;
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(new PackageResourceReference(ChatPage.class, "ChatPage.css")));
        response.render(JavaScriptHeaderItem.forReference(BootstrapJavaScriptReference.instance()));
    }

}
